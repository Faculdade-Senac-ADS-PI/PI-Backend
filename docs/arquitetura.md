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
| `contratacoes` | Pedidos e avaliações, em **Clean Architecture** (veja a seção abaixo) |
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

## Clean Architecture no módulo de contratações

O módulo `contratacoes` é o exemplo de Clean Architecture do projeto. Os outros (`usuarios`, `servicos`) seguem
o estilo mais simples em camadas (Controller → Service → Repository). Dá para comparar os dois e decidir
se vale migrar os demais.

```
contratacoes/
├── dominio/          # regras de negócio em Java puro (sem Spring, sem JPA)
├── aplicacao/        # casos de uso + portas (interfaces)
├── infraestrutura/   # adaptadores: JPA, leitura de outros módulos, transação
└── web/              # controller, mapeamento para o JSON
```

**A regra de dependência** (as setas apontam para quem é conhecido; nunca o contrário):

```
web ──────────────► aplicacao ──► dominio
infraestrutura ───► aplicacao ──► dominio
```

| Camada | O que tem | Quem ela conhece |
|---|---|---|
| `dominio` | `Contratacao` (aceitar, recusar, concluir, cancelar, avaliar), `Avaliacao`, `Acao`, `Papel`, `StatusContratacao`, `ContratacaoExcecao` | só Java |
| `aplicacao` | um caso de uso por classe (`CriarContratacao`, `ExecutarAcao`, `AvaliarContratacao`, `DetalharContratacao`, `ListarContratacoes`) e as **portas** (`ContratacaoRepositorio`, `AvaliacaoRepositorio`, `ServicoConsulta`, `PessoaConsulta`, `Transacao`) | só o domínio |
| `infraestrutura` | `ContratacaoEntity` (formato de gravação), repositórios JPA, `ServicoConsultaJpa`, `PessoaConsultaJpa`, `TransacaoSpring`, `ContratacoesConfig` | tudo (é a borda) |
| `web` | `ContratacaoController`, `ContratacaoMapeador`, `ContratacaoResponse` | aplicação e domínio |

Para quem vem de C#: `dominio` é o *Domain*, `aplicacao` é o *Application* (cada caso de uso faz o papel de um
*handler* do MediatR), `infraestrutura` é o *Infrastructure* e `web` é o *Presentation* (a Web API).

Como o domínio é Java puro, as regras são testadas em milissegundos, sem subir Spring nem banco
(`ContratacaoDominioTest`). Os testes de API (`ContratacaoTest`) continuam valendo como prova de que o
comportamento externo não mudou.

Detalhes de projeto:

- A camada de aplicação **não tem anotações do Spring**. Os casos de uso são ligados aos adaptadores em
  `ContratacoesConfig`, e a transação entra pela porta `Transacao`.
- O módulo conversa com `usuarios` e `servicos` só pelas portas `PessoaConsulta` e `ServicoConsulta`
  (a entidade JPA guarda ids simples, sem depender de classes de outros módulos).
- O domínio lança `ContratacaoExcecao` (sem noção de HTTP); o controller a traduz para 404, 403 ou 400.
- Custo: mais classes (por exemplo, o pedido existe como classe de domínio e como entidade JPA). Em troca,
  as regras ficam isoladas, testáveis e trocar de banco ou de framework mexe só na borda.

### Testes de arquitetura (ArchUnit)

`ArquiteturaTest` transforma a regra de dependência em testes. Se alguém importar uma classe do Spring no
domínio, ou fizer a camada web chamar a infraestrutura direto, **o build quebra**, mesmo com o código
compilando e os outros testes passando. Assim a arquitetura deixa de ser um desenho que se perde com o tempo
e vira uma regra que o próprio projeto cobra.

## Refatorações pendentes

Só `contratacoes` está em Clean Architecture. O restante segue o estilo em camadas (Controller → Service →
Repository) e tem pontos que valem refatoração. Em ordem de valor:

| # | Pendência | Por quê | Sugestão |
|---|---|---|---|
| 1 | **`UsuarioService` faz coisa demais** | concentra cadastro, perfil, foto, troca de senha e exclusão LGPD numa classe só | casos de uso (`RegistrarUsuario`, `AtualizarPerfil`, `AnonimizarConta`...); regra de senha e validação de imagem no domínio |
| 2 | **`ServicoService` mistura filtros, validação e regra** | "preço fixo exige preço" e a visibilidade de serviço inativo estão no meio do código de consulta | separar domínio (`Servico`) de consulta (filtros e listagem) |
| 3 | **Acoplamento entre módulos por SQL** | consultas nativas olham tabelas de outro módulo: `ServicoRepository.temContratacoes` lê `contratacoes`; `UsuarioRepository` lê e altera `servicos`; `ConsultaProfissionais` junta `contratacoes` e `avaliacoes` | portas (como `ServicoConsulta`) ou eventos de domínio |
| 4 | **Entidades anêmicas** | `Usuario` e `Servico` são só getters e setters; as regras vivem nos services | mover comportamento para o domínio |
| 5 | **Validação manual e corpos como `Map`** | `Campos`/`Validador` repetem as mensagens do DRF campo a campo, e o Swagger fica sem os campos das requisições | records tipados de entrada, mantendo mensagens e a ordem das checagens |
| 6 | **ArchUnit cobre só `contratacoes`** | as regras de dependência não valem para os outros módulos | estender as regras conforme cada módulo migrar; uma regra "um módulo não importa o interior de outro" já pode valer para todos |

Pequenos (não são de arquitetura):

- a limpeza de `tokens_revogados` só acontece a cada renovação de token;
- o limitador de requisições é em memória, então só serve para uma instância.

**Ordem sugerida** (um PR pequeno por módulo): `usuarios` (1), depois `servicos` (2 e 3) e, por fim, os tipos de
entrada (5). Cada passo deve manter os testes de API passando sem alteração, como foi feito em `contratacoes`.

## Sugestões de evolução da arquitetura

Ideias para estudar e aplicar quando o projeto crescer. Nenhuma é obrigatória.

| Alternativa | O que é | Quando vale a pena |
|---|---|---|
| **Estender a Clean Architecture** aos outros módulos | Repetir o padrão de `contratacoes` em `servicos` e `usuarios` | Quando as regras de negócio desses módulos ficarem mais ricas (hoje são, em grande parte, cadastros) |
| **Arquitetura Hexagonal** (portas e adaptadores) | A mesma ideia de fundo da Clean Architecture, com outro vocabulário: o núcleo expõe *portas* e o mundo externo se liga por *adaptadores*. O módulo de contratações já usa portas e adaptadores, então já está bem perto | Quando o foco for trocar facilmente as integrações (banco, armazenamento de fotos, e-mail, pagamento) |
| **Modular Monolith com Spring Modulith** | Cada pacote vira um módulo com fronteira verificada: só a API pública de um módulo pode ser usada pelos outros, a comunicação pode ser por eventos (`ContratacaoConcluida`) e há documentação gerada dos módulos | Para manter um único deploy, mas com módulos bem separados (e, no futuro, poder extraí-los em serviços) |
| **CQRS** (separar leitura e escrita) | Escritas passam pelas regras do domínio; leituras usam consultas direto no banco, sem montar objetos de domínio | Quando as telas de listagem forem pesadas. O projeto já faz algo parecido: o catálogo de profissionais lê por SQL com agregações, e as escritas passam pelas entidades |
| **Eventos de domínio** | Em vez de um módulo chamar o outro, ele publica um fato ("pedido concluído") e quem se interessa reage (notificar por e-mail, recalcular nota) | Ao criar notificações, chat ou pagamentos, para não acoplar os módulos |

Uma sequência sensata de aprendizado: (1) completar a Clean Architecture nos módulos que tiverem regras mais
ricas, (2) adicionar o Spring Modulith para verificar as fronteiras entre módulos, (3) usar eventos de domínio
quando surgirem as notificações.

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
