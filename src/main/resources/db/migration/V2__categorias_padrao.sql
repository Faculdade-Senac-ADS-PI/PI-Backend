-- As 8 categorias padrão do site (mesmas da migração 0004 do Django).
INSERT INTO categorias (slug, nome, icone, descricao) VALUES
    ('eletrica',    'Elétrica',    'zap',        'Instalações e reparos elétricos'),
    ('hidraulica',  'Hidráulica',  'droplets',   'Encanamento e vazamentos'),
    ('pintura',     'Pintura',     'paintbrush', 'Pintura residencial e comercial'),
    ('marcenaria',  'Marcenaria',  'hammer',     'Móveis e estruturas de madeira'),
    ('reformas',    'Reformas',    'hard-hat',   'Obras e acabamentos'),
    ('eletronicos', 'Eletrônicos', 'cpu',        'Reparo de aparelhos eletrônicos'),
    ('limpeza',     'Limpeza',     'sparkles',   'Limpeza residencial e comercial'),
    ('informatica', 'Informática', 'laptop',     'Suporte e montagem de computadores');
