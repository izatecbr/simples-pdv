package simplespdv.app.operacoes.pagamento;

import java.util.Arrays;

public enum MeioPagamento {
    R("Dinheiro"),
    P("Pix"),
    C("Crédito"),
    D("Débito"),
    B("Boleto"),
    Z("Prazo"),
    ;
    private String legenda;

    private MeioPagamento(String legenda) {
        this.legenda = legenda;
    }

    public String getLegenda() {
        return legenda;
    }

    public String getId() {
        return name();
    }
    
    public static MeioPagamento[] getOpcoes() {
    	return Arrays.stream(MeioPagamento.values())
    			.filter(m -> m != MeioPagamento.Z)
    			.toArray(MeioPagamento[]::new);
    }
   
}
