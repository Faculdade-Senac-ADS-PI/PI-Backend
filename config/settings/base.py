"""
Configuracoes BASE do projeto.

Este arquivo contem todas as configuracoes compartilhadas entre
ambientes (desenvolvimento e producao). Cada ambiente pode
sobrescrever essas configuracoes conforme necessario.

Arquivos de ambiente:
    - development.py: Configuracoes para desenvolvimento (DEBUG=True)
    - production.py: Configuracoes para producao (DEBUG=False)
"""
import os
from pathlib import Path

from decouple import config

# Build paths inside the project like this: BASE_DIR / 'subdir'.
BASE_DIR = Path(__file__).resolve().parent.parent.parent

# SECURITY WARNING: keep the secret key used in production secret!
# A chave secreta NUNCA deve ser commitada no versionamento.
# Ela e carregada do arquivo .env (ou das variaveis de ambiente do servidor).
# Sem valor padrao aqui: development.py define uma chave so para uso local
# e production.py exige que a variavel exista.
SECRET_KEY = config("SECRET_KEY", default="")

# Application definition
# Lista de aplicacoes Django instaladas neste projeto
INSTALLED_APPS = [
    # Apps padrao do Django
    "django.contrib.admin",
    "django.contrib.auth",
    "django.contrib.contenttypes",
    "django.contrib.sessions",
    "django.contrib.messages",
    "django.contrib.staticfiles",
    # Apps de terceiros
    "rest_framework",  # Django REST Framework - framework de API
    "rest_framework_simplejwt",  # Autenticacao JWT
    "rest_framework_simplejwt.token_blacklist",  # Revogacao de tokens
    "corsheaders",  # Controle de CORS
    "django_filters",  # Filtros avancados para querysets
    "drf_spectacular",  # Geracao de documentacao OpenAPI (Swagger)
    # Apps do projeto
    "apps.core",  # Utilidades compartilhadas
    "apps.usuarios",  # Gerenciamento de usuarios
    "apps.servicos",  # Gerenciamento de servicos
    "apps.contratacoes",  # Contratacoes e avaliacoes
]

# Middleware - processam requisicoes/respostas em ordem
MIDDLEWARE = [
    "corsheaders.middleware.CorsMiddleware",  # CORS deve ser o primeiro
    "django.middleware.security.SecurityMiddleware",
    "whitenoise.middleware.WhiteNoiseMiddleware",
    "django.contrib.sessions.middleware.SessionMiddleware",
    "django.middleware.common.CommonMiddleware",
    "django.middleware.csrf.CsrfViewMiddleware",
    "django.contrib.auth.middleware.AuthenticationMiddleware",
    "django.contrib.messages.middleware.MessageMiddleware",
    "django.middleware.clickjacking.XFrameOptionsMiddleware",
]

ROOT_URLCONF = "config.urls"

TEMPLATES = [
    {
        "BACKEND": "django.template.backends.django.DjangoTemplates",
        "DIRS": [],
        "APP_DIRS": True,
        "OPTIONS": {
            "context_processors": [
                "django.template.context_processors.debug",
                "django.template.context_processors.request",
                "django.contrib.auth.context_processors.auth",
                "django.contrib.messages.context_processors.messages",
            ],
        },
    },
]

WSGI_APPLICATION = "config.wsgi.application"

# Password validation
# https://docs.djangoproject.com/en/stable/ref/settings/#auth-password-validators
AUTH_PASSWORD_VALIDATORS = [
    {
        "NAME": "django.contrib.auth.password_validation.UserAttributeSimilarityValidator",
    },
    {
        "NAME": "django.contrib.auth.password_validation.MinimumLengthValidator",
    },
    {
        "NAME": "django.contrib.auth.password_validation.CommonPasswordValidator",
    },
    {
        "NAME": "django.contrib.auth.password_validation.NumericPasswordValidator",
    },
]

# Custom User Model
# Define o modelo de usuario customizado para o projeto
AUTH_USER_MODEL = "usuarios.Usuario"

# Login por e-mail (ou nome de usuario) - ver apps/usuarios/backends.py
AUTHENTICATION_BACKENDS = ["apps.usuarios.backends.EmailOuUsuarioBackend"]

# Internationalization
LANGUAGE_CODE = "pt-br"
TIME_ZONE = "America/Sao_Paulo"
USE_I18N = True
USE_TZ = True

# Static files (CSS, JavaScript, Images)
# https://docs.djangoproject.com/en/stable/howto/static-files/
STATIC_URL = "static/"
STATIC_ROOT = BASE_DIR / "staticfiles"

# Media files (uploads de imagens)
MEDIA_URL = "media/"
MEDIA_ROOT = BASE_DIR / "media"

# Default primary key field type
DEFAULT_AUTO_FIELD = "django.db.models.BigAutoField"

# ---------------------------------------------------------------------------
# Django REST Framework
# Configuracoes globais do framework de API
# ---------------------------------------------------------------------------
REST_FRAMEWORK = {
    # Autenticacao padrao: JWT em todas as rotas protegidas
    "DEFAULT_AUTHENTICATION_CLASSES": [
        "rest_framework_simplejwt.authentication.JWTAuthentication",
    ],
    # Permissao padrao: apenas usuarios autenticados podem acessar
    # Rotas publicas precisam sobrescrever com AllowAny
    "DEFAULT_PERMISSION_CLASSES": [
        "rest_framework.permissions.IsAuthenticated",
    ],
    # Filtros: busca, filtragem por campos e ordenacao
    "DEFAULT_FILTER_BACKENDS": [
        "django_filters.rest_framework.DjangoFilterBackend",
        "rest_framework.filters.SearchFilter",
        "rest_framework.filters.OrderingFilter",
    ],
    # Paginacao: 20 itens por pagina
    "DEFAULT_PAGINATION_CLASS": "apps.core.pagination.PadraoPaginacao",
    "PAGE_SIZE": 20,
    # Gerador de schema OpenAPI para documentacao
    "DEFAULT_SCHEMA_CLASS": "drf_spectacular.openapi.AutoSchema",
    # Throttling: limitacao de taxa de requisicoes
    # - anon/user: limite geral por IP (visitante) ou por usuario logado
    # - login/registro/contratacao: limites mais rigidos nas rotas sensiveis
    #   (aplicados com throttle_scope nas views)
    "DEFAULT_THROTTLE_CLASSES": [
        "rest_framework.throttling.AnonRateThrottle",
        "rest_framework.throttling.UserRateThrottle",
        "rest_framework.throttling.ScopedRateThrottle",
    ],
    "DEFAULT_THROTTLE_RATES": {
        "anon": config("THROTTLE_ANON", default="600/hour"),
        "user": config("THROTTLE_USER", default="2000/hour"),
        "login": config("THROTTLE_LOGIN", default="5/min"),
        "registro": config("THROTTLE_REGISTRO", default="10/hour"),
        "token": config("THROTTLE_TOKEN", default="30/min"),
        "contratacao": config("THROTTLE_CONTRATACAO", default="30/hour"),
    },
    # Quantos proxies existem na frente da API (Render = 1).
    # Sem isso, o IP do cliente pode ser forjado pelo cabecalho
    # X-Forwarded-For e o rate limit deixa de funcionar.
    "NUM_PROXIES": config("NUM_PROXIES", default=None, cast=lambda v: int(v) if v not in (None, "") else None),
    # Handler de excecoes customizado
    "EXCEPTION_HANDLER": "apps.core.exceptions.handler_excecao_customizado",
}

# ---------------------------------------------------------------------------
# SimpleJWT - Configuracao de autenticacao JWT
# ---------------------------------------------------------------------------
from datetime import timedelta

SIMPLE_JWT = {
    # Tempo de vida do access token (curto para seguranca)
    "ACCESS_TOKEN_LIFETIME": timedelta(minutes=60),
    # Tempo de vida do refresh token (longo para conveniencia)
    "REFRESH_TOKEN_LIFETIME": timedelta(days=7),
    # Rotaciona o refresh token a cada uso (seguranca adicional)
    "ROTATE_REFRESH_TOKENS": True,
    # Invalida o refresh token anterior apos rotacionar
    "BLACKLIST_AFTER_ROTATION": True,
    # Header de autenticacao: Bearer <token>
    "AUTH_HEADER_TYPES": ("Bearer",),
}

# ---------------------------------------------------------------------------
# drf-spectacular - Configuracao do gerador de documentacao OpenAPI
# ---------------------------------------------------------------------------
SPECTACULAR_SETTINGS = {
    "TITLE": "ChamaServ API",
    "DESCRIPTION": (
        "API REST para plataforma de divulgacao e venda de servicos. "
        "Permite que profissionais e empresas publiquem seus servicos "
        "e que clientes encontrem e contratem profissionais."
    ),
    "VERSION": "1.0.0",
    "SERVE_INCLUDE_SCHEMA": False,
    # Separa schemas de entrada e saida nos componentes
    "COMPONENT_SPLIT_REQUEST": True,
    # Prefixo para geracao dos operation_id
    "SCHEMA_PATH_PREFIX": "/api/v1/",
    # Configuracao de seguranca para o Swagger UI (botao Authorize)
    "SECURITY": [{"BearerAuth": []}],
    "APPEND_COMPONENTS": {
        "securitySchemes": {
            "BearerAuth": {
                "type": "http",
                "scheme": "bearer",
                "bearerFormat": "JWT",
            }
        }
    },
    # Tags para organizar os endpoints na documentacao
    "TAGS": [
        {"name": "auth", "description": "Autenticacao e gerenciamento de tokens"},
        {"name": "usuarios", "description": "Gerenciamento de perfis de usuarios"},
        {"name": "servicos", "description": "CRUD de servicos"},
        {"name": "categorias", "description": "Listagem de categorias de servicos"},
        {"name": "profissionais", "description": "Catalogo publico de profissionais"},
        {"name": "contratacoes", "description": "Pedidos de contratacao e avaliacoes"},
    ],
    # Configuracoes do Swagger UI
    "SWAGGER_UI_SETTINGS": {
        "deepLinking": True,
        "persistAuthorization": True,
        "displayOperationId": False,
    },
}

# ---------------------------------------------------------------------------
# CORS - Configuracao de acesso cross-origin
# ---------------------------------------------------------------------------
# Somente os enderecos listados aqui podem chamar a API pelo navegador.
# Em producao, coloque apenas o dominio do frontend (ex.: Vercel).
# Observacao: CORS so vale para navegadores; a protecao da API contra
# outros clientes vem do JWT, das permissoes e do rate limit.
def separar_lista(valor):
    return [item.strip() for item in valor.split(",") if item.strip()]


CORS_ALLOWED_ORIGINS = config(
    "CORS_ALLOWED_ORIGINS",
    default="http://localhost:5173,http://127.0.0.1:5173",
    cast=separar_lista,
)
CSRF_TRUSTED_ORIGINS = config("CSRF_TRUSTED_ORIGINS", default="", cast=separar_lista)

# ---------------------------------------------------------------------------
# Cache - usado pelo rate limit (contagem de requisicoes)
# ---------------------------------------------------------------------------
# Em producao e trocado por um cache no banco, compartilhado entre os
# processos do gunicorn (ver production.py).
CACHES = {
    "default": {
        "BACKEND": "django.core.cache.backends.locmem.LocMemCache",
    }
}

# ---------------------------------------------------------------------------
# Rotas sensiveis
# ---------------------------------------------------------------------------
# Caminho do painel administrativo (troque em producao para dificultar
# ataques automatizados) e se a documentacao Swagger fica publica.
ADMIN_URL = config("ADMIN_URL", default="admin/")
API_DOCS_PUBLICAS = config("API_DOCS_PUBLICAS", default=True, cast=bool)

# ---------------------------------------------------------------------------
# Imagens - Tamanhos maximos para upload
# ---------------------------------------------------------------------------
FILE_UPLOAD_MAX_MEMORY_SIZE = 5 * 1024 * 1024  # 5MB
DATA_UPLOAD_MAX_MEMORY_SIZE = 5 * 1024 * 1024  # 5MB
