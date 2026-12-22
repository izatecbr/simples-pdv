package simplespdv.app.aquisicao;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

// a nota de compra já lida, como o serviço de notas (izapay-nfe) devolve
public record NotaEntrada(String chave, long numero, String serie, LocalDate emissao, String emitenteCnpj, String emitenteNome,
                          String destinatarioCnpj, double total, List<Item> itens) {

    // o item como o fornecedor vende: codigo = cProd, ean = a embalagem, eanUnidade = a unidade; fiscal = o de entrada
    public record Item(String codigo, String ean, String eanUnidade, String nome, String unidade, double quantidade, double preco,
                       double total, Map<String, Object> fiscal) {
    }
}
