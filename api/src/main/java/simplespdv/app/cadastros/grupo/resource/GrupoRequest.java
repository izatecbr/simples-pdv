package simplespdv.app.cadastros.grupo.resource;

import lombok.Data;

@Data
public class GrupoRequest {
    private String nome;
    private boolean inativo;
    // grupo pai: nulo = é um grupo; preenchido = subgrupo daquele grupo (um nível só)
    private Integer pai;
}
