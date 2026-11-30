"""
Serializers de contratacoes e avaliacoes.
"""
from typing import Any, Dict, List, Optional

from rest_framework import serializers

from apps.servicos.models import Servico

from .models import Avaliacao, Contratacao


def resumo_usuario(usuario, request=None, com_contato=False) -> Dict[str, Any]:
    """Dados publicos minimos de um usuario (LGPD: so o necessario)."""
    foto = None
    if usuario.foto_perfil:
        foto = usuario.foto_perfil.url
        if request is not None and foto.startswith("/"):
            foto = request.build_absolute_uri(foto)
    dados = {
        "id": str(usuario.id),
        "nome": usuario.get_full_name() or usuario.first_name or "Usuario",
        "foto_perfil": foto,
    }
    if com_contato:
        dados["telefone"] = usuario.telefone
        dados["email"] = usuario.email
    return dados


class AvaliacaoSerializer(serializers.ModelSerializer):
    """Avaliacao exibida publicamente no perfil do profissional."""

    cliente = serializers.SerializerMethodField()
    servico = serializers.CharField(source="contratacao.servico.titulo", read_only=True)

    class Meta:
        model = Avaliacao
        fields = ["id", "nota", "comentario", "criado_em", "cliente", "servico"]
        read_only_fields = fields

    def get_cliente(self, obj) -> Dict[str, Any]:
        cliente = obj.contratacao.cliente
        # Exibe so o primeiro nome do cliente na avaliacao publica
        return {
            "nome": cliente.first_name or "Cliente",
            "foto_perfil": resumo_usuario(cliente, self.context.get("request"))["foto_perfil"],
        }


class AvaliarSerializer(serializers.ModelSerializer):
    """Entrada da acao de avaliar."""

    class Meta:
        model = Avaliacao
        fields = ["nota", "comentario"]


class ContratacaoSerializer(serializers.ModelSerializer):
    """Leitura de uma contratacao, do ponto de vista de quem pede."""

    status_display = serializers.CharField(source="get_status_display", read_only=True)
    servico = serializers.SerializerMethodField()
    cliente = serializers.SerializerMethodField()
    profissional = serializers.SerializerMethodField()
    avaliacao = serializers.SerializerMethodField()
    papel = serializers.SerializerMethodField()
    acoes = serializers.SerializerMethodField()

    class Meta:
        model = Contratacao
        fields = [
            "id",
            "status",
            "status_display",
            "mensagem",
            "criado_em",
            "atualizado_em",
            "concluida_em",
            "servico",
            "cliente",
            "profissional",
            "avaliacao",
            "papel",
            "acoes",
        ]
        read_only_fields = fields

    def _usuario(self):
        return self.context["request"].user

    def _contato_liberado(self, obj) -> bool:
        # Telefone e e-mail so aparecem depois que o profissional aceita
        return obj.status in (Contratacao.Status.ACEITA, Contratacao.Status.CONCLUIDA)

    def get_servico(self, obj) -> Dict[str, Any]:
        servico = obj.servico
        return {
            "id": str(servico.id),
            "titulo": servico.titulo,
            "categoria": servico.categoria.nome,
            "preco": servico.preco,
            "preco_formatado": servico.preco_formatado,
        }

    def get_cliente(self, obj) -> Dict[str, Any]:
        return resumo_usuario(
            obj.cliente, self.context.get("request"), com_contato=self._contato_liberado(obj)
        )

    def get_profissional(self, obj) -> Dict[str, Any]:
        return resumo_usuario(
            obj.profissional,
            self.context.get("request"),
            com_contato=self._contato_liberado(obj),
        )

    def get_avaliacao(self, obj) -> Optional[Dict[str, Any]]:
        avaliacao = getattr(obj, "avaliacao", None)
        if avaliacao is None:
            return None
        return {
            "nota": avaliacao.nota,
            "comentario": avaliacao.comentario,
            "criado_em": avaliacao.criado_em,
        }

    def get_papel(self, obj) -> Optional[str]:
        return obj.papel_de(self._usuario())

    def get_acoes(self, obj) -> List[str]:
        return obj.acoes_disponiveis(self._usuario())


class ContratacaoCreateSerializer(serializers.ModelSerializer):
    """Criacao de um pedido de contratacao pelo cliente."""

    servico = serializers.PrimaryKeyRelatedField(
        queryset=Servico.objects.select_related("usuario")
    )

    class Meta:
        model = Contratacao
        fields = ["servico", "mensagem"]

    def validate_mensagem(self, value):
        value = value.strip()
        if len(value) < 10:
            raise serializers.ValidationError(
                "Descreva o que voce precisa (minimo de 10 caracteres)."
            )
        return value

    def validate(self, attrs):
        usuario = self.context["request"].user
        servico = attrs["servico"]
        profissional = servico.usuario

        if not servico.ativo:
            raise serializers.ValidationError({"servico": "Este servico nao esta disponivel."})
        if profissional.pk == usuario.pk:
            raise serializers.ValidationError(
                {"servico": "Voce nao pode contratar o seu proprio servico."}
            )
        if not profissional.aceitando_pedidos:
            raise serializers.ValidationError(
                {"servico": "Este profissional nao esta aceitando novos pedidos no momento."}
            )
        if Contratacao.objects.filter(
            servico=servico,
            cliente=usuario,
            status__in=[Contratacao.Status.PENDENTE, Contratacao.Status.ACEITA],
        ).exists():
            raise serializers.ValidationError(
                {"servico": "Voce ja tem um pedido em aberto para este servico."}
            )
        return attrs

    def create(self, validated_data):
        servico = validated_data["servico"]
        return Contratacao.objects.create(
            cliente=self.context["request"].user,
            profissional=servico.usuario,
            **validated_data,
        )
