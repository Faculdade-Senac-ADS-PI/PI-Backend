"""
Views utilitarias compartilhadas.
"""
from django.http import JsonResponse
from django.views.decorators.http import require_GET


@require_GET
def health(request):
    """
    Verificacao de saude da API.

    Usada pelo Render para saber se o servidor subiu. Nao consulta o
    banco, para responder rapido e nao gastar conexoes.
    """
    return JsonResponse({"status": "ok"})
