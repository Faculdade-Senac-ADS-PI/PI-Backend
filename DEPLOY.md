# Publicação (Railway)

```
Navegador ──► Frontend (Vercel) ──► API Java (Railway) ──► Postgres (Railway)
                                          └──► Fotos: Supabase Storage (S3)  [opcional]
```

A API é construída pelo `Dockerfile` e o Railway lê o `railway.json` (health check em `/api/v1/health/`).

## 1. Criar o projeto

1. No [Railway](https://railway.com): **New Project → Deploy from GitHub repo** e escolha o `PI-Backend`.
2. No mesmo projeto: **+ New → Database → PostgreSQL**.

## 2. Variáveis de ambiente (serviço da API)

| Variável | Valor | Obrigatória |
|---|---|---|
| `DATABASE_URL` | `${{Postgres.DATABASE_URL}}` (referência ao banco do projeto) | sim |
| `DB_SSLMODE` | `disable` na rede interna do Railway (`*.railway.internal`); `require` se usar a URL pública ou o Supabase | sim (veja nota) |
| `SECRET_KEY` | chave longa e aleatória: `openssl rand -hex 32` | sim |
| `CORS_ALLOWED_ORIGINS` | endereço do frontend, ex.: `https://chamaserv.vercel.app` | sim |
| `STORAGE_BUCKET`, `STORAGE_ENDPOINT_URL`, `STORAGE_REGION`, `STORAGE_ACCESS_KEY`, `STORAGE_SECRET_KEY`, `STORAGE_PUBLIC_DOMAIN` | Supabase Storage (S3) | recomendadas |
| `API_DOCS_PUBLICAS` | `true` para abrir o Swagger em produção (padrão: fechado) | não |
| `THROTTLE_LOGIN`, `THROTTLE_REGISTRO`... | limites de requisição (padrões em `application.yml`) | não |

> **`SECRET_KEY`** assina os tokens de login. Sem ela (ou com menos de 32 caracteres) a aplicação **não sobe**, de propósito.
>
> **`DB_SSLMODE`**: o padrão é `require`, que o Supabase exige. O Postgres do Railway acessado pela rede interna não usa SSL, então coloque `disable`.

## 3. Banco de dados

O Flyway cria todas as tabelas e as 8 categorias padrão **no primeiro start**, mas só em um banco **vazio**.
Se for reaproveitar um banco que já teve a versão em Django (ex.: o Supabase), limpe antes:

```sql
drop schema public cascade;
create schema public;
```

## 4. Endereço público e frontend

1. No serviço da API: **Settings → Networking → Generate Domain**.
2. Na Vercel, defina `VITE_API_URL=https://SEU-DOMINIO.up.railway.app/api/v1` e faça um novo deploy do frontend.
3. Confira: `https://SEU-DOMINIO.up.railway.app/api/v1/health/` deve responder `{"status":"ok"}`.

## 5. Fotos de perfil

O disco do container é apagado a cada deploy. Configure o Supabase Storage (S3):

1. Crie um bucket **público** (ex.: `fotos-perfil`).
2. Em *Storage → S3 Connection*, gere as chaves e preencha as variáveis `STORAGE_*`
   (`STORAGE_ENDPOINT_URL=https://SEU-PROJETO.supabase.co/storage/v1/s3`,
   `STORAGE_PUBLIC_DOMAIN=SEU-PROJETO.supabase.co/storage/v1/object/public/fotos-perfil`).

Sem essas variáveis a API ainda funciona, mas as fotos enviadas somem a cada novo deploy.

## 6. Moderação

Não há mais painel de administração (o `/admin` era do Django). Para ver ou ajustar dados use a aba **Data**
do Postgres no Railway (ou o editor de tabelas do Supabase).

## CI/CD

**CI** (`.github/workflows/ci.yml`): roda em todo PR para a `main` e em todo push na `main`.

| Job | O que valida |
|---|---|
| Testes e arquitetura | `./mvnw verify`: testes de API, de domínio e de arquitetura (ArchUnit) |
| Imagem Docker sobe | constrói o `Dockerfile`, sobe a API em modo produção com um Postgres, espera o health check, confere as 8 categorias, o Swagger fechado e o 401 em rota protegida |
| CI OK | resume os dois acima: é o único check a exigir |

O workflow `pr-titulo.yml` valida o título do PR (padrão semântico, veja [docs/versionamento.md](docs/versionamento.md)); exija também o check **Título semântico**.

**CD**: o deploy é feito pelo próprio Railway a cada push na `main`. Para ele só publicar código que passou no CI:

1. **GitHub → Settings → Branches → Add rule** para `main`: marque *Require a pull request before merging* e *Require status checks to pass*, e escolha o check **CI OK**.
2. **Railway → serviço da API → Settings → Deploy**: ative **Wait for CI**.

Assim o fluxo fica: PR → CI verde → merge na `main` → deploy automático.

O **Dependabot** (`.github/dependabot.yml`) abre PRs semanais de atualização (Maven, GitHub Actions e imagem Docker), que passam pelo mesmo CI.

## Dicas

- **Primeira resposta lenta**: a JVM leva alguns segundos para iniciar (~15 s). O health check espera até 120 s.
- **Memória**: o `Dockerfile` limita o heap (`-XX:MaxRAMPercentage=70`) para caber em planos pequenos.
- **Rodar a imagem localmente**: `docker build -t chamaserv-api .` e
  `docker run -p 8000:8000 -e DATABASE_URL=... -e DB_SSLMODE=disable -e SECRET_KEY=... -e CORS_ALLOWED_ORIGINS=http://localhost:5173 chamaserv-api`.
- Para criar perfis de demonstração em um ambiente de teste, adicione `--popular-demo` aos argumentos do `java -jar`.
