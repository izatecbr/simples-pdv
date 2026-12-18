-- Carga inicial: a loja e o administrador.
-- Login: admin | senha: open (bcrypt abaixo). Troque a senha antes de usar com dados de verdade.
INSERT INTO simples.tab_empresa (nome, fantasia) VALUES ('Simples PDV', 'Simples PDV');

INSERT INTO simples.tab_usuario (login, nome, senha, admin, inativo, empresa_id)
SELECT 'admin', 'Administrador', '$2a$10$dLCYGVFqKoPGOJqsI44pjecalVbdr4Yvw7uUO.hwrcjzbYnTsVidq', true, false, e.id
FROM simples.tab_empresa e WHERE e.fantasia = 'Simples PDV';
