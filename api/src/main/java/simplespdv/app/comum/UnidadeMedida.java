package simplespdv.app.comum;
import com.fasterxml.jackson.annotation.JsonFormat;

@JsonFormat(shape = JsonFormat.Shape.OBJECT)
public enum UnidadeMedida {
    UN("Unidade", "UN", 0,true),
    KG("Quilograma", "KG", 3,true),
    LT("Litro", "L", 3,true),
    DIA("Dia", "D", 0,true),
    HORA("Hora", "H", 0,true),

    PC("Peça", "PC", 0,false),
    PCT("Pacote", "PCT", 0,false),
    FRD("Fardo", "FRD", 0,false),
    SC("Saco", "SC", 0,false),
    CX("Caixa", "CX", 0,false),
    UND("Unidade", "UN", 0,false),
    SCO("Saco", "SCO", 0,false),
    GR("Grama", "G", 3,false),

    // como costumam vir nas notas fiscais de compra (uCom): só para produtos de compra
    UNID("Unidade", "UNID", 0,false),
    UNI("Unidade", "UNI", 0,false),
    CXA("Caixa", "CXA", 0,false),
    FD("Fardo", "FD", 0,false),
    FDO("Fardo", "FDO", 0,false),
    PT("Pacote/Pote", "PT", 0,false),
    PAC("Pacote", "PAC", 0,false),
    DP("Display", "DP", 0,false),
    DISP("Display", "DISP", 0,false),
    G("Grama", "G", 3,false),
    L("Litro", "L", 3,false),
    ML("Mililitro", "ML", 0,false),
    LATA("Lata", "LATA", 0,false),
    GF("Garrafa", "GF", 0,false),
    GFA("Garrafa", "GFA", 0,false),
    DZ("Dúzia", "DZ", 0,false),
    BD("Bandeja", "BD", 0,false),
    BDJ("Bandeja", "BDJ", 0,false),
    CT("Cartela", "CT", 0,false),
    BL("Blister", "BL", 0,false),
    POTE("Pote", "POTE", 0,false),
    RL("Rolo", "RL", 0,false),
    GL("Galão", "GL", 0,false),
    KIT("Kit", "KIT", 0,false),
    CJ("Conjunto", "CJ", 0,false),
    MIL("Milheiro", "MIL", 0,false),
    CENTO("Cento", "CENTO", 0,false),
    ;

    private final String legenda;
    private final String sigla;
    private final int casasDecimais;
    private final boolean venda;
    private UnidadeMedida(String legenda, String sigla, int casasDecimais, boolean venda) {
        this.legenda = legenda;
        this.sigla = sigla;
        this.casasDecimais = casasDecimais;
        this.venda = venda;
    }

    // o enum sai como objeto no JSON: o id leva o nome da constante ("UN", "UND"...), que a sigla não distingue
    public String getId() {
        return name();
    }

    public String getLegenda() {
        return legenda;
    }

    public String getSigla() {
        return sigla;
    }

    public int getCasasDecimais() {
        return casasDecimais;
    }

    public boolean isVenda() {
        return venda;
    }
}
