"""
Rotas de URL do app de servicos.

Endpoints de servicos e categorias:
    GET    /api/v1/servicos/          -> Lista servicos (publico)
    POST   /api/v1/servicos/          -> Cria servico (profissional logado)
    GET    /api/v1/servicos/{id}/     -> Detalha servico (publico)
    PUT    /api/v1/servicos/{id}/     -> Atualiza servico (dono)
    PATCH  /api/v1/servicos/{id}/     -> Atualiza parcialmente (dono)
    DELETE /api/v1/servicos/{id}/     -> Remove servico (dono)
    GET    /api/v1/servicos/?meus=true -> Apenas servicos do usuario

    GET    /api/v1/categorias/        -> Lista categorias
    GET    /api/v1/categorias/{id}/   -> Detalha categoria

    GET    /api/v1/profissionais/      -> Catalogo publico de profissionais
    GET    /api/v1/profissionais/{id}/ -> Perfil publico do profissional
    GET    /api/v1/estatisticas/       -> Numeros reais da plataforma
"""
from django.urls import path
from rest_framework.routers import DefaultRouter

from .profissionais import ProfissionalViewSet, estatisticas
from .views import CategoriaViewSet, ServicoViewSet

# Router do DRF - gera automaticamente os endpoints CRUD
# padrao (rota, viewset, basename)
router = DefaultRouter()
router.register("servicos", ServicoViewSet, basename="servicos")
router.register("categorias", CategoriaViewSet, basename="categorias")
router.register("profissionais", ProfissionalViewSet, basename="profissionais")

urlpatterns = [
    path("estatisticas/", estatisticas, name="estatisticas"),
] + router.urls
