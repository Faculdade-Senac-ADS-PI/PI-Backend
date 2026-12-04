# Changelog

Todas as mudanças relevantes do projeto ficam aqui. O formato segue o
[Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/) e o projeto segue o
[Versionamento Semântico](https://semver.org/lang/pt-BR/) (veja [docs/versionamento.md](docs/versionamento.md)).

## [Não lançado]

## [2.0.0] - 2026-12-04

Migração do backend de Django para Java (Spring Boot). O contrato da API foi mantido: rotas, campos do JSON
e códigos de status são os mesmos.

### Adicionado
- Backend em Java 25 + Spring Boot 4.2, com PostgreSQL e Flyway.
- Módulo de contratações em Clean Architecture (domínio, aplicação, infraestrutura e web).
- Testes de arquitetura (ArchUnit) e testes de domínio em Java puro.
- Swagger em `/api/docs/` (fechado em produção).
- `Dockerfile` e `railway.json` para publicar no Railway.
- CI que valida testes, arquitetura e a subida da imagem Docker; Dependabot.
- Comando de demonstração (`--popular-demo` e `--remover-demo`).

### Alterado
- Hospedagem: de Render para Railway.
- Foto de perfil: o servidor decodifica a imagem (JPEG, PNG, GIF; WebP só pelo cabeçalho) e grava com nome aleatório.
- Cadastro: o campo `email` passa a ser sempre obrigatório.
- PATCH parcial de serviço usa o preço já salvo.
- Mensagens de validação de mínimo/máximo com a grafia corrigida.

### Removido
- Código Django, `requirements.txt` e o painel de administração (`/admin`).

[Não lançado]: https://github.com/Faculdade-Senac-ADS-PI/PI-Backend/compare/v2.0.0...HEAD
[2.0.0]: https://github.com/Faculdade-Senac-ADS-PI/PI-Backend/releases/tag/v2.0.0
