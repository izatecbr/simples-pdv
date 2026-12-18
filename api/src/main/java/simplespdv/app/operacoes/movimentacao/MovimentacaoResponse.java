package simplespdv.app.operacoes.movimentacao;

import simplespdv.app.operacoes.operacao.OperacaoTipo;
import lombok.Data;

import java.time.LocalDate;

// Linha de Movimentações: a operação (não o pagamento).
// valor: o atual da operação; o sinal fica por conta do movimento (R entra, D sai), que vem do tipo
@Data
public class MovimentacaoResponse {
    private Integer id;
    private String localizador;
    private LocalDate data;
    private String titulo;
    private String nome;
    private double valor;
    // em aberto (pagamentos nem compensados nem cancelados): > 0 = pendente
    private double restante;
    // só o id ("R", "D"...): os enums viram objeto no JSON e a tela compara pelo id
    private String tipo;
    private String movimento;
    // a nota da venda: NFCE com o número; fiscalAutorizada = dá para ver e reimprimir o cupom
    private String fiscalTipo;
    private Long fiscalNumero;
    private boolean fiscalAutorizada;

    public MovimentacaoResponse(Integer id, String localizador, LocalDate data, String titulo, String nome, Double valor,
                                OperacaoTipo tipo, Double restante, String fiscalTipo, Long fiscalNumero, Boolean fiscalAutorizada) {
        this.id = id;
        this.localizador = localizador;
        this.data = data;
        this.titulo = titulo;
        this.nome = nome;
        this.valor = valor == null ? 0 : valor;
        this.tipo = tipo == null ? null : tipo.name();
        this.movimento = tipo == null ? null : tipo.getMovimento().name();
        this.restante = restante == null ? 0 : restante;
        this.fiscalTipo = fiscalTipo;
        this.fiscalNumero = fiscalNumero;
        this.fiscalAutorizada = Boolean.TRUE.equals(fiscalAutorizada);
    }
}
