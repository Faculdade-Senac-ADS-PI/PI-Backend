"""
Cria as categorias padrao exibidas no site e preenche o slug das existentes.

Assim um banco novo (ex.: Supabase) ja sobe com as categorias, sem
precisar cadastrar nada pelo admin.
"""
from django.db import migrations
from django.utils.text import slugify

CATEGORIAS = [
    ("eletrica", "Elétrica", "zap", "Instalações e reparos elétricos"),
    ("hidraulica", "Hidráulica", "droplets", "Encanamento e vazamentos"),
    ("pintura", "Pintura", "paintbrush", "Pintura residencial e comercial"),
    ("marcenaria", "Marcenaria", "hammer", "Móveis e estruturas de madeira"),
    ("reformas", "Reformas", "hard-hat", "Obras e acabamentos"),
    ("eletronicos", "Eletrônicos", "cpu", "Reparo de aparelhos eletrônicos"),
    ("limpeza", "Limpeza", "sparkles", "Limpeza residencial e comercial"),
    ("informatica", "Informática", "laptop", "Suporte e montagem de computadores"),
]


def criar_categorias(apps, schema_editor):
    Categoria = apps.get_model("servicos", "Categoria")

    for slug, nome, icone, descricao in CATEGORIAS:
        categoria = Categoria.objects.filter(nome__iexact=nome).first()
        if categoria is None:
            categoria = Categoria.objects.filter(slug=slug).first()
        if categoria is None:
            Categoria.objects.create(slug=slug, nome=nome, icone=icone, descricao=descricao)
        else:
            categoria.slug = categoria.slug or slug
            categoria.icone = icone
            categoria.descricao = categoria.descricao or descricao
            categoria.save()

    # Categorias antigas sem slug recebem um gerado a partir do nome
    usados = set(Categoria.objects.exclude(slug=None).values_list("slug", flat=True))
    for categoria in Categoria.objects.filter(slug=None):
        base = slugify(categoria.nome)[:55] or "categoria"
        slug, n = base, 2
        while slug in usados:
            slug, n = f"{base}-{n}", n + 1
        usados.add(slug)
        categoria.slug = slug
        categoria.save(update_fields=["slug"])


class Migration(migrations.Migration):
    dependencies = [
        ("servicos", "0003_categoria_slug_alter_categoria_icone"),
    ]

    operations = [
        migrations.RunPython(criar_categorias, migrations.RunPython.noop),
    ]
