"""
Configuracoes de PRODUCAO.

Usadas quando o projeto e implantado em ambiente real (Render + Supabase).
DEBUG=False, seguranca reforcada, HTTPS obrigatorio.

Todas as credenciais vem de variaveis de ambiente configuradas no painel
do servidor. NUNCA commite o arquivo .env com valores reais!
Veja .env.example e DEPLOY.md.
"""
import dj_database_url
from django.core.exceptions import ImproperlyConfigured

from .base import *  # noqa: F401, F403
from decouple import config

DEBUG = False

if not SECRET_KEY:  # noqa: F405
    raise ImproperlyConfigured(
        "Defina a variavel de ambiente SECRET_KEY antes de iniciar em producao."
    )

ALLOWED_HOSTS = config("ALLOWED_HOSTS", default="", cast=separar_lista)  # noqa: F405

# Render: o nome do servico vem nesta variavel; entra automaticamente.
_render_host = config("RENDER_EXTERNAL_HOSTNAME", default="")
if _render_host and _render_host not in ALLOWED_HOSTS:
    ALLOWED_HOSTS.append(_render_host)
if not ALLOWED_HOSTS:
    raise ImproperlyConfigured("Defina a variavel de ambiente ALLOWED_HOSTS.")

# ---------------------------------------------------------------------------
# Banco de dados (Supabase ou Neon)
# ---------------------------------------------------------------------------
# Usa a string de conexao completa, por exemplo:
#   postgresql://usuario:senha@host:6543/postgres
# SSL e obrigatorio nos dois servicos.
DATABASES = {
    "default": dj_database_url.config(
        env="DATABASE_URL",
        conn_max_age=config("DB_CONN_MAX_AGE", default=60, cast=int),
        conn_health_checks=True,
        ssl_require=True,
    )
}
if not DATABASES["default"]:
    raise ImproperlyConfigured("Defina a variavel de ambiente DATABASE_URL.")

# O pooler do Supabase (porta 6543, modo transaction) nao suporta
# cursores no servidor; sem isto algumas consultas travam.
if str(DATABASES["default"].get("PORT")) == "6543" or config(
    "DB_USA_POOLER", default=False, cast=bool
):
    DATABASES["default"]["DISABLE_SERVER_SIDE_CURSORS"] = True
    DATABASES["default"]["CONN_MAX_AGE"] = 0

# ---------------------------------------------------------------------------
# Cache compartilhado entre os processos do gunicorn
# ---------------------------------------------------------------------------
# Necessario para o rate limit contar certo. A tabela e criada no build
# com "python manage.py createcachetable".
CACHES = {
    "default": {
        "BACKEND": "django.core.cache.backends.db.DatabaseCache",
        "LOCATION": "cache_chamaserv",
    }
}

# Render coloca 1 proxy na frente da aplicacao
REST_FRAMEWORK["NUM_PROXIES"] = config("NUM_PROXIES", default=1, cast=int)  # noqa: F405

# ---------------------------------------------------------------------------
# Arquivos estaticos e uploads
# ---------------------------------------------------------------------------
# Estaticos (admin, Swagger): servidos pelo WhiteNoise.
# Uploads (fotos de perfil): Supabase Storage via protocolo S3, pois o disco
# do Render e apagado a cada deploy. Se as variaveis nao existirem, usa o
# disco local (apenas para testes).
STORAGES = {
    "default": {"BACKEND": "django.core.files.storage.FileSystemStorage"},
    "staticfiles": {
        "BACKEND": "whitenoise.storage.CompressedManifestStaticFilesStorage"
    },
}
if config("STORAGE_BUCKET", default=""):
    STORAGES["default"] = {
        "BACKEND": "storages.backends.s3.S3Storage",
        "OPTIONS": {
            "bucket_name": config("STORAGE_BUCKET"),
            "endpoint_url": config("STORAGE_ENDPOINT_URL"),
            "region_name": config("STORAGE_REGION", default="us-east-1"),
            "access_key": config("STORAGE_ACCESS_KEY"),
            "secret_key": config("STORAGE_SECRET_KEY"),
            "custom_domain": config("STORAGE_PUBLIC_DOMAIN", default=None),
            "querystring_auth": False,
            "file_overwrite": False,
            "default_acl": None,
        },
    }

# ---------------------------------------------------------------------------
# Seguranca HTTPS e cabecalhos
# ---------------------------------------------------------------------------
SECURE_SSL_REDIRECT = config("SECURE_SSL_REDIRECT", default=True, cast=bool)
SECURE_PROXY_SSL_HEADER = ("HTTP_X_FORWARDED_PROTO", "https")
# A verificacao de saude do Render chega por HTTP interno
SECURE_REDIRECT_EXEMPT = [r"^api/v1/health/$"]
SECURE_HSTS_SECONDS = 31536000  # 1 ano
SECURE_HSTS_INCLUDE_SUBDOMAINS = True
SECURE_HSTS_PRELOAD = True
SESSION_COOKIE_SECURE = True
CSRF_COOKIE_SECURE = True
SECURE_CONTENT_TYPE_NOSNIFF = True
SECURE_REFERRER_POLICY = "same-origin"
X_FRAME_OPTIONS = "DENY"

# CORS: apenas as origens listadas em CORS_ALLOWED_ORIGINS (dominio do front)
CORS_ALLOW_ALL_ORIGINS = False

# Swagger fechado por padrao em producao (libere com API_DOCS_PUBLICAS=True)
API_DOCS_PUBLICAS = config("API_DOCS_PUBLICAS", default=False, cast=bool)

# ---------------------------------------------------------------------------
# Logs no console (o Render guarda e exibe no painel)
# ---------------------------------------------------------------------------
LOGGING = {
    "version": 1,
    "disable_existing_loggers": False,
    "formatters": {
        "verbose": {
            "format": "[{asctime}] {levelname} {name} {message}",
            "style": "{",
        },
    },
    "handlers": {
        "console": {
            "class": "logging.StreamHandler",
            "formatter": "verbose",
        },
    },
    "root": {"handlers": ["console"], "level": "WARNING"},
    "loggers": {
        "django": {"handlers": ["console"], "level": "WARNING", "propagate": False},
        "apps": {"handlers": ["console"], "level": "INFO", "propagate": False},
    },
}
