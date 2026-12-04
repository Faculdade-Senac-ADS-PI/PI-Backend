# Arquitetura

## Visão geral

```
Frontend (React)  ──HTTP/JSON──►  API Spring Boot  ──JDBC──►  PostgreSQL
                                        │
                                        └── fotos ──► disco (dev) | Supabase Storage via S3 (prod)
```

Um único serviço, organizado **por domínio** (um pacote por assunto), em camadas simples:

```
Controller  →  Service  →  Repository  →  Banco
(HTTP)         (regras)    (consultas)
```

## Pacotes (`br.com.chamaserv`)

| Pacote | O que tem |
|---|---|
| `core` | Erro padrão (`ErroApi`, `ErroHandler`), paginação, `SecurityConfig`, limite de requisições, armazenamento de fotos, Swagger |
| `usuarios` | `Usuario`, login/cadastro/tokens (`AuthService`, `JwtService`), perfil e exclusão LGPD |
| `servicos` | `Servico`, `Categoria`, catálogo de profissionais (consulta SQL) e estatísticas |
| `contratacoes` | `Contratacao`, `Avaliacao`, ações do pedido |
| `demo` | Gera perfis fictícios (`--popular-demo`) |

Dentro de cada pacote: `*Controller` (rotas), `*Service` (regras), `*Repository` (Spring Data), entidades JPA
e `dto/` com as respostas (Java `record`).

## Como uma requisição é tratada

1. **CORS e cabeçalhos de segurança** (Spring Security).
2. **Leitura do token** (`Authorization: Bearer ...`): o JWT é validado e vira o `Usuario` logado.
   Token inválido ou expirado responde **401** (o frontend só renova o token quando recebe 401).
3. **Limite de requisições** (`FiltroLimiteRequisicoes`): anônimo por IP, logado por usuário, mais limites de
   `login`, `registro`, `token` e criar contratação.
4. **Controller → Service**: as regras de negócio e as validações ficam nos services.
5. **Erros** viram sempre `{"erro": true, "status_code": N, "mensagem": "...", "detalhes": {...}}`.

## Segurança

- Senhas com **BCrypt**. Login por e-mail ou username, sem diferenciar maiúsculas; a mensagem de erro é a
  mesma exista ou não o e-mail (e o tempo de resposta também, para não revelar contas).
- **JWT**: access (60 min) e refresh (7 dias). O refresh gira a cada renovação e o antigo vai para a tabela
  `tokens_revogados`. O refresh não vale como access e vice-versa.
- Conta excluída/desativada perde o acesso na hora, mesmo com token válido.
- **Contato** (telefone/e-mail) só aparece depois que o profissional aceita o pedido.
- **Fotos**: o tipo vem dos bytes do arquivo (não do nome), a imagem é decodificada, o limite é 5 MB e o nome
  gravado é aleatório.
- Rotas públicas: login, cadastro, health e leitura de serviços, categorias, profissionais e estatísticas.

## Banco de dados

Esquema em `src/main/resources/db/migration` (Flyway). Tabelas: `usuarios`, `categorias`, `servicos`,
`contratacoes`, `avaliacoes`, `tokens_revogados`.

- Uma avaliação por contratação (chave única) e nota entre 1 e 5 (constraint).
- Serviço com contratações não é apagado, só desativado (`ativo = false`).
- Excluir a conta **anonimiza** o usuário em vez de apagar a linha, para não perder o histórico da outra parte.
- Mudou o esquema? Crie um arquivo novo `V3__descricao.sql`. **Nunca edite** um já aplicado.

## Fluxo de uma contratação

```
pendente ──(profissional aceita)──► aceita ──(profissional conclui)──► concluida ──(cliente avalia)
   │                                  │
   ├─(profissional recusa)► recusada  └─(cliente cancela)► cancelada
   └─(cliente cancela)────► cancelada
```

Cada ação confere, nesta ordem: o pedido existe e a pessoa participa (404), a pessoa tem o papel certo (403),
o status permite a ação (400). A linha do pedido é travada no banco durante a ação, para duas pessoas agindo ao
mesmo tempo passarem uma de cada vez.

## Decisões

| Decisão | Motivo |
|---|---|
| Rotas com `/` no fim (`/api/v1/servicos/`) | o frontend já chama assim |
| JSON em `snake_case` | compatibilidade com o frontend |
| Catálogo de profissionais em SQL | agrega notas, totais e preço mínimo e ordena por eles numa consulta só |
| Contadores do limite de requisições em memória | roda uma instância só |
| Sem painel de administração | o `/admin` era do Django; use a aba de dados do Postgres |

## Diferenças em relação à versão Django

A API foi comparada lado a lado com a versão Django (101 chamadas): 97 respostas idênticas. As diferenças são
intencionais:

- o cadastro sempre exige `email` (o Django aceitava sem e-mail se houvesse username, e dava erro 500 sem os dois);
- mensagens de mínimo/máximo com a grafia corrigida (o Django escrevia "Certifque-se");
- o nome do arquivo da foto é aleatório (o Django mantinha o original);
- PATCH parcial de serviço usa o preço já salvo (o Django exigia reenviar o preço).
