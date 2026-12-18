package simplespdv.app.comum;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Transient;
import lombok.Data;

@Data
@Embeddable
public class Nominal {
    // id vindo da tela, ainda sem dizer se é cliente ou fornecedor (não é gravado)
    @Transient
    private Integer id;
    @Column(name = "nml_cli_id")
    private Integer cliente;
    @Column(name = "nml_for_id")
    private Integer fornecedor;
    @Column(name = "nml_nome")
    private String nome;
    // CPF/CNPJ copiado no momento, ou o "CPF na nota" do cliente de balcão (só dígitos)
    @Column(name = "nml_cpf_cnpj")
    private String cpfCnpj;

    public Integer getId() {
        return cliente != null ? cliente : fornecedor != null ? fornecedor : id;
    }

    public static Nominal cliente(Integer id, String nome) {
        Nominal nominal = new Nominal();
        nominal.setCliente(id);
        nominal.setNome(nome);
        return nominal;
    }

    public static Nominal fornecedor(Integer id, String nome) {
        Nominal nominal = new Nominal();
        nominal.setFornecedor(id);
        nominal.setNome(nome);
        return nominal;
    }

    // só o nome, sem cadastro (ex.: "Cliente balcão")
    public static Nominal avulso(String nome) {
        Nominal nominal = new Nominal();
        nominal.setNome(nome);
        return nominal;
    }

    // operação e pagamento não compartilham a mesma instância embutida
    public Nominal copia() {
        Nominal copia = new Nominal();
        copia.setCliente(cliente);
        copia.setFornecedor(fornecedor);
        copia.setNome(nome);
        copia.setCpfCnpj(cpfCnpj);
        return copia;
    }

    public static Nominal copia(Nominal origem) {
        return origem == null ? null : origem.copia();
    }
}
