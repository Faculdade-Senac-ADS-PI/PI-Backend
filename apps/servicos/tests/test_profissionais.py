"""
Testes do catalogo publico de profissionais e das estatisticas.
"""
from django.contrib.auth import get_user_model
from django.core.cache import cache
from rest_framework import status
from rest_framework.test import APITestCase

from apps.contratacoes.models import Avaliacao, Contratacao
from apps.servicos.models import Categoria, Servico

Usuario = get_user_model()

URL = "/api/v1/profissionais/"


class ProfissionaisTests(APITestCase):
    def setUp(self):
        cache.clear()
        self.eletrica = Categoria.objects.get(slug="eletrica")
        self.pintura = Categoria.objects.get(slug="pintura")

        self.carlos = Usuario.objects.create_user(
            username="carlos", email="carlos@email.com", password="Senha-Forte-2026",
            first_name="Carlos", last_name="Lima", tipo_usuario="profissional",
            profissao="Eletricista", endereco="Fortaleza, CE", telefone="85999990000",
        )
        self.marta = Usuario.objects.create_user(
            username="marta", email="marta@email.com", password="Senha-Forte-2026",
            first_name="Marta", tipo_usuario="profissional", endereco="Caucaia, CE",
        )
        self.sem_servico = Usuario.objects.create_user(
            username="vazio", email="vazio@email.com", password="Senha-Forte-2026",
            tipo_usuario="profissional",
        )
        self.cliente = Usuario.objects.create_user(
            username="ana", email="ana@email.com", password="Senha-Forte-2026",
            first_name="Ana", tipo_usuario="cliente",
        )
        self.servico_carlos = Servico.objects.create(
            usuario=self.carlos, titulo="Instalacao eletrica", descricao="Tomadas e quadros",
            categoria=self.eletrica, preco=80, localizacao="Fortaleza, CE",
        )
        Servico.objects.create(
            usuario=self.carlos, titulo="Revisao de quadro", descricao="Quadro de energia",
            categoria=self.eletrica, preco=200,
        )
        Servico.objects.create(
            usuario=self.marta, titulo="Pintura de sala", descricao="Pintura interna",
            categoria=self.pintura, preco=500,
        )
        # Uma contratacao concluida e avaliada para o Carlos
        contratacao = Contratacao.objects.create(
            servico=self.servico_carlos, cliente=self.cliente, profissional=self.carlos,
            mensagem="Instalar tomadas", status=Contratacao.Status.CONCLUIDA,
        )
        Avaliacao.objects.create(contratacao=contratacao, nota=4, comentario="Muito bom")

    def _nomes(self, resp):
        return [item["nome"] for item in resp.data["results"]]

    def test_lista_publica_so_com_quem_tem_servico(self):
        resp = self.client.get(URL)
        self.assertEqual(resp.status_code, status.HTTP_200_OK)
        self.assertEqual(set(self._nomes(resp)), {"Carlos Lima", "Marta"})

    def test_dados_do_card(self):
        item = next(i for i in self.client.get(URL).data["results"] if i["nome"] == "Carlos Lima")
        self.assertEqual(item["profissao"], "Eletricista")
        self.assertEqual(item["cidade"], "Fortaleza, CE")
        self.assertEqual(str(item["preco_minimo"]), "80.00")
        self.assertEqual(item["nota_media"], 4.0)
        self.assertEqual(item["total_avaliacoes"], 1)
        self.assertEqual(item["total_concluidos"], 1)
        self.assertEqual(item["total_servicos"], 2)
        self.assertEqual([c["slug"] for c in item["categorias"]], ["eletrica"])
        # Dados de contato nao sao publicos
        self.assertNotIn("telefone", item)
        self.assertNotIn("email", item)

    def test_filtros(self):
        self.assertEqual(self._nomes(self.client.get(URL, {"categoria": "pintura"})), ["Marta"])
        self.assertEqual(self._nomes(self.client.get(URL, {"cidade": "caucaia"})), ["Marta"])
        self.assertEqual(self._nomes(self.client.get(URL, {"search": "quadro"})), ["Carlos Lima"])
        self.assertEqual(self._nomes(self.client.get(URL, {"nota_min": "4"})), ["Carlos Lima"])

    def test_ordenacao_por_preco(self):
        resp = self.client.get(URL, {"ordering": "preco"})
        self.assertEqual(self._nomes(resp), ["Carlos Lima", "Marta"])
        resp = self.client.get(URL, {"ordering": "-preco"})
        self.assertEqual(self._nomes(resp), ["Marta", "Carlos Lima"])

    def test_detalhe_com_servicos_e_avaliacoes(self):
        resp = self.client.get(f"{URL}{self.carlos.id}/")
        self.assertEqual(resp.status_code, status.HTTP_200_OK)
        self.assertEqual(len(resp.data["servicos"]), 2)
        self.assertEqual(resp.data["avaliacoes"][0]["nota"], 4)
        # Avaliacao publica mostra so o primeiro nome do cliente
        self.assertEqual(resp.data["avaliacoes"][0]["cliente"]["nome"], "Ana")
        self.assertEqual(resp.data["distribuicao_notas"]["4"], 1)

    def test_cliente_nao_aparece_no_catalogo(self):
        resp = self.client.get(f"{URL}{self.cliente.id}/")
        self.assertEqual(resp.status_code, status.HTTP_404_NOT_FOUND)

    def test_estatisticas_reais(self):
        resp = self.client.get("/api/v1/estatisticas/")
        self.assertEqual(resp.status_code, status.HTTP_200_OK)
        self.assertEqual(resp.data["profissionais"], 2)
        self.assertEqual(resp.data["servicos"], 3)
        self.assertEqual(resp.data["contratacoes_concluidas"], 1)
        self.assertEqual(resp.data["nota_media"], 4.0)

    def test_health(self):
        resp = self.client.get("/api/v1/health/")
        self.assertEqual(resp.status_code, status.HTTP_200_OK)
        self.assertEqual(resp.json(), {"status": "ok"})
