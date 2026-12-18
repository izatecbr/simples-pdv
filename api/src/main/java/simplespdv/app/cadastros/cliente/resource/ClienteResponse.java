package simplespdv.app.cadastros.cliente.resource;

import simplespdv.app.comum.Celular;
import simplespdv.app.comum.Domicilio;

import java.time.LocalDate;

public interface ClienteResponse {
    Integer getId();
    String getNome();
    String getCpfCnpj();
    String getEmail();
    LocalDate getAniversario();
    Celular getCelular();
    Domicilio getDomicilio();
    // anotação rápida do cliente (até 80 letras), ex.: na água, os galões e as validades
    String getAdicionais();
}
