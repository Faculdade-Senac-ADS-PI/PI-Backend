# ChamaServ — API REST

![versão](https://img.shields.io/badge/vers%C3%A3o-2.0.0-blue) ![versionamento](https://img.shields.io/badge/SemVer-2.0.0-informational) ![commits](https://img.shields.io/badge/commits-Conventional%20Commits-brightgreen)

Backend da plataforma de divulgação e contratação de serviços autônomos (no estilo GetNinjas e LinkedIn).
Profissionais e empresas publicam serviços; clientes buscam, pedem e avaliam.

> **Migrado de Django para Java.** A API é a mesma: rotas, campos do JSON e códigos de status não mudaram,
> então o frontend continua funcionando sem alteração. A versão em Django está no histórico do git
> (últimos commits antes da branch `migracao-java`).

## Funcionalidades

| Funcionalidade | Descrição |
|---|---|
| Cadastro e login | Cliente, profissional ou empresa; login por e-mail; tokens JWT (access 60 min, refresh 7 dias com rotação) |
| Perfil | Ver e editar dados, foto de perfil, trocar senha, excluir a conta (anonimização, LGPD) |
| Serviços | Publicar, editar, remover (desativa se já foi contratado), filtros, busca, ordenação |
| Catálogo | Profissionais com nota média, preço mínimo, avaliações e filtros; estatísticas da plataforma |
| Contratações | Pedido → aceitar/recusar → concluir (ou cancelar) → avaliação do cliente (1 a 5) |
| Segurança | Limite de requisições, CORS restrito, contato só liberado após o aceite |
| Documentação | Swagger em `/api/docs/` (fechado em produção) |

## Stack

| Componente | Tecnologia |
|---|---|
| Linguagem | Java 25 |
| Framework | Spring Boot 4.2 (Web MVC, Data JPA, Security, Validation) |
| Banco | PostgreSQL 16 + Flyway (migrações em `src/main/resources/db/migration`) |
| Autenticação | JWT (HS256) com Spring Security OAuth2 Resource Server |
| Documentação | springdoc-openapi (Swagger UI) |
| Fotos | Disco local (desenvolvimento) ou Supabase Storage via S3 (produção) |
| Testes | JUnit 5, MockMvc e Testcontainers (Postgres real em Docker) |
| Build | Maven (wrapper `mvnw`) e Docker |

## Estrutura

```
src/main/java/br/com/chamaserv/
├── core/          # erro padrão, paginação, segurança, rate limit, fotos, Swagger
├── usuarios/      # cadastro, login, tokens, perfil
├── servicos/      # serviços, categorias, catálogo de profissionais, estatísticas
├── contratacoes/  # pedidos e avaliações, em Clean Architecture (dominio, aplicacao, infraestrutura, web)
└── demo/          # perfis fictícios para demonstração
src/main/resources/
├── application.yml (+ -dev, -prod, -test)
└── db/migration/  # V1 esquema, V2 categorias padrão
src/test/java/     # testes de API (um Postgres de verdade sobe automaticamente)
```

## Rodar localmente

Precisa de **Java 25** e **Docker** (veja [docs/guia_setup.md](docs/guia_setup.md)).

```bash
docker compose up -d        # Postgres local
./mvnw spring-boot:run      # API em http://localhost:8000
```

Perfis fictícios para a busca não ficar vazia: `./mvnw spring-boot:run -Dspring-boot.run.arguments=--popular-demo`
(e `--remover-demo` para apagá-los).

- API: <http://localhost:8000/api/v1/>
- Swagger: <http://localhost:8000/api/docs/>
- Health check: <http://localhost:8000/api/v1/health/>

## Testes

```bash
./mvnw verify
```

Os testes usam um Postgres em Docker (Testcontainers), então o Docker precisa estar ligado.
Na primeira vez a imagem `postgres:16` é baixada.

## Endpoints

Todos sob `/api/v1/`. Exemplos com `curl` em [docs/exemplos_uso.md](docs/exemplos_uso.md).

| Grupo | Rotas |
|---|---|
| Autenticação | `POST auth/register/`, `auth/login/`, `auth/token/refresh/`, `auth/token/verify/` |
| Perfil | `GET/PATCH/DELETE auth/profile/`, `POST auth/change-password/` |
| Serviços | `GET/POST servicos/`, `GET/PATCH/PUT/DELETE servicos/{id}/` (`?meus=true`, filtros `categoria`, `preco_min`, `preco_max`, `localizacao`, `tipo_preco`, `autor`, `search`, `ordering`) |
| Categorias | `GET categorias/`, `GET categorias/{id}/` |
| Catálogo | `GET profissionais/` (`categoria`, `cidade`, `search`, `nota_min`, `ordering`), `GET profissionais/{id}/`, `GET estatisticas/` |
| Contratações | `GET/POST contratacoes/`, `GET contratacoes/{id}/`, `POST contratacoes/{id}/{aceitar,recusar,concluir,cancelar,avaliar}/` |
| Saúde | `GET health/` |

Erros seguem sempre o formato `{"erro": true, "status_code": 400, "mensagem": "...", "detalhes": {...}}`.
Listas vêm paginadas (`count`, `total_pages`, `current_page`, `next`, `previous`, `results`; `page` e `page_size`, máximo 100).

## Versionamento e convenções

A versão atual é **2.0.0**, a primeira após a migração para Java. O padrão daqui em diante:

- **Versões**: [Versionamento Semântico](https://semver.org/lang/pt-BR/) (`MAJOR.MINOR.PATCH`), com tags `vX.Y.Z`.
- **Commits e títulos de PR**: [Conventional Commits](https://www.conventionalcommits.org/pt-br/) (`feat(servicos): ...`,
  `fix(contratacoes): ...`, `docs: ...`). O CI reprova PR com título fora do padrão.
- **Merge**: *Squash and merge*, para a `main` ficar sempre no padrão.

Detalhes, tabela de tipos e como lançar uma versão em [docs/versionamento.md](docs/versionamento.md).
O histórico das versões está no [CHANGELOG.md](CHANGELOG.md).

## Publicação

Railway (Docker) + Postgres. Passo a passo em [DEPLOY.md](DEPLOY.md).

## Documentação

- [docs/guia_setup.md](docs/guia_setup.md): instalação e ambiente de desenvolvimento
- [docs/versionamento.md](docs/versionamento.md): versões, commits e PRs semânticos
- [docs/arquitetura.md](docs/arquitetura.md): como o código está organizado e por quê, a Clean Architecture de `contratacoes`, os testes de arquitetura e refatorações pendentes e sugestões de evolução (Hexagonal, Spring Modulith, CQRS)
- [docs/exemplos_uso.md](docs/exemplos_uso.md): chamadas de exemplo
- [FUTURAS_INCREMENTACOES.md](FUTURAS_INCREMENTACOES.md): roadmap

Projeto acadêmico para fins de aprendizado.
