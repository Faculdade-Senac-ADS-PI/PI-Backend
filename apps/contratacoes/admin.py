"""
Painel administrativo de contratacoes e avaliacoes.
"""
from django.contrib import admin

from .models import Avaliacao, Contratacao


@admin.register(Contratacao)
class ContratacaoAdmin(admin.ModelAdmin):
    list_display = ("servico", "cliente", "profissional", "status", "criado_em")
    list_filter = ("status",)
    search_fields = ("servico__titulo", "cliente__email", "profissional__email")
    readonly_fields = ("criado_em", "atualizado_em", "concluida_em")


@admin.register(Avaliacao)
class AvaliacaoAdmin(admin.ModelAdmin):
    list_display = ("contratacao", "nota", "criado_em")
    list_filter = ("nota",)
    readonly_fields = ("criado_em",)
