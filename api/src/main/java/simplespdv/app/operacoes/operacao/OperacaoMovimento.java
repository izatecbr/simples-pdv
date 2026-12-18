package simplespdv.app.operacoes.operacao;

import com.fasterxml.jackson.annotation.JsonFormat;

@JsonFormat(shape = JsonFormat.Shape.OBJECT)
public enum OperacaoMovimento {
    R("Receita"),D("Despesa"),I("Isento");
    private String legenda;
    private OperacaoMovimento(String legenda){
        this.legenda=legenda;
    }

    public String getLegenda() {
        return legenda;
    }
    public String getId(){
        return name();
    }
}
