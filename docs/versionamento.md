# Versionamento e convenções

O projeto usa **Versionamento Semântico** e **Conventional Commits**. As duas convenções se encaixam: o tipo
do commit (ou do título do PR) diz qual número da versão sobe.

## Versão atual

**2.0.0**: primeira versão após a migração de Django para Java (Spring Boot). A versão fica em um único lugar,
o `pom.xml`; o Swagger a lê de lá.

## Versionamento semântico (SemVer): `MAJOR.MINOR.PATCH`

| Muda | Quando | Exemplo |
|---|---|---|
| **MAJOR** | mudança que quebra quem usa a API (rota removida, campo renomeado, regra incompatível) | 2.0.0 → 3.0.0 |
| **MINOR** | funcionalidade nova que não quebra nada | 2.0.0 → 2.1.0 |
| **PATCH** | correção de bug ou ajuste interno | 2.0.0 → 2.0.1 |

A 2.0.0 é MAJOR porque a plataforma trocou de tecnologia (o contrato da API foi mantido, mas é um marco
de ruptura interna). Pré-lançamentos usam sufixo: `2.1.0-rc.1`.

## Commits (Conventional Commits)

Formato: `tipo(escopo opcional): descrição curta no imperativo`

```
feat(servicos): adiciona filtro por faixa de preço
fix(contratacoes): impede avaliar pedido de outro cliente
refactor(usuarios): separa o cadastro em casos de uso
docs: atualiza o guia de deploy
feat(auth)!: renomeia o campo refresh para refresh_token
```

| Tipo | Para quê | Sobe a versão |
|---|---|---|
| `feat` | funcionalidade nova | MINOR |
| `fix` | correção de bug | PATCH |
| `perf` | melhora de desempenho | PATCH |
| `refactor` | muda o código sem mudar o comportamento | nenhuma |
| `docs` | só documentação | nenhuma |
| `test` | só testes | nenhuma |
| `build` | Maven, Dockerfile, dependências | nenhuma |
| `ci` | GitHub Actions | nenhuma |
| `chore` | tarefas gerais | nenhuma |
| `style` | formatação, sem mudar lógica | nenhuma |
| `revert` | desfaz um commit | conforme o revertido |

**Mudança que quebra compatibilidade**: acrescente `!` depois do tipo (`feat!:`) ou o rodapé
`BREAKING CHANGE: descrição`. Isso sobe o **MAJOR**.

Escopos sugeridos: `auth`, `usuarios`, `servicos`, `categorias`, `profissionais`, `contratacoes`, `core`, `deps`.

## Pull requests

- O **título do PR segue o mesmo padrão** (`feat(servicos): ...`). O CI valida isso e reprova o PR se o título
  estiver fora do padrão.
- Faça o merge com **Squash and merge**: o título do PR vira o commit na `main`, que então fica sempre no padrão
  e dá para calcular a próxima versão pelo histórico.
- Um PR, um assunto. Descreva o que muda, como foi validado e o que precisa ser feito antes de publicar.
- Branches: `tipo/descricao-curta` (ex.: `feat/filtro-de-preco`, `fix/avaliacao-duplicada`).

## Como lançar uma versão

1. Escolha o número pelo que entrou desde a última versão (maior impacto vence: um `feat!` já é MAJOR).
2. Em um PR `chore(release): 2.1.0`, atualize `<version>` no `pom.xml`, o selo no `README.md` e o `CHANGELOG.md`.
3. Depois do merge, crie a tag na `main` (com o `v` na frente) e a release no GitHub:

```bash
git checkout main && git pull
git tag -a v2.1.0 -m "v2.1.0"
git push origin v2.1.0
gh release create v2.1.0 --generate-notes
```

O Railway publica a `main` automaticamente; a tag apenas marca o ponto da versão.
