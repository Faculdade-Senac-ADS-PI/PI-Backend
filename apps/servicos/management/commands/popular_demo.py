"""
Cria perfis de DEMONSTRACAO para testar o site localmente ou na apresentacao.

Uso:
    python manage.py popular_demo            # cria os perfis
    python manage.py popular_demo --remover  # apaga tudo o que foi criado

Os perfis sao ficticios e identificados como "(demonstracao)". As contas
nao tem senha utilizavel (ninguem consegue entrar com elas). Nao rode em
producao se o site estiver aberto ao publico.
"""
from django.contrib.auth import get_user_model
from django.core.management.base import BaseCommand
from django.db import transaction

from apps.servicos.models import Categoria, Servico

Usuario = get_user_model()

DOMINIO = "demo.chamaserv.local"

PERFIS = [
    ("Carlos", "Pereira", "Eletricista", "Fortaleza, CE", 12, "eletrica",
     [("Instalação de tomadas e interruptores", 80), ("Revisão de quadro de energia", 220)]),
    ("Mariana", "Souza", "Pintora residencial", "Fortaleza, CE", 8, "pintura",
     [("Pintura interna de apartamento", 900), ("Textura e grafiato", 450)]),
    ("João", "Almeida", "Encanador", "Caucaia, CE", 15, "hidraulica",
     [("Conserto de vazamentos", 120), ("Instalação de chuveiro", 90)]),
    ("Fernanda", "Lima", "Técnica em informática", "Maracanaú, CE", 5, "informatica",
     [("Formatação e limpeza de computador", 100)]),
    ("Paulo", "Dias", "Pedreiro", "Fortaleza, CE", 18, "reformas",
     [("Assentamento de piso e revestimento", 60), ("Pequenas reformas", None)]),
    ("Laura", "Fernandes", "Diarista", "Eusébio, CE", 4, "limpeza",
     [("Limpeza residencial completa", 150), ("Limpeza pós-obra", 280)]),
]


class Command(BaseCommand):
    help = "Cria (ou remove) perfis de demonstracao ficticios."

    def add_arguments(self, parser):
        parser.add_argument("--remover", action="store_true", help="Apaga os perfis de demonstracao")

    @transaction.atomic
    def handle(self, *args, **opcoes):
        demo = Usuario.objects.filter(email__endswith=f"@{DOMINIO}")
        if opcoes["remover"]:
            Servico.objects.filter(usuario__in=demo).delete()
            total, _ = demo.delete()
            self.stdout.write(self.style.SUCCESS(f"Removidos {total} registros de demonstracao."))
            return

        criados = 0
        for nome, sobrenome, profissao, cidade, anos, categoria_slug, servicos in PERFIS:
            email = f"{nome.lower().replace('ã', 'a').replace('ç', 'c')}.{sobrenome.lower()}@{DOMINIO}"
            usuario, novo = Usuario.objects.get_or_create(
                email=email,
                defaults={
                    "username": email,
                    "first_name": nome,
                    "last_name": sobrenome,
                    "tipo_usuario": Usuario.TipoUsuario.PROFISSIONAL,
                    "profissao": f"{profissao} (demonstração)",
                    "endereco": cidade,
                    "anos_experiencia": anos,
                    "bio": "Perfil fictício criado para demonstração da plataforma ChamaServ.",
                },
            )
            if not novo:
                continue
            usuario.set_unusable_password()
            usuario.save()
            categoria = Categoria.objects.get(slug=categoria_slug)
            for titulo, preco in servicos:
                Servico.objects.create(
                    usuario=usuario,
                    titulo=titulo,
                    descricao=f"{titulo} em {cidade}. Serviço de demonstração.",
                    categoria=categoria,
                    preco=preco,
                    tipo_preco=Servico.TipoPreco.FIXO if preco else Servico.TipoPreco.A_COMBINAR,
                    localizacao=cidade,
                )
            criados += 1

        self.stdout.write(self.style.SUCCESS(f"{criados} perfis de demonstracao criados."))
