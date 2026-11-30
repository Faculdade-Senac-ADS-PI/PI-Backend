# Como publicar o ChamaServ

Guia passo a passo para colocar o sistema no ar usando planos gratuitos.

| Parte | Serviço | Endereço (exemplo) |
|---|---|---|
| Banco de dados e fotos | Supabase | gerenciado pelo Supabase |
| API (este repositório) | Render | `https://chamaserv-api.onrender.com` |
| Site (PI-Frontend) | Vercel | `https://chamaserv.vercel.app` |
| Documentação (PI-Docs) | GitHub Pages | já publicada |

```
Usuário → Vercel (site) → Render (API Django) → Supabase (PostgreSQL + fotos)
```

> Nenhuma senha ou chave vai para o código. Tudo é cadastrado no painel de cada
> serviço. Use contas ligadas ao GitHub da organização para todos terem acesso.

---

## 1. Supabase (banco e fotos)

1. Crie um projeto em <https://supabase.com>.
   - **Região: East US (North Virginia)**, a mesma do Render, para a API responder rápido.
   - Guarde a senha do banco em local seguro.
2. **String de conexão:** *Project Settings → Database → Connection string →
   Transaction pooler* (porta **6543**). Troque `[YOUR-PASSWORD]` pela senha.
   Esse valor é o `DATABASE_URL`.
3. **Fotos de perfil:** *Storage → New bucket* com o nome `fotos-perfil`,
   marcado como **Public bucket**.
4. **Chaves S3 das fotos:** *Storage → Settings → S3 Connection*:
   - copie o **Endpoint** (`STORAGE_ENDPOINT_URL`) e a **Region** (`STORAGE_REGION`);
   - em *S3 Access Keys → New access key*, copie o **Access key ID**
     (`STORAGE_ACCESS_KEY`) e o **Secret access key** (`STORAGE_SECRET_KEY`).
5. `STORAGE_PUBLIC_DOMAIN` = `SEU-PROJETO.supabase.co/storage/v1/object/public/fotos-perfil`

> O plano gratuito pausa o projeto depois de 7 dias sem acesso. Para reativar,
> é só abrir o painel do Supabase.

## 2. Render (API)

1. Em <https://render.com>: **New → Blueprint** e escolha o repositório
   `PI-Backend`. O Render lê o arquivo `render.yaml` e cria o serviço
   `chamaserv-api` (a `SECRET_KEY` é gerada sozinha).
2. Preencha as variáveis pedidas:

| Variável | Valor |
|---|---|
| `DATABASE_URL` | string do passo 1.2 |
| `CORS_ALLOWED_ORIGINS` | endereço da Vercel, ex.: `https://chamaserv.vercel.app` (preencha depois do passo 3) |
| `CSRF_TRUSTED_ORIGINS` | endereço da própria API, ex.: `https://chamaserv-api.onrender.com` |
| `ADMIN_URL` | caminho secreto do admin terminando em `/`, ex.: `painel-xyz123/` |
| `DJANGO_SUPERUSER_EMAIL` / `DJANGO_SUPERUSER_PASSWORD` | administrador criado no primeiro deploy |
| `STORAGE_*` | valores do passo 1 (fotos) |

3. Aguarde o build. Ele instala as dependências, roda as migrações (que já
   criam as 8 categorias) e cria o administrador.
4. Teste: `https://chamaserv-api.onrender.com/api/v1/health/` deve responder
   `{"status": "ok"}`.

> O plano gratuito "dorme" depois de 15 minutos sem uso. A primeira requisição
> depois disso leva cerca de 50 segundos. **Antes da apresentação, abra o site
> alguns minutos antes.**

## 3. Vercel (site)

1. Em <https://vercel.com>: **Add New → Project** e importe o repositório
   `PI-Frontend`. O `vercel.json` já configura o Vite e as rotas.
2. Em *Environment Variables*:
   - `VITE_API_URL` = `https://chamaserv-api.onrender.com/api/v1`
   - (opcional) `VITE_CONTATO_EMAIL` = e-mail de contato exibido na política de privacidade
3. Deploy. Copie o endereço gerado e coloque em `CORS_ALLOWED_ORIGINS` no
   Render (passo 2). O Render reinicia sozinho ao salvar.

## 4. Conferência final

- [ ] O site abre e a página inicial mostra os números da plataforma.
- [ ] Cadastro de profissional → publicar um serviço → ele aparece na busca.
- [ ] Cadastro de cliente → pedir o serviço → profissional aceita → telefone aparece.
- [ ] Profissional conclui → cliente avalia → a nota aparece no perfil.
- [ ] Foto de perfil enviada continua lá depois de um novo deploy (Supabase Storage).
- [ ] `https://chamaserv-api.onrender.com/api/docs/` responde 404 (Swagger fechado).
- [ ] O admin só abre no caminho definido em `ADMIN_URL`.

## Segurança já configurada

- Rate limit: login 5/min, cadastro 10/h, pedidos 30/h, geral 600/h por IP.
- CORS liberado só para o domínio do site; HTTPS obrigatório com HSTS.
- `SECRET_KEY` obrigatória e sem valor padrão em produção.
- Telefone e e-mail só aparecem para a outra parte depois do aceite (LGPD).
- Exclusão de conta pelo próprio usuário, com anonimização dos dados.

## Perfis de demonstração (opcional)

Para testar localmente ou na apresentação:

```bash
python manage.py popular_demo            # cria 6 profissionais fictícios de Fortaleza
python manage.py popular_demo --remover  # apaga todos eles
```

Os perfis aparecem como "(demonstração)" e não têm senha. Não use em produção
com o site aberto ao público.
