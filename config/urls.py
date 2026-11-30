"""
Rotas principais do projeto.

Organiza as URLs em tres grupos:
    1. Painel administrativo (caminho definido por ADMIN_URL, padrao /admin/)
    2. API (/api/v1/)
    3. Verificacao de saude (/api/v1/health/), usada pelo Render

A documentacao da API (Swagger/ReDoc) fica disponivel quando
API_DOCS_PUBLICAS=True (padrao em desenvolvimento):
    GET /api/docs/        -> Swagger UI interativo
    GET /api/redoc/       -> ReDoc documentacao
    GET /api/schema/      -> Schema OpenAPI (YAML/JSON)
"""
from django.conf import settings
from django.conf.urls.static import static
from django.contrib import admin
from django.urls import include, path
from drf_spectacular.views import (
    SpectacularAPIView,
    SpectacularRedocView,
    SpectacularSwaggerView,
)

from apps.core.views import health

urlpatterns = [
    # Admin do Django (caminho configuravel para dificultar ataques)
    path(settings.ADMIN_URL, admin.site.urls),

    # Verificacao de saude (sem autenticacao, sem acesso ao banco)
    path("api/v1/health/", health, name="health"),

    # API v1 - rotas de autenticacao
    path(
        "api/v1/auth/",
        include("apps.usuarios.urls"),
    ),

    # API v1 - servicos, categorias, profissionais e estatisticas
    path("api/v1/", include("apps.servicos.urls")),

    # API v1 - contratacoes e avaliacoes
    path("api/v1/", include("apps.contratacoes.urls")),
]

# Documentacao OpenAPI (Swagger) - fechada em producao por padrao
if settings.API_DOCS_PUBLICAS:
    urlpatterns += [
        path("api/schema/", SpectacularAPIView.as_view(), name="schema"),
        path(
            "api/docs/",
            SpectacularSwaggerView.as_view(url_name="schema"),
            name="swagger-ui",
        ),
        path(
            "api/redoc/",
            SpectacularRedocView.as_view(url_name="schema"),
            name="redoc",
        ),
    ]

# Em desenvolvimento, serve o diretorio /media/ para as imagens
if settings.DEBUG:
    urlpatterns += static(settings.MEDIA_URL, document_root=settings.MEDIA_ROOT)
    urlpatterns += static(settings.STATIC_URL, document_root=settings.STATIC_ROOT)
