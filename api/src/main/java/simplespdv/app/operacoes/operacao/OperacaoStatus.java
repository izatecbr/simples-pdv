package simplespdv.app.operacoes.operacao;

import com.fasterxml.jackson.annotation.JsonFormat;

@JsonFormat(shape = JsonFormat.Shape.OBJECT)
public enum OperacaoStatus {
    C("Concluída"),
    L("Cancelada"),
    ;
    private String legenda;
    private OperacaoStatus(String legenda){
        this.legenda = legenda;
    }

    public String getLegenda() {
        return legenda;
    }
    public String getId(){
        return name();
    }
}
