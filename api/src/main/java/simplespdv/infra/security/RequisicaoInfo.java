package simplespdv.infra.security;

import lombok.Data;

import java.util.List;

@Data
public class RequisicaoInfo {
    // empresa ativa: a padrão do token ou a escolhida no header x-empresa (sempre uma das "empresas" do token)
    private Integer empresa;
    // empresa padrão do usuário (claim "empresa")
    private Integer empresaPadrao;
    // empresas que o usuário acessa (claim "empresas": a padrão + tab_usuario_empresa)
    private List<Integer> empresas = List.of();
    private Integer usuario;
    private String login;
    // claim "admin" do token: gerencia os usuários das empresas que ele acessa
    private boolean admin;
}
