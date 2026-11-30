#!/usr/bin/env bash
# Build do backend no Render (executado a cada deploy).
# Instala dependencias, prepara os arquivos estaticos e atualiza o banco.
set -o errexit

pip install --upgrade pip
pip install -r requirements.txt

python manage.py collectstatic --no-input
python manage.py migrate --no-input
python manage.py createcachetable

# Cria o administrador na primeira vez, se as variaveis existirem
# (o plano gratuito do Render nao tem terminal para o createsuperuser).
if [[ -n "${DJANGO_SUPERUSER_EMAIL:-}" && -n "${DJANGO_SUPERUSER_PASSWORD:-}" ]]; then
  export DJANGO_SUPERUSER_USERNAME="${DJANGO_SUPERUSER_USERNAME:-$DJANGO_SUPERUSER_EMAIL}"
  python manage.py createsuperuser --no-input || echo "Administrador ja existe, seguindo."
fi
