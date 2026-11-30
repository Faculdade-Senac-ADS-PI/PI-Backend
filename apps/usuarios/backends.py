"""
Backend de autenticacao por e-mail.

O modelo de usuario herda o login por "username" do Django, mas a
plataforma usa o e-mail como identificador. Este backend aceita tanto o
e-mail quanto o nome de usuario, sem diferenciar maiusculas/minusculas.
"""
from django.contrib.auth import get_user_model
from django.contrib.auth.backends import ModelBackend
from django.db.models import Q


class EmailOuUsuarioBackend(ModelBackend):
    """Autentica pelo e-mail (ou username) e senha."""

    def authenticate(self, request, username=None, password=None, email=None, **kwargs):
        identificador = (email or username or "").strip()
        if not identificador or password is None:
            return None

        User = get_user_model()
        usuario = (
            User.objects.filter(
                Q(email__iexact=identificador) | Q(username__iexact=identificador)
            )
            .order_by("date_joined")
            .first()
        )
        if usuario is None:
            # Executa o hash mesmo assim para nao revelar, pelo tempo de
            # resposta, se o e-mail existe (protecao contra enumeracao).
            User().set_password(password)
            return None

        if usuario.check_password(password) and self.user_can_authenticate(usuario):
            return usuario
        return None
