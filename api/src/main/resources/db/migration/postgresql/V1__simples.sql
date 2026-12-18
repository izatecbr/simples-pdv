-- Simples PDV: tudo no schema "simples" (o Flyway cria o schema). Os nomes de tabelas e colunas são os mesmos da API
-- do IzaPay, só com menos coisa. A coluna "fiscal" (jsonb) de tab_empresa, tab_produto e
-- tab_operacao_item não é usada nesta versão: fica no banco para quem contratar a emissão da NFC-e.

-- ─── acesso ───────────────────────────────────────────────────────────────────────────────────────────────────────

-- a loja (uma por instalação)
CREATE TABLE simples.tab_empresa (
    id                                      serial4                     NOT NULL,
    nome                                    varchar(80)                 NOT NULL,
    fantasia                                varchar(80)                 NOT NULL,
    cpf_cnpj                                varchar(20)                     NULL,
    telefone                                varchar(20)                     NULL,
    email                                   varchar(80)                     NULL,
    end_cep                                 varchar(10)                     NULL,
    end_logradouro                          varchar(80)                     NULL,
    end_numero                              varchar(10)                     NULL,
    end_complemento                         varchar(40)                     NULL,
    end_bairro                              varchar(40)                     NULL,
    end_cidade                              varchar(80)                     NULL,
    end_uf                                  char(2)                         NULL,
    end_ibge                                int4                            NULL,
    fiscal                                  jsonb                           NULL,
    CONSTRAINT pk_empresa                   PRIMARY KEY (id)
);

CREATE TABLE simples.tab_usuario (
    id                                      serial4                     NOT NULL,
    login                                   varchar(70)                 NOT NULL,
    nome                                    varchar(70)                 NOT NULL,
    senha                                   varchar(100)                NOT NULL,
    admin                                   bool                        NOT NULL,
    inativo                                 bool                        NOT NULL,
    -- meta de vendas do mês (R$) como atendente; 0 = sem meta
    meta                                    numeric(10,2)               NOT NULL DEFAULT 0,
    empresa_id                              int4                        NOT NULL,
    CONSTRAINT pk_usuario                   PRIMARY KEY (id),
    CONSTRAINT uk_usuario_login             UNIQUE (login),
    CONSTRAINT fk_usuario_empresa           FOREIGN KEY (empresa_id)        REFERENCES simples.tab_empresa(id)
);

-- ─── cadastros ────────────────────────────────────────────────────────────────────────────────────────────────────

CREATE TABLE simples.tab_cliente (
    id                                      serial4                     NOT NULL,
    nome                                    varchar(80)                 NOT NULL,
    cpf_cnpj                                varchar(20)                     NULL,
    email                                   varchar(80)                     NULL,
    aniversario                             date                            NULL,
    cel_numero                              varchar(20)                     NULL,
    cel_whatsapp                            bool                            NULL,
    localiza                                varchar(150)                NOT NULL,
    dm_cep                                  varchar(10)                     NULL,
    dm_endereco                             varchar(160)                    NULL,
    dm_numero                               varchar(10)                     NULL,
    dm_referencia                           varchar(100)                    NULL,
    dm_regiao                               varchar(40)                     NULL,
    dm_ibge                                 int4                            NULL,
    adicionais                              varchar(80)                     NULL,
    empresa_id                              int4                        NOT NULL,
    CONSTRAINT pk_cliente                   PRIMARY KEY (id),
    CONSTRAINT uk_cliente_celular           UNIQUE (empresa_id, cel_numero),
    CONSTRAINT fk_cliente_empresa           FOREIGN KEY (empresa_id)        REFERENCES simples.tab_empresa(id)
);

CREATE TABLE simples.tab_fornecedor (
    id                                      serial4                     NOT NULL,
    nome                                    varchar(100)                NOT NULL,
    cpf_cnpj                                varchar(20)                     NULL,
    email                                   varchar(80)                     NULL,
    cel_numero                              varchar(20)                     NULL,
    cel_whatsapp                            bool                        NOT NULL,
    dm_cep                                  varchar(10)                     NULL,
    dm_endereco                             varchar(160)                    NULL,
    dm_numero                               varchar(10)                     NULL,
    dm_referencia                           varchar(100)                    NULL,
    dm_regiao                               varchar(40)                     NULL,
    dm_ibge                                 int4                            NULL,
    localiza                                varchar(150)                NOT NULL,
    empresa_id                              int4                        NOT NULL,
    CONSTRAINT pk_fornecedor                PRIMARY KEY (id),
    CONSTRAINT fk_fornecedor_empresa        FOREIGN KEY (empresa_id)        REFERENCES simples.tab_empresa(id)
);
-- CPF/CNPJ opcional: único na loja só quando informado
CREATE UNIQUE INDEX uk_fornecedor_cpf_cnpj ON simples.tab_fornecedor (empresa_id, cpf_cnpj) WHERE cpf_cnpj IS NOT NULL;

CREATE TABLE simples.tab_grupo (
    id                                      serial4                     NOT NULL,
    nome                                    varchar(50)                 NOT NULL,
    inativo                                 bool                        NOT NULL,
    subgrupo                                bool                        NOT NULL,
    pai_id                                  int4                            NULL,
    localiza                                varchar(50)                 NOT NULL,
    empresa_id                              int4                        NOT NULL,
    CONSTRAINT pk_grupo                     PRIMARY KEY (id),
    CONSTRAINT fk_grupo_empresa             FOREIGN KEY (empresa_id)        REFERENCES simples.tab_empresa(id),
    CONSTRAINT fk_grupo_pai                 FOREIGN KEY (pai_id)            REFERENCES simples.tab_grupo(id)
);

CREATE TABLE simples.tab_produto (
    id                                      serial4                     NOT NULL,
    tipo                                    char(1)                     NOT NULL,
    nome                                    varchar(120)                NOT NULL,
    unidade                                 varchar(8)                  NOT NULL,
    venda                                   bool                        NOT NULL,
    inativo                                 bool                        NOT NULL,
    preco                                   numeric(10,2)               NOT NULL,
    -- desconto da promoção (%), 0 = sem: o preço final (preco - preco x desconto / 100) sai no PDV e na venda
    desconto                                numeric(5,2)                NOT NULL DEFAULT 0,
    localiza                                varchar(150)                NOT NULL,
    est_atual                               numeric(10,3)               NOT NULL DEFAULT 0,
    est_minimo                              numeric(10,3)               NOT NULL,
    est_maximo                              numeric(10,3)               NOT NULL,
    -- mínimo: para não faltar | máximo: para não estragar | meta: quanto se quer vender (de venda por dia; só de compra no mês)
    est_meta                                numeric(10,3)               NOT NULL DEFAULT 0,
    est_ativo                               bool                        NOT NULL,
    sku                                     varchar(60)                     NULL,
    grupo_id                                int4                            NULL,
    subgrupo_id                             int4                            NULL,
    fiscal                                  jsonb                           NULL,
    empresa_id                              int4                        NOT NULL,
    CONSTRAINT pk_produto                   PRIMARY KEY (id),
    CONSTRAINT fk_produto_grupo             FOREIGN KEY (grupo_id)          REFERENCES simples.tab_grupo(id),
    CONSTRAINT fk_produto_subgrupo          FOREIGN KEY (subgrupo_id)       REFERENCES simples.tab_grupo(id),
    CONSTRAINT fk_produto_empresa           FOREIGN KEY (empresa_id)        REFERENCES simples.tab_empresa(id)
);
CREATE UNIQUE INDEX uk_produto_sku ON simples.tab_produto (empresa_id, upper(sku)) WHERE sku IS NOT NULL;

-- compra -> venda: 1 unidade da origem (ex.: CX) vira "fator" unidades do destino (ex.: 12 UN)
CREATE TABLE simples.tab_produto_conversao (
    id                                      serial4                     NOT NULL,
    prod_orig_id                            int4                        NOT NULL,
    prod_orig_nome                          varchar(120)                NOT NULL,
    prod_orig_und                           varchar(8)                      NULL,
    prod_dest_id                            int4                        NOT NULL,
    prod_dest_nome                          varchar(120)                NOT NULL,
    prod_dest_und                           varchar(8)                      NULL,
    fator                                   numeric(10,3)               NOT NULL,
    inativo                                 bool                        NOT NULL DEFAULT false,
    empresa_id                              int4                        NOT NULL,
    CONSTRAINT pk_produto_conversao         PRIMARY KEY (id),
    CONSTRAINT uk_produto_conversao         UNIQUE (prod_orig_id, prod_dest_id),
    CONSTRAINT ck_produto_conversao_fator   CHECK (fator > 0),
    CONSTRAINT ck_produto_conversao_par     CHECK (prod_orig_id <> prod_dest_id),
    CONSTRAINT fk_conversao_origem          FOREIGN KEY (prod_orig_id)      REFERENCES simples.tab_produto(id),
    CONSTRAINT fk_conversao_destino         FOREIGN KEY (prod_dest_id)      REFERENCES simples.tab_produto(id),
    CONSTRAINT fk_conversao_empresa         FOREIGN KEY (empresa_id)        REFERENCES simples.tab_empresa(id)
);

-- o código do produto em cada fornecedor (reconhece o item na próxima nota de compra)
CREATE TABLE simples.tab_produto_fornecedor (
    id                                      serial4                     NOT NULL,
    fornecedor_id                           int4                        NOT NULL,
    produto_id                              int4                        NOT NULL,
    codigo                                  varchar(60)                 NOT NULL,
    unidade                                 varchar(10)                     NULL,
    empresa_id                              int4                        NOT NULL,
    CONSTRAINT pk_produto_fornecedor        PRIMARY KEY (id),
    CONSTRAINT uk_produto_fornecedor        UNIQUE (fornecedor_id, codigo),
    CONSTRAINT fk_prod_forn_fornecedor      FOREIGN KEY (fornecedor_id)     REFERENCES simples.tab_fornecedor(id),
    CONSTRAINT fk_prod_forn_produto         FOREIGN KEY (produto_id)        REFERENCES simples.tab_produto(id),
    CONSTRAINT fk_prod_forn_empresa         FOREIGN KEY (empresa_id)        REFERENCES simples.tab_empresa(id)
);

-- ─── operações ────────────────────────────────────────────────────────────────────────────────────────────────────

-- tipo: V venda | A aquisição (compra, gera o a pagar) | E entrada no estoque sem financeiro
-- status: C concluída | L cancelada
CREATE TABLE simples.tab_operacao (
    id                                      serial4                     NOT NULL,
    tipo                                    char(1)                     NOT NULL,
    status                                  char(1)                     NOT NULL,
    dt_dia                                  date                        NOT NULL,
    dt_hora                                 time(6)                     NOT NULL,
    localizador                             varchar(12)                 NOT NULL,
    titulo                                  varchar(80)                 NOT NULL,
    vl_original                             numeric(10,2)               NOT NULL,
    vl_acrescimo                            numeric(10,2)               NOT NULL,
    vl_desconto                             numeric(10,2)               NOT NULL,
    vl_atual                                numeric(10,2)               NOT NULL,
    vl_restante                             numeric(10,2)               NOT NULL,
    per_numero                              int4                        NOT NULL,
    per_legenda                             char(6)                     NOT NULL,
    -- aquisição: o número e a chave da nota do fornecedor
    numero                                  varchar(20)                     NULL,
    protocolo                               varchar(44)                     NULL,
    detalhe                                 text                            NULL,
    nml_cli_id                              int4                            NULL,
    nml_for_id                              int4                            NULL,
    nml_nome                                varchar(100)                    NULL,
    nml_cpf_cnpj                            varchar(20)                     NULL,
    observacao                              text                            NULL,
    cacl_atendente_id                       int4                            NULL,
    cacl_justificativa                      text                            NULL,
    -- a nota da venda (izapay-nfe): só o vínculo; tipo vazio = sem nota, autorizada false = tentativa pendente/rejeitada
    fiscal_tipo                             varchar(4)                      NULL,
    fiscal_id                               int4                            NULL,
    fiscal_numero                           int8                            NULL,
    fiscal_autorizada                       bool                            NULL,
    -- quem atendeu (venda: o usuário logado ou o escolhido no PDV); usuario_id = quem registrou
    atendente_id                            int4                            NULL,
    usuario_id                              int4                        NOT NULL,
    empresa_id                              int4                        NOT NULL,
    CONSTRAINT pk_operacao                  PRIMARY KEY (id),
    CONSTRAINT uk_operacao_protocolo        UNIQUE (empresa_id, protocolo),
    CONSTRAINT fk_operacao_empresa          FOREIGN KEY (empresa_id)        REFERENCES simples.tab_empresa(id),
    CONSTRAINT fk_operacao_cliente          FOREIGN KEY (nml_cli_id)        REFERENCES simples.tab_cliente(id),
    CONSTRAINT fk_operacao_fornecedor       FOREIGN KEY (nml_for_id)        REFERENCES simples.tab_fornecedor(id),
    CONSTRAINT fk_operacao_usuario          FOREIGN KEY (usuario_id)        REFERENCES simples.tab_usuario(id),
    CONSTRAINT fk_operacao_cancl_usuario    FOREIGN KEY (cacl_atendente_id) REFERENCES simples.tab_usuario(id),
    CONSTRAINT fk_operacao_atendente        FOREIGN KEY (atendente_id)      REFERENCES simples.tab_usuario(id)
);
CREATE INDEX ix_operacao_dia ON simples.tab_operacao (empresa_id, dt_dia);

CREATE TABLE simples.tab_operacao_item (
    id                                      serial4                     NOT NULL,
    operacao_id                             int4                            NULL,
    prod_id                                 int4                        NOT NULL,
    prod_nome                               varchar(120)                NOT NULL,
    prod_sku                                varchar(60)                     NULL,
    prod_und                                varchar(8)                      NULL,
    quant                                   numeric(10,3)               NOT NULL,
    vl_preco                                numeric(10,2)               NOT NULL,
    vl_subtotal                             numeric(10,2)               NOT NULL,
    vl_acrescimo                            numeric(10,2)               NOT NULL,
    vl_desconto                             numeric(10,2)               NOT NULL,
    vl_total                                numeric(10,2)               NOT NULL,
    dt_dia                                  date                        NOT NULL,
    dt_hora                                 time(6)                     NOT NULL,
    -- o período (AAMM e MMM.AA) do item, como na operação: agrupa os totais por mês
    per_numero                              int4                        NOT NULL DEFAULT 0,
    per_legenda                             char(6)                     NOT NULL DEFAULT '-',
    removido                                bool                        NOT NULL,
    fiscal                                  jsonb                           NULL,
    empresa_id                              int4                        NOT NULL,
    CONSTRAINT pk_operacao_item             PRIMARY KEY (id),
    CONSTRAINT fk_item_operacao             FOREIGN KEY (operacao_id)       REFERENCES simples.tab_operacao(id),
    CONSTRAINT fk_item_produto              FOREIGN KEY (prod_id)           REFERENCES simples.tab_produto(id),
    CONSTRAINT fk_item_empresa              FOREIGN KEY (empresa_id)        REFERENCES simples.tab_empresa(id)
);
CREATE INDEX ix_item_periodo ON simples.tab_operacao_item (empresa_id, per_numero, prod_id);

-- meio: R dinheiro | P Pix | C crédito | D débito | B boleto | Z a prazo   movimento: R receita | D despesa
-- pago = cpsc_realizada (o a prazo fica false até a baixa)
CREATE TABLE simples.tab_operacao_pagto (
    id                                      serial4                     NOT NULL,
    meio                                    char(1)                     NOT NULL,
    movimento                               char(1)                     NOT NULL,
    data                                    date                        NOT NULL,
    prazo                                   date                        NOT NULL,
    vencimento                              date                        NOT NULL,
    documento                               varchar(30)                     NULL,
    nml_cli_id                              int4                            NULL,
    nml_for_id                              int4                            NULL,
    nml_nome                                varchar(100)                    NULL,
    nml_cpf_cnpj                            varchar(20)                     NULL,
    valor                                   numeric(10,2)               NOT NULL,
    acrescimo                               numeric(10,2)               NOT NULL,
    desconto                                numeric(10,2)               NOT NULL,
    realizado                               numeric(10,2)               NOT NULL,
    cancelado                               bool                        NOT NULL,
    per_numero                              int4                        NOT NULL,
    per_legenda                             char(6)                     NOT NULL,
    observacao                              varchar(255)                    NULL,
    cpsc_realizada                          bool                        NOT NULL,
    cpsc_data                               date                            NULL,
    cpsc_meio                               char(1)                         NULL,
    cpsc_valor                              numeric(10,2)                   NULL,
    cpsc_operador                           int4                            NULL,
    usuario_id                              int4                            NULL,
    operacao_id                             int4                            NULL,
    empresa_id                              int4                        NOT NULL,
    CONSTRAINT pk_operacao_pagto            PRIMARY KEY (id),
    CONSTRAINT fk_pagto_operacao            FOREIGN KEY (operacao_id)       REFERENCES simples.tab_operacao(id),
    CONSTRAINT fk_pagto_cliente             FOREIGN KEY (nml_cli_id)        REFERENCES simples.tab_cliente(id),
    CONSTRAINT fk_pagto_fornecedor          FOREIGN KEY (nml_for_id)        REFERENCES simples.tab_fornecedor(id),
    CONSTRAINT fk_pagto_empresa             FOREIGN KEY (empresa_id)        REFERENCES simples.tab_empresa(id)
);

-- log das transferências de compra para venda (uma linha por transferência)
CREATE TABLE simples.tab_produto_transfer (
    id                                      serial4                     NOT NULL,
    conversao_id                            int4                            NULL,
    prod_orig_id                            int4                        NOT NULL,
    prod_orig_nome                          varchar(120)                NOT NULL,
    prod_orig_und                           varchar(8)                      NULL,
    prod_dest_id                            int4                        NOT NULL,
    prod_dest_nome                          varchar(120)                NOT NULL,
    prod_dest_und                           varchar(8)                      NULL,
    qtd_orig                                numeric(10,3)               NOT NULL,
    qtd_dest                                numeric(10,3)               NOT NULL,
    fator                                   numeric(10,3)               NOT NULL,
    observacao                              varchar(250)                    NULL,
    -- o lote da origem que saiu (opcional; o saldo dele baixa na hora) e o rótulo "id-código" de quando foi feita
    lote_id                                 int4                            NULL,
    lote_rotulo                             varchar(40)                     NULL,
    dt_dia                                  date                        NOT NULL,
    dt_hora                                 time(6)                     NOT NULL,
    usuario_id                              int4                            NULL,
    empresa_id                              int4                        NOT NULL,
    CONSTRAINT pk_prod_transferencia        PRIMARY KEY (id),
    CONSTRAINT fk_transf_conversao          FOREIGN KEY (conversao_id)      REFERENCES simples.tab_produto_conversao(id),
    CONSTRAINT fk_transf_origem             FOREIGN KEY (prod_orig_id)      REFERENCES simples.tab_produto(id),
    CONSTRAINT fk_transf_destino            FOREIGN KEY (prod_dest_id)      REFERENCES simples.tab_produto(id),
    CONSTRAINT fk_transf_empresa            FOREIGN KEY (empresa_id)        REFERENCES simples.tab_empresa(id)
);

-- ─── lotes e validades ───────────────────────────────────────────────────────────────────────────────────────────

-- Opcional, por produto e por quantidade: a loja informa depois da entrada só o que quer controlar, normalmente no
-- produto de compra (o fardo fechado no depósito). A soma dos saldos dos lotes de um produto nunca passa do estoque
-- dele (a diferença é o estoque "sem lote"). O saldo é um termômetro: "Atualizar saldos" (na tela) compara os lotes
-- com o estoque atual e baixa o excesso da validade mais próxima (abriu o fardo, o estoque dele caiu e o lote baixa).
CREATE TABLE simples.tab_produto_lote (
    id                                      serial4                     NOT NULL,
    produto_id                              int4                        NOT NULL,
    -- lote do fabricante, se a embalagem tiver
    codigo                                  varchar(30)                     NULL,
    dt_fabricacao                           date                            NULL,
    dt_validade                             date                        NOT NULL,
    qtd_entrada                             numeric(10,3)               NOT NULL,
    qtd_saldo                               numeric(10,3)               NOT NULL,
    -- a entrada de origem (nota/avulsa), só informativo
    operacao_id                             int4                            NULL,
    observacao                              varchar(250)                    NULL,
    -- quando o lote foi informado
    dt_dia                                  date                        NOT NULL,
    usuario_id                              int4                            NULL,
    empresa_id                              int4                        NOT NULL,
    CONSTRAINT pk_produto_lote              PRIMARY KEY (id),
    CONSTRAINT fk_lote_produto              FOREIGN KEY (produto_id)        REFERENCES simples.tab_produto(id),
    CONSTRAINT fk_lote_operacao             FOREIGN KEY (operacao_id)       REFERENCES simples.tab_operacao(id),
    CONSTRAINT fk_lote_empresa              FOREIGN KEY (empresa_id)        REFERENCES simples.tab_empresa(id)
);
CREATE INDEX ix_lote_validade ON simples.tab_produto_lote (empresa_id, produto_id, dt_validade);
-- a transferência (abrir o fardo) pode dizer de qual lote saiu
ALTER TABLE simples.tab_produto_transfer ADD CONSTRAINT fk_transf_lote FOREIGN KEY (lote_id) REFERENCES simples.tab_produto_lote(id);

-- ─── controle das rotinas ────────────────────────────────────────────────────────────────────────────────────────

-- por empresa e rotina: até onde ela já processou (ultimo_id) e quando rodou por último
-- (ex.: LOTE_SALDO = o "Atualizar saldos" dos lotes, que usa só dt_execucao)
CREATE TABLE simples.tab_job_controle (
    empresa_id                              int4                        NOT NULL,
    job                                     varchar(30)                 NOT NULL,
    ultimo_id                               int8                        NOT NULL DEFAULT 0,
    dt_execucao                             timestamp                       NULL,
    CONSTRAINT pk_job_controle              PRIMARY KEY (empresa_id, job),
    CONSTRAINT fk_job_controle_empresa      FOREIGN KEY (empresa_id)        REFERENCES simples.tab_empresa(id)
);
