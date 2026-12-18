package simplespdv.app.acessos;

import simplespdv.app.comum.Endereco;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Setter;

/**
 * A loja (uma por instalação). A tabela também tem a coluna "fiscal" (emitente da NFC-e), que esta versão não usa:
 * fica no banco para quem contratar a emissão, sem mapear aqui.
 */
@lombok.Data
@Entity
@Table(name = "tab_empresa", schema = "simples")
public class EmpresaEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    @Column(nullable = false)
    private Integer id;

    @Column(name = "cpf_cnpj")
    private String cpfCnpj;

    private String fantasia;

    private String nome;

    private String email;

    private String telefone;

    @Embedded
    private Endereco endereco;
}
