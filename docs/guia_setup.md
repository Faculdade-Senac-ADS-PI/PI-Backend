# Guia de Setup

Como montar o ambiente de desenvolvimento do backend (Java).

## 1. O que instalar

| Ferramenta | Versão | Para quê |
|---|---|---|
| **JDK** | 25 | compilar e rodar a API (ex.: Microsoft Build of OpenJDK ou Eclipse Temurin) |
| **Docker Desktop** | recente | Postgres local e testes (Testcontainers) |
| Git | qualquer | versionamento |

Não precisa instalar Maven: o projeto traz o **Maven Wrapper** (`mvnw`), que baixa a versão certa sozinho.

Confira:

```bash
java -version     # deve mostrar 25
docker --version
```

> No Windows, abra o **Docker Desktop** e espere ele ficar "Running" antes de continuar.

## 2. Subir o banco

Na pasta `backend`:

```bash
docker compose up -d
```

Isso cria um Postgres 16 em `localhost:5432` (banco, usuário e senha: `chamaserv`).
Para desligar: `docker compose down` (os dados ficam guardados) ou `docker compose down -v` (apaga tudo).

## 3. Rodar a API

```bash
./mvnw spring-boot:run          # Linux, Mac, Git Bash
.\mvnw spring-boot:run          # PowerShell
```

Na primeira vez o Maven baixa as dependências (alguns minutos). Quando aparecer
`Started ChamaservApiApplication`, a API está em <http://localhost:8000>.

O Flyway cria as tabelas e as 8 categorias sozinho na primeira execução.

- Swagger (testar os endpoints no navegador): <http://localhost:8000/api/docs/>
- Health check: <http://localhost:8000/api/v1/health/>

### Perfis de demonstração

Para a busca do site não ficar vazia:

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments=--popular-demo
```

Para apagar esses perfis depois: `--remover-demo`.

### Outra porta

```bash
PORT=8080 ./mvnw spring-boot:run            # Git Bash
$env:PORT=8080; .\mvnw spring-boot:run      # PowerShell
```

## 4. Ligar com o frontend

No repositório do frontend, o `.env` já aponta para `http://localhost:8000/api/v1`. Rode `pnpm dev`
e abra <http://localhost:5173>. A API aceita essa origem (CORS) por padrão.

## 5. Testes

```bash
./mvnw verify
```

Os testes sobem um Postgres próprio em Docker, então o Docker precisa estar ligado. Na primeira vez a imagem
`postgres:16` é baixada. Um relatório fica em `target/surefire-reports/`.

Rodar só uma classe: `./mvnw test -Dtest=ContratacaoTest`.

## 6. Configuração

As configurações ficam em `src/main/resources/application.yml` e podem ser trocadas por variáveis de ambiente
(lista completa no [.env.example](../.env.example)). Há três perfis:

| Perfil | Quando | Banco |
|---|---|---|
| `dev` | padrão, no seu PC | Postgres do `docker-compose.yml` |
| `test` | nos testes | Postgres do Testcontainers |
| `prod` | no servidor (o Dockerfile ativa) | `DATABASE_URL` |

## Problemas comuns

| Problema | Solução |
|---|---|
| `Connection refused` na porta 5432 | O Docker/Postgres não está ligado: `docker compose up -d` |
| Testes falham com erro do Docker | Abra o Docker Desktop e espere iniciar |
| `release version 25 not supported` | O JDK não é o 25: confira `java -version` e a variável `JAVA_HOME` |
| Porta 8000 ocupada | Use `PORT=8080` (veja acima) |
| `mvnw: Permission denied` (Linux/Mac) | `chmod +x mvnw` |
