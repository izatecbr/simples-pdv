package simplespdv.app.cadastros.grupo.resource;

public interface GrupoResponse {
    Integer getId();
    String getNome();
    boolean isInativo();
    // subgrupo: o grupo pai (nulo = é um grupo)
    boolean isSubgrupo();
    Integer getPai();
}
