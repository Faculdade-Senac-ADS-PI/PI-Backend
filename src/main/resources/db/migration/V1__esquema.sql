-- Esquema inicial do ChamaServ (porta fiel dos modelos do Django).

CREATE TABLE usuarios (
    id                uuid          PRIMARY KEY,
    username          varchar(150)  NOT NULL UNIQUE,
    password          varchar(255)  NOT NULL,
    first_name        varchar(150)  NOT NULL DEFAULT '',
    last_name         varchar(150)  NOT NULL DEFAULT '',
    email             varchar(254)  NOT NULL DEFAULT '',
    is_active         boolean       NOT NULL DEFAULT true,
    is_staff          boolean       NOT NULL DEFAULT false,
    is_superuser      boolean       NOT NULL DEFAULT false,
    last_login        timestamptz,
    date_joined       timestamptz   NOT NULL DEFAULT now(),
    tipo_usuario      varchar(20)   NOT NULL DEFAULT 'profissional'
                      CHECK (tipo_usuario IN ('cliente', 'profissional', 'empresa')),
    telefone          varchar(20)   NOT NULL DEFAULT '',
    bio               text          NOT NULL DEFAULT '',
    endereco          varchar(200)  NOT NULL DEFAULT '',
    foto_perfil       varchar(255),
    profissao         varchar(100)  NOT NULL DEFAULT '',
    anos_experiencia  smallint      CHECK (anos_experiencia >= 0),
    aceitando_pedidos boolean       NOT NULL DEFAULT true,
    data_nascimento   date
);
-- O login e a checagem de duplicidade ignoram maiúsculas/minúsculas.
CREATE INDEX idx_usuarios_email_lower ON usuarios (lower(email));
CREATE INDEX idx_usuarios_username_lower ON usuarios (lower(username));

CREATE TABLE categorias (
    id        bigserial     PRIMARY KEY,
    nome      varchar(100)  NOT NULL UNIQUE,
    descricao text          NOT NULL DEFAULT '',
    slug      varchar(60)   UNIQUE,
    icone     varchar(30)   NOT NULL DEFAULT ''
);

CREATE TABLE servicos (
    id            uuid          PRIMARY KEY,
    usuario_id    uuid          NOT NULL REFERENCES usuarios (id) ON DELETE CASCADE,
    titulo        varchar(200)  NOT NULL,
    descricao     text          NOT NULL,
    categoria_id  bigint        NOT NULL REFERENCES categorias (id) ON DELETE RESTRICT,
    preco         numeric(10,2) CHECK (preco >= 0),
    tipo_preco    varchar(20)   NOT NULL DEFAULT 'fixo' CHECK (tipo_preco IN ('fixo', 'a_combinar')),
    localizacao   varchar(200)  NOT NULL DEFAULT '',
    ativo         boolean       NOT NULL DEFAULT true,
    criado_em     timestamptz   NOT NULL DEFAULT now(),
    atualizado_em timestamptz   NOT NULL DEFAULT now()
);
CREATE INDEX idx_servicos_usuario ON servicos (usuario_id);
CREATE INDEX idx_servicos_categoria ON servicos (categoria_id);
CREATE INDEX idx_servicos_ativo_criado ON servicos (ativo, criado_em DESC);

CREATE TABLE contratacoes (
    id              uuid         PRIMARY KEY,
    servico_id      uuid         NOT NULL REFERENCES servicos (id) ON DELETE RESTRICT,
    cliente_id      uuid         NOT NULL REFERENCES usuarios (id) ON DELETE CASCADE,
    profissional_id uuid         NOT NULL REFERENCES usuarios (id) ON DELETE CASCADE,
    mensagem        text         NOT NULL,
    status          varchar(20)  NOT NULL DEFAULT 'pendente'
                    CHECK (status IN ('pendente', 'aceita', 'recusada', 'cancelada', 'concluida')),
    criado_em       timestamptz  NOT NULL DEFAULT now(),
    atualizado_em   timestamptz  NOT NULL DEFAULT now(),
    concluida_em    timestamptz
);
CREATE INDEX idx_contratacoes_cliente_status ON contratacoes (cliente_id, status);
CREATE INDEX idx_contratacoes_profissional_status ON contratacoes (profissional_id, status);
CREATE INDEX idx_contratacoes_servico ON contratacoes (servico_id);

CREATE TABLE avaliacoes (
    id            bigserial    PRIMARY KEY,
    contratacao_id uuid        NOT NULL UNIQUE REFERENCES contratacoes (id) ON DELETE CASCADE,
    nota          smallint     NOT NULL,
    comentario    text         NOT NULL DEFAULT '',
    criado_em     timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT avaliacao_nota_entre_1_e_5 CHECK (nota >= 1 AND nota <= 5)
);

-- Refresh tokens já usados (rotação): o mesmo token não pode ser usado duas vezes.
CREATE TABLE tokens_revogados (
    jti         varchar(64)  PRIMARY KEY,
    expira_em   timestamptz  NOT NULL,
    revogado_em timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX idx_tokens_revogados_expira ON tokens_revogados (expira_em);
