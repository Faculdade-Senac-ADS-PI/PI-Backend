"""
Rotas do app de contratacoes (ver views.py para a lista de endpoints).
"""
from rest_framework.routers import DefaultRouter

from .views import ContratacaoViewSet

router = DefaultRouter()
router.register("contratacoes", ContratacaoViewSet, basename="contratacoes")

urlpatterns = router.urls
