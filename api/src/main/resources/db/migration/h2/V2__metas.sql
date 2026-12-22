-- as metas do Desempenho (0 = sem meta). Do produto: quanto se quer vender por dia, na unidade dele. Do usuário: as vendas
-- que ele quer atender no mês (R$)
ALTER TABLE comercializacao.tab_produto ADD COLUMN meta numeric(10,3) DEFAULT 0 NOT NULL;
ALTER TABLE acesso.tab_usuario ADD COLUMN meta numeric(10,2) DEFAULT 0 NOT NULL;
