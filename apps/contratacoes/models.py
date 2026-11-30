"""
Modelos de Contratacao e Avaliacao.

Fluxo de uma contratacao (regras de negocio):

    pendente --(profissional aceita)--> aceita --(profissional conclui)--> concluida
       |                                   |
       |--(profissional recusa)--> recusada |
       |--(cliente cancela)-----> cancelada <--(cliente cancela)

Somente o cliente de uma contratacao CONCLUIDA pode avaliar, e apenas
uma vez (decisao "Avaliacao so apos conclusao" no MADR).
O pagamento e combinado fora da plataforma (nenhum dado financeiro e
armazenado).
"""
import uuid

from django.conf import settings
from django.core.validators import MaxValueValidator, MinValueValidator
from django.db import models


class Contratacao(models.Model):
    """Pedido de contratacao de um servico feito por um cliente."""

    class Status(models.TextChoices):
        PENDENTE = "pendente", "Pendente"
        ACEITA = "aceita", "Aceita"
        RECUSADA = "recusada", "Recusada"
        CANCELADA = "cancelada", "Cancelada"
        CONCLUIDA = "concluida", "Concluida"

    # Transicoes permitidas: acao -> (status de origem, status de destino, quem pode)
    TRANSICOES = {
        "aceitar": ({Status.PENDENTE}, Status.ACEITA, "profissional"),
        "recusar": ({Status.PENDENTE}, Status.RECUSADA, "profissional"),
        "concluir": ({Status.ACEITA}, Status.CONCLUIDA, "profissional"),
        "cancelar": ({Status.PENDENTE, Status.ACEITA}, Status.CANCELADA, "cliente"),
    }

    id = models.UUIDField(primary_key=True, default=uuid.uuid4, editable=False)
    servico = models.ForeignKey(
        "servicos.Servico",
        on_delete=models.PROTECT,
        related_name="contratacoes",
        verbose_name="Servico",
    )
    cliente = models.ForeignKey(
        settings.AUTH_USER_MODEL,
        on_delete=models.CASCADE,
        related_name="contratacoes_feitas",
        verbose_name="Cliente",
    )
    profissional = models.ForeignKey(
        settings.AUTH_USER_MODEL,
        on_delete=models.CASCADE,
        related_name="contratacoes_recebidas",
        verbose_name="Profissional",
    )
    mensagem = models.TextField(
        max_length=1000,
        help_text="Descricao do que o cliente precisa",
        verbose_name="Mensagem",
    )
    status = models.CharField(
        max_length=20,
        choices=Status.choices,
        default=Status.PENDENTE,
        verbose_name="Status",
    )
    criado_em = models.DateTimeField(auto_now_add=True, verbose_name="Criado em")
    atualizado_em = models.DateTimeField(auto_now=True, verbose_name="Atualizado em")
    concluida_em = models.DateTimeField(null=True, blank=True, verbose_name="Concluida em")

    class Meta:
        verbose_name = "Contratacao"
        verbose_name_plural = "Contratacoes"
        ordering = ["-criado_em"]
        indexes = [
            models.Index(fields=["cliente", "status"]),
            models.Index(fields=["profissional", "status"]),
        ]

    def __str__(self):
        return f"{self.servico} - {self.cliente} ({self.get_status_display()})"

    def papel_de(self, usuario):
        """Retorna 'cliente', 'profissional' ou None para o usuario."""
        if usuario.pk == self.cliente_id:
            return "cliente"
        if usuario.pk == self.profissional_id:
            return "profissional"
        return None

    def acoes_disponiveis(self, usuario):
        """Lista as acoes que o usuario pode executar agora."""
        papel = self.papel_de(usuario)
        acoes = [
            acao
            for acao, (origens, _destino, quem) in self.TRANSICOES.items()
            if quem == papel and self.status in origens
        ]
        if (
            papel == "cliente"
            and self.status == self.Status.CONCLUIDA
            and not hasattr(self, "avaliacao")
        ):
            acoes.append("avaliar")
        return acoes


class Avaliacao(models.Model):
    """Avaliacao do cliente sobre uma contratacao concluida."""

    contratacao = models.OneToOneField(
        Contratacao,
        on_delete=models.CASCADE,
        related_name="avaliacao",
        verbose_name="Contratacao",
    )
    nota = models.PositiveSmallIntegerField(
        validators=[MinValueValidator(1), MaxValueValidator(5)],
        help_text="Nota de 1 a 5",
        verbose_name="Nota",
    )
    comentario = models.TextField(
        max_length=1000,
        blank=True,
        default="",
        verbose_name="Comentario",
    )
    criado_em = models.DateTimeField(auto_now_add=True, verbose_name="Criado em")

    class Meta:
        verbose_name = "Avaliacao"
        verbose_name_plural = "Avaliacoes"
        ordering = ["-criado_em"]
        constraints = [
            models.CheckConstraint(
                condition=models.Q(nota__gte=1) & models.Q(nota__lte=5),
                name="avaliacao_nota_entre_1_e_5",
            )
        ]

    def __str__(self):
        return f"{self.nota} estrela(s) - {self.contratacao}"
