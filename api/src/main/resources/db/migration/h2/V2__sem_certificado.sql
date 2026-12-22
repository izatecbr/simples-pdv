-- o certificado, a senha e o ambiente da SEFAZ são do serviço de notas (izapay-nfe), não deste projeto
ALTER TABLE acesso.tab_empresa DROP COLUMN cert_senha;
ALTER TABLE acesso.tab_empresa DROP COLUMN ambiente;
