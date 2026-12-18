package simplespdv.app.operacoes.operacao;

import com.fasterxml.jackson.annotation.JsonFormat;

@JsonFormat(shape = JsonFormat.Shape.OBJECT)
public enum OperacaoTipo {
    V("Venda", OperacaoMovimento.R),

    A("Aquisição", OperacaoMovimento.D),

    E("Entrada", OperacaoMovimento.I), // entrada no estoque sem financeiro
    R("Receita", OperacaoMovimento.R), // lançamento no caixa: entrou dinheiro (já baixado)
    D("Despesa", OperacaoMovimento.D), // lançamento no caixa: saiu dinheiro (já baixado)
    ;

    private String legenda;
    private OperacaoMovimento movimento;

    private OperacaoTipo(String legenda, OperacaoMovimento movimento){
        this.legenda = legenda;
        this.movimento = movimento;
    }

    public String getLegenda() {
        return legenda;
    }

    public OperacaoMovimento getMovimento() {
        return movimento;
    }
    public String getId(){
        return name();
    }
}
