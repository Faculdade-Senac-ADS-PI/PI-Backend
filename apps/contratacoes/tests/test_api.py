"""
Testes do fluxo de contratacao e avaliacao.

Execute com: python manage.py test apps.contratacoes
"""
from django.contrib.auth import get_user_model
from django.core.cache import cache
from rest_framework import status
from rest_framework.test import APITestCase

from apps.contratacoes.models import Avaliacao, Contratacao
from apps.servicos.models import Categoria, Servico

Usuario = get_user_model()

URL = "/api/v1/contratacoes/"


def criar_usuario(nome, tipo="cliente", **extra):
    return Usuario.objects.create_user(
        username=nome,
        email=f"{nome}@email.com",
        password="Senha-Forte-2026",
        first_name=nome.capitalize(),
        tipo_usuario=tipo,
        **extra,
    )


class ContratacaoTests(APITestCase):
    def setUp(self):
        cache.clear()
        self.profissional = criar_usuario("carlos", "profissional", telefone="85999990000")
        self.cliente = criar_usuario("ana")
        self.intruso = criar_usuario("bruno")
        categoria = Categoria.objects.get(slug="eletrica")
        self.servico = Servico.objects.create(
            usuario=self.profissional,
            titulo="Instalacao de chuveiro",
            descricao="Troca e instalacao de chuveiro eletrico",
            categoria=categoria,
            preco=150,
            localizacao="Fortaleza, CE",
        )

    def _pedir(self, mensagem="Preciso trocar o chuveiro do banheiro."):
        self.client.force_authenticate(self.cliente)
        return self.client.post(
            URL, {"servico": str(self.servico.id), "mensagem": mensagem}, format="json"
        )

    def _acao(self, usuario, contratacao_id, acao, dados=None):
        self.client.force_authenticate(usuario)
        return self.client.post(f"{URL}{contratacao_id}/{acao}/", dados or {}, format="json")

    # --- criacao -----------------------------------------------------------

    def test_cliente_pede_servico(self):
        resp = self._pedir()
        self.assertEqual(resp.status_code, status.HTTP_201_CREATED)
        self.assertEqual(resp.data["status"], "pendente")
        self.assertEqual(resp.data["papel"], "cliente")
        self.assertEqual(resp.data["acoes"], ["cancelar"])
        # Contato do profissional so e liberado depois do aceite (LGPD)
        self.assertNotIn("telefone", resp.data["profissional"])

    def test_pedido_exige_login(self):
        resp = self.client.post(URL, {"servico": str(self.servico.id), "mensagem": "x" * 20})
        self.assertEqual(resp.status_code, status.HTTP_401_UNAUTHORIZED)

    def test_nao_pode_contratar_o_proprio_servico(self):
        self.client.force_authenticate(self.profissional)
        resp = self.client.post(
            URL, {"servico": str(self.servico.id), "mensagem": "Teste de pedido proprio"}
        )
        self.assertEqual(resp.status_code, status.HTTP_400_BAD_REQUEST)

    def test_mensagem_muito_curta(self):
        resp = self._pedir("oi")
        self.assertEqual(resp.status_code, status.HTTP_400_BAD_REQUEST)

    def test_nao_duplica_pedido_em_aberto(self):
        self._pedir()
        resp = self._pedir()
        self.assertEqual(resp.status_code, status.HTTP_400_BAD_REQUEST)

    def test_profissional_pausado_nao_recebe_pedidos(self):
        self.profissional.aceitando_pedidos = False
        self.profissional.save()
        resp = self._pedir()
        self.assertEqual(resp.status_code, status.HTTP_400_BAD_REQUEST)

    # --- fluxo de status ---------------------------------------------------

    def test_fluxo_completo_com_avaliacao(self):
        cid = self._pedir().data["id"]

        resp = self._acao(self.profissional, cid, "aceitar")
        self.assertEqual(resp.status_code, status.HTTP_200_OK)
        self.assertEqual(resp.data["status"], "aceita")
        # Depois do aceite, cliente ve o telefone do profissional
        self.client.force_authenticate(self.cliente)
        detalhe = self.client.get(f"{URL}{cid}/").data
        self.assertEqual(detalhe["profissional"]["telefone"], "85999990000")

        resp = self._acao(self.profissional, cid, "concluir")
        self.assertEqual(resp.data["status"], "concluida")
        self.assertIsNotNone(resp.data["concluida_em"])

        resp = self._acao(self.cliente, cid, "avaliar", {"nota": 5, "comentario": "Otimo"})
        self.assertEqual(resp.status_code, status.HTTP_201_CREATED)
        self.assertEqual(resp.data["avaliacao"]["nota"], 5)
        self.assertNotIn("avaliar", resp.data["acoes"])

    def test_so_avalia_depois_de_concluir(self):
        cid = self._pedir().data["id"]
        resp = self._acao(self.cliente, cid, "avaliar", {"nota": 5})
        self.assertEqual(resp.status_code, status.HTTP_400_BAD_REQUEST)
        self.assertFalse(Avaliacao.objects.exists())

    def test_avaliacao_unica(self):
        cid = self._pedir().data["id"]
        self._acao(self.profissional, cid, "aceitar")
        self._acao(self.profissional, cid, "concluir")
        self._acao(self.cliente, cid, "avaliar", {"nota": 4})
        resp = self._acao(self.cliente, cid, "avaliar", {"nota": 1})
        self.assertEqual(resp.status_code, status.HTTP_400_BAD_REQUEST)
        self.assertEqual(Avaliacao.objects.get().nota, 4)

    def test_nota_fora_do_intervalo(self):
        cid = self._pedir().data["id"]
        self._acao(self.profissional, cid, "aceitar")
        self._acao(self.profissional, cid, "concluir")
        resp = self._acao(self.cliente, cid, "avaliar", {"nota": 6})
        self.assertEqual(resp.status_code, status.HTTP_400_BAD_REQUEST)

    def test_cliente_nao_pode_aceitar(self):
        cid = self._pedir().data["id"]
        resp = self._acao(self.cliente, cid, "aceitar")
        self.assertEqual(resp.status_code, status.HTTP_403_FORBIDDEN)

    def test_profissional_nao_pode_avaliar(self):
        cid = self._pedir().data["id"]
        self._acao(self.profissional, cid, "aceitar")
        self._acao(self.profissional, cid, "concluir")
        resp = self._acao(self.profissional, cid, "avaliar", {"nota": 5})
        self.assertEqual(resp.status_code, status.HTTP_403_FORBIDDEN)

    def test_nao_conclui_pedido_pendente(self):
        cid = self._pedir().data["id"]
        resp = self._acao(self.profissional, cid, "concluir")
        self.assertEqual(resp.status_code, status.HTTP_400_BAD_REQUEST)

    def test_cliente_cancela_e_profissional_recusa(self):
        cid = self._pedir().data["id"]
        resp = self._acao(self.cliente, cid, "cancelar")
        self.assertEqual(resp.data["status"], "cancelada")

        outro = self._pedir().data["id"]
        resp = self._acao(self.profissional, outro, "recusar")
        self.assertEqual(resp.data["status"], "recusada")

    # --- privacidade -------------------------------------------------------

    def test_terceiro_nao_ve_contratacao(self):
        cid = self._pedir().data["id"]
        self.client.force_authenticate(self.intruso)
        self.assertEqual(self.client.get(f"{URL}{cid}/").status_code, status.HTTP_404_NOT_FOUND)
        self.assertEqual(self.client.get(URL).data["count"], 0)

    def test_filtro_por_papel(self):
        self._pedir()
        self.client.force_authenticate(self.profissional)
        self.assertEqual(self.client.get(URL, {"papel": "profissional"}).data["count"], 1)
        self.assertEqual(self.client.get(URL, {"papel": "cliente"}).data["count"], 0)

    def test_servico_com_historico_e_desativado_em_vez_de_apagado(self):
        self._pedir()
        self.client.force_authenticate(self.profissional)
        resp = self.client.delete(f"/api/v1/servicos/{self.servico.id}/")
        self.assertEqual(resp.status_code, status.HTTP_204_NO_CONTENT)
        self.servico.refresh_from_db()
        self.assertFalse(self.servico.ativo)
        self.assertEqual(Contratacao.objects.count(), 1)
