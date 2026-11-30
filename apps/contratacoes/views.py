"""
Views de contratacoes e avaliacoes.

Endpoints:
    GET  /api/v1/contratacoes/                 -> Minhas contratacoes
         ?papel=cliente|profissional            (filtra pelo meu papel)
         ?status=pendente|aceita|...            (filtra pelo status)
    POST /api/v1/contratacoes/                 -> Pedir um servico
    GET  /api/v1/contratacoes/{id}/            -> Detalhe (so participantes)
    POST /api/v1/contratacoes/{id}/aceitar/    -> Profissional aceita
    POST /api/v1/contratacoes/{id}/recusar/    -> Profissional recusa
    POST /api/v1/contratacoes/{id}/concluir/   -> Profissional conclui
    POST /api/v1/contratacoes/{id}/cancelar/   -> Cliente cancela
    POST /api/v1/contratacoes/{id}/avaliar/    -> Cliente avalia (apos concluir)
"""
from django.db import transaction
from django.db.models import Q
from django.utils import timezone
from drf_spectacular.utils import OpenApiParameter, extend_schema, extend_schema_view
from rest_framework import mixins, status, viewsets
from rest_framework.decorators import action
from rest_framework.exceptions import PermissionDenied, ValidationError
from rest_framework.permissions import IsAuthenticated
from rest_framework.response import Response

from .models import Avaliacao, Contratacao
from .serializers import AvaliarSerializer, ContratacaoCreateSerializer, ContratacaoSerializer


@extend_schema_view(
    list=extend_schema(
        summary="Minhas contratacoes",
        tags=["contratacoes"],
        parameters=[
            OpenApiParameter("papel", str, enum=["cliente", "profissional"]),
            OpenApiParameter("status", str, enum=[s for s, _ in Contratacao.Status.choices]),
        ],
    ),
    create=extend_schema(summary="Pedir um servico", tags=["contratacoes"]),
    retrieve=extend_schema(summary="Detalhar contratacao", tags=["contratacoes"]),
)
class ContratacaoViewSet(
    mixins.ListModelMixin,
    mixins.RetrieveModelMixin,
    mixins.CreateModelMixin,
    viewsets.GenericViewSet,
):
    """Pedidos de contratacao entre clientes e profissionais."""

    permission_classes = [IsAuthenticated]
    filter_backends = []

    def get_throttles(self):
        # Limite extra apenas para a criacao de pedidos (evita spam)
        self.throttle_scope = "contratacao" if self.action == "create" else None
        return super().get_throttles()

    def get_queryset(self):
        if getattr(self, "swagger_fake_view", False):  # geracao do Swagger
            return Contratacao.objects.none()
        usuario = self.request.user
        consulta = (
            Contratacao.objects.filter(Q(cliente=usuario) | Q(profissional=usuario))
            .select_related(
                "servico__categoria", "cliente", "profissional", "avaliacao"
            )
        )
        papel = self.request.query_params.get("papel")
        if papel == "cliente":
            consulta = consulta.filter(cliente=usuario)
        elif papel == "profissional":
            consulta = consulta.filter(profissional=usuario)
        situacao = self.request.query_params.get("status")
        if situacao in Contratacao.Status.values:
            consulta = consulta.filter(status=situacao)
        return consulta

    def get_serializer_class(self):
        if self.action == "create":
            return ContratacaoCreateSerializer
        if self.action == "avaliar":
            return AvaliarSerializer
        return ContratacaoSerializer

    def create(self, request, *args, **kwargs):
        entrada = ContratacaoCreateSerializer(data=request.data, context={"request": request})
        entrada.is_valid(raise_exception=True)
        contratacao = entrada.save()
        saida = ContratacaoSerializer(contratacao, context={"request": request})
        return Response(saida.data, status=status.HTTP_201_CREATED)

    def _mudar_status(self, request, acao):
        with transaction.atomic():
            contratacao = (
                Contratacao.objects.select_for_update()
                .filter(pk=self.get_object().pk)
                .get()
            )
            origens, destino, quem = Contratacao.TRANSICOES[acao]
            if contratacao.papel_de(request.user) != quem:
                raise PermissionDenied(f"Somente o {quem} pode {acao} esta contratacao.")
            if contratacao.status not in origens:
                raise ValidationError(
                    {"status": f"Nao e possivel {acao} uma contratacao {contratacao.get_status_display().lower()}."}
                )
            contratacao.status = destino
            if destino == Contratacao.Status.CONCLUIDA:
                contratacao.concluida_em = timezone.now()
            contratacao.save(update_fields=["status", "concluida_em", "atualizado_em"])
        contratacao = self.get_queryset().get(pk=contratacao.pk)
        return Response(ContratacaoSerializer(contratacao, context={"request": request}).data)

    @extend_schema(summary="Aceitar pedido", tags=["contratacoes"], request=None)
    @action(detail=True, methods=["post"])
    def aceitar(self, request, pk=None):
        return self._mudar_status(request, "aceitar")

    @extend_schema(summary="Recusar pedido", tags=["contratacoes"], request=None)
    @action(detail=True, methods=["post"])
    def recusar(self, request, pk=None):
        return self._mudar_status(request, "recusar")

    @extend_schema(summary="Marcar como concluida", tags=["contratacoes"], request=None)
    @action(detail=True, methods=["post"])
    def concluir(self, request, pk=None):
        return self._mudar_status(request, "concluir")

    @extend_schema(summary="Cancelar pedido", tags=["contratacoes"], request=None)
    @action(detail=True, methods=["post"])
    def cancelar(self, request, pk=None):
        return self._mudar_status(request, "cancelar")

    @extend_schema(
        summary="Avaliar contratacao concluida",
        tags=["contratacoes"],
        request=AvaliarSerializer,
        responses=ContratacaoSerializer,
    )
    @action(detail=True, methods=["post"])
    def avaliar(self, request, pk=None):
        contratacao = self.get_object()
        if contratacao.papel_de(request.user) != "cliente":
            raise PermissionDenied("Somente o cliente pode avaliar esta contratacao.")
        if contratacao.status != Contratacao.Status.CONCLUIDA:
            raise ValidationError({"status": "So e possivel avaliar depois que o servico for concluido."})
        if Avaliacao.objects.filter(contratacao=contratacao).exists():
            raise ValidationError({"avaliacao": "Esta contratacao ja foi avaliada."})

        entrada = AvaliarSerializer(data=request.data)
        entrada.is_valid(raise_exception=True)
        entrada.save(contratacao=contratacao)

        contratacao = self.get_queryset().get(pk=contratacao.pk)
        return Response(
            ContratacaoSerializer(contratacao, context={"request": request}).data,
            status=status.HTTP_201_CREATED,
        )
