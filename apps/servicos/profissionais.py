"""
Catalogo publico de profissionais e estatisticas da plataforma.

O site exibe profissionais (pessoas ou empresas) e nao servicos soltos.
Estas rotas agrupam os servicos ativos de cada profissional, junto com a
nota media das avaliacoes recebidas.

Endpoints (todos publicos, somente leitura):
    GET /api/v1/profissionais/
        ?categoria=<slug>    profissionais com servico na categoria
        ?cidade=<texto>      cidade do perfil ou do servico
        ?search=<texto>      nome, profissao, bio ou titulo do servico
        ?nota_min=<4.5>      nota media minima
        ?ordering=relevancia|nota|preco|-preco|recentes
    GET /api/v1/profissionais/{id}/   perfil + servicos + avaliacoes
    GET /api/v1/estatisticas/         numeros reais da plataforma
"""
from typing import Any, Dict, List, Optional

from django.contrib.auth import get_user_model
from django.db.models import (
    Avg,
    Count,
    Exists,
    F,
    IntegerField,
    OuterRef,
    Prefetch,
    Q,
    Subquery,
    Value,
)
from django.db.models.functions import Coalesce
from drf_spectacular.utils import (
    OpenApiParameter,
    extend_schema,
    extend_schema_view,
    inline_serializer,
)
from rest_framework import serializers, viewsets
from rest_framework.decorators import api_view, permission_classes
from rest_framework.permissions import AllowAny
from rest_framework.response import Response

from apps.contratacoes.models import Avaliacao, Contratacao
from apps.contratacoes.serializers import AvaliacaoSerializer

from .models import Servico
from .serializers import url_da_foto

Usuario = get_user_model()

TIPOS_PRESTADOR = [Usuario.TipoUsuario.PROFISSIONAL, Usuario.TipoUsuario.EMPRESA]


def _servicos_ativos():
    return Servico.objects.filter(ativo=True).select_related("categoria").order_by("criado_em")


def consulta_profissionais():
    """Prestadores ativos com pelo menos um servico ativo, ja com os numeros."""
    servico_ativo = Servico.objects.filter(usuario=OuterRef("pk"), ativo=True)
    avaliacoes = Avaliacao.objects.filter(contratacao__profissional=OuterRef("pk"))

    return (
        Usuario.objects.filter(is_active=True, tipo_usuario__in=TIPOS_PRESTADOR)
        .filter(Exists(servico_ativo))
        .annotate(
            preco_minimo=Subquery(
                servico_ativo.filter(preco__isnull=False).order_by("preco").values("preco")[:1]
            ),
            nota_media=Subquery(
                avaliacoes.values("contratacao__profissional")
                .annotate(media=Avg("nota"))
                .values("media")[:1]
            ),
            total_avaliacoes=Coalesce(
                Subquery(
                    avaliacoes.values("contratacao__profissional")
                    .annotate(total=Count("id"))
                    .values("total")[:1],
                    output_field=IntegerField(),
                ),
                Value(0),
            ),
            total_concluidos=Coalesce(
                Subquery(
                    Contratacao.objects.filter(
                        profissional=OuterRef("pk"), status=Contratacao.Status.CONCLUIDA
                    )
                    .values("profissional")
                    .annotate(total=Count("id"))
                    .values("total")[:1],
                    output_field=IntegerField(),
                ),
                Value(0),
            ),
        )
        .prefetch_related(
            Prefetch("servicos", queryset=_servicos_ativos(), to_attr="servicos_ativos")
        )
    )


class ProfissionalSerializer(serializers.ModelSerializer):
    """Card do profissional na busca."""

    nome = serializers.SerializerMethodField()
    foto_perfil = serializers.SerializerMethodField()
    profissao = serializers.SerializerMethodField()
    cidade = serializers.SerializerMethodField()
    categorias = serializers.SerializerMethodField()
    preco_minimo = serializers.DecimalField(max_digits=10, decimal_places=2, read_only=True)
    nota_media = serializers.SerializerMethodField()
    total_avaliacoes = serializers.IntegerField(read_only=True)
    total_concluidos = serializers.IntegerField(read_only=True)
    total_servicos = serializers.SerializerMethodField()
    membro_desde = serializers.DateTimeField(source="date_joined", read_only=True)

    class Meta:
        model = Usuario
        fields = [
            "id",
            "nome",
            "foto_perfil",
            "tipo_usuario",
            "profissao",
            "bio",
            "cidade",
            "anos_experiencia",
            "aceitando_pedidos",
            "categorias",
            "preco_minimo",
            "nota_media",
            "total_avaliacoes",
            "total_concluidos",
            "total_servicos",
            "membro_desde",
        ]
        read_only_fields = fields

    def _servicos(self, obj):
        return getattr(obj, "servicos_ativos", None) or list(_servicos_ativos().filter(usuario=obj))

    def get_nome(self, obj) -> str:
        return obj.get_full_name() or obj.first_name or "Profissional"

    def get_foto_perfil(self, obj) -> Optional[str]:
        return url_da_foto(obj, self.context.get("request"))

    def get_profissao(self, obj) -> str:
        if obj.profissao:
            return obj.profissao
        servicos = self._servicos(obj)
        return servicos[0].titulo if servicos else ""

    def get_cidade(self, obj) -> str:
        if obj.endereco:
            return obj.endereco
        for servico in self._servicos(obj):
            if servico.localizacao:
                return servico.localizacao
        return ""

    def get_categorias(self, obj) -> List[Dict[str, Any]]:
        vistas, categorias = set(), []
        for servico in self._servicos(obj):
            categoria = servico.categoria
            if categoria.pk not in vistas:
                vistas.add(categoria.pk)
                categorias.append(
                    {"slug": categoria.slug, "nome": categoria.nome, "icone": categoria.icone}
                )
        return categorias

    def get_nota_media(self, obj) -> Optional[float]:
        return round(float(obj.nota_media), 1) if obj.nota_media is not None else None

    def get_total_servicos(self, obj) -> int:
        return len(self._servicos(obj))


class ServicoDoProfissionalSerializer(serializers.ModelSerializer):
    categoria = serializers.SerializerMethodField()
    preco_formatado = serializers.ReadOnlyField()

    class Meta:
        model = Servico
        fields = [
            "id",
            "titulo",
            "descricao",
            "categoria",
            "preco",
            "preco_formatado",
            "tipo_preco",
            "localizacao",
        ]
        read_only_fields = fields

    def get_categoria(self, obj) -> Dict[str, Any]:
        return {"slug": obj.categoria.slug, "nome": obj.categoria.nome}


class ProfissionalDetalheSerializer(ProfissionalSerializer):
    """Perfil publico completo: servicos e avaliacoes recebidas."""

    servicos = serializers.SerializerMethodField()
    avaliacoes = serializers.SerializerMethodField()
    distribuicao_notas = serializers.SerializerMethodField()

    class Meta(ProfissionalSerializer.Meta):
        fields = ProfissionalSerializer.Meta.fields + [
            "servicos",
            "avaliacoes",
            "distribuicao_notas",
        ]
        read_only_fields = fields

    def _avaliacoes(self, obj):
        return Avaliacao.objects.filter(contratacao__profissional=obj).select_related(
            "contratacao__cliente", "contratacao__servico"
        )

    def get_servicos(self, obj) -> List[Dict[str, Any]]:
        return ServicoDoProfissionalSerializer(self._servicos(obj), many=True).data

    def get_avaliacoes(self, obj) -> List[Dict[str, Any]]:
        recentes = self._avaliacoes(obj)[:20]
        return AvaliacaoSerializer(recentes, many=True, context=self.context).data

    def get_distribuicao_notas(self, obj) -> Dict[str, int]:
        contagem = {str(n): 0 for n in range(5, 0, -1)}
        for linha in self._avaliacoes(obj).values("nota").annotate(total=Count("id")):
            contagem[str(linha["nota"])] = linha["total"]
        return contagem


ORDENACOES = {
    "relevancia": [F("total_avaliacoes").desc(), F("nota_media").desc(nulls_last=True), "-date_joined"],
    "nota": [F("nota_media").desc(nulls_last=True), F("total_avaliacoes").desc()],
    "preco": [F("preco_minimo").asc(nulls_last=True)],
    "-preco": [F("preco_minimo").desc(nulls_last=True)],
    "recentes": ["-date_joined"],
}


@extend_schema_view(
    list=extend_schema(
        summary="Buscar profissionais",
        tags=["profissionais"],
        parameters=[
            OpenApiParameter("categoria", str, description="Slug da categoria"),
            OpenApiParameter("cidade", str),
            OpenApiParameter("search", str),
            OpenApiParameter("nota_min", float),
            OpenApiParameter("ordering", str, enum=list(ORDENACOES)),
        ],
    ),
    retrieve=extend_schema(summary="Perfil publico do profissional", tags=["profissionais"]),
)
class ProfissionalViewSet(viewsets.ReadOnlyModelViewSet):
    """Catalogo publico de profissionais (somente leitura)."""

    permission_classes = [AllowAny]
    filter_backends = []

    def get_serializer_class(self):
        if self.action == "retrieve":
            return ProfissionalDetalheSerializer
        return ProfissionalSerializer

    def get_queryset(self):
        consulta = consulta_profissionais()
        if self.action != "list":
            return consulta

        params = self.request.query_params
        categoria = params.get("categoria")
        if categoria:
            consulta = consulta.filter(
                Exists(
                    Servico.objects.filter(
                        usuario=OuterRef("pk"), ativo=True, categoria__slug=categoria
                    )
                )
            )

        cidade = (params.get("cidade") or "").strip()
        if cidade:
            consulta = consulta.filter(
                Q(endereco__icontains=cidade)
                | Exists(
                    Servico.objects.filter(
                        usuario=OuterRef("pk"), ativo=True, localizacao__icontains=cidade
                    )
                )
            )

        termo = (params.get("search") or "").strip()
        if termo:
            consulta = consulta.filter(
                Q(first_name__icontains=termo)
                | Q(last_name__icontains=termo)
                | Q(profissao__icontains=termo)
                | Q(bio__icontains=termo)
                | Exists(
                    Servico.objects.filter(usuario=OuterRef("pk"), ativo=True).filter(
                        Q(titulo__icontains=termo) | Q(descricao__icontains=termo)
                    )
                )
            )

        try:
            nota_min = float(params.get("nota_min") or 0)
        except ValueError:
            nota_min = 0
        if nota_min > 0:
            consulta = consulta.filter(nota_media__gte=nota_min)

        ordem = ORDENACOES.get(params.get("ordering") or "relevancia", ORDENACOES["relevancia"])
        return consulta.order_by(*ordem)


@extend_schema(
    summary="Numeros da plataforma",
    tags=["profissionais"],
    responses=inline_serializer(
        "Estatisticas",
        {
            "profissionais": serializers.IntegerField(),
            "servicos": serializers.IntegerField(),
            "contratacoes_concluidas": serializers.IntegerField(),
            "avaliacoes": serializers.IntegerField(),
            "nota_media": serializers.FloatField(allow_null=True),
        },
    ),
)
@api_view(["GET"])
@permission_classes([AllowAny])
def estatisticas(request):
    """Numeros reais exibidos na pagina inicial (nada inventado)."""
    avaliacoes = Avaliacao.objects.aggregate(media=Avg("nota"), total=Count("id"))
    return Response(
        {
            "profissionais": consulta_profissionais().count(),
            "servicos": Servico.objects.filter(ativo=True, usuario__is_active=True).count(),
            "contratacoes_concluidas": Contratacao.objects.filter(
                status=Contratacao.Status.CONCLUIDA
            ).count(),
            "avaliacoes": avaliacoes["total"],
            "nota_media": round(float(avaliacoes["media"]), 1) if avaliacoes["media"] else None,
        }
    )
