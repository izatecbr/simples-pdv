package simplespdv.app.cadastros.produto.conversao;

import simplespdv.app.cadastros.produto.ProdutoEntity;
import simplespdv.app.cadastros.produto.ProdutoRepository;
import simplespdv.app.cadastros.produto.ProdutoTipo;
import simplespdv.app.cadastros.produto.lote.ProdutoLoteEntity;
import simplespdv.app.cadastros.produto.lote.ProdutoLoteRepository;
import simplespdv.app.comum.Data;
import simplespdv.app.comum.UnidadeMedida;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.business.RegistroNaoLocalizadoException;
import simplespdv.infra.security.RequisicaoInfo;
import simplespdv.infra.util.Textos;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * Transferência interna de estoque (ótica de cadastro, sem operação nem financeiro): a conversão liga dois produtos P
 * do mesmo item vendido de formas diferentes (fardo 10 kg -> kg -> pacote 100 g) e transferir tira da origem e põe no
 * destino multiplicado pelo fator. Os dois precisam controlar estoque; a origem pode ficar negativa (o físico nem
 * sempre bate com o digital). Informado o lote da origem (o fardo aberto), o saldo dele baixa na hora.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProdutoConversaoService {
    private final ProdutoConversaoRepository repository;
    private final ProdutoTransferenciaRepository transferenciaRepository;
    private final ProdutoRepository produtoRepository;
    private final ProdutoLoteRepository loteRepository;
    private final RequisicaoInfo requisicaoInfo;

    public List<ProdutoConversaoEntity> listar() {
        return repository.findByEmpresaAndInativoFalseOrderByOrigemNomeAscDestinoNomeAsc(requisicaoInfo.getEmpresa());
    }

    // o par é único: se já existiu (inativo), volta a valer com o fator novo
    @Transactional
    public ProdutoConversaoEntity incluir(ConversaoRequest requisicao) {
        Integer empresa = requisicaoInfo.getEmpresa();
        if (requisicao.getOrigem() == null || requisicao.getDestino() == null)
            throw new RegistroIncompativelException("Informe o produto de origem e o de destino");
        if (Objects.equals(requisicao.getOrigem(), requisicao.getDestino()))
            throw new RegistroIncompativelException("A origem e o destino precisam ser produtos diferentes");
        ProdutoEntity origem = produto(requisicao.getOrigem(), empresa);
        ProdutoEntity destino = produto(requisicao.getDestino(), empresa);
        ProdutoConversaoEntity conversao = repository.findByEmpresaAndOrigemIdAndDestinoId(empresa, origem.getId(), destino.getId())
                .orElseGet(ProdutoConversaoEntity::new);
        if (conversao.getId() != null && !conversao.isInativo())
            throw new RegistroIncompativelException("Já existe a conversão de " + origem.getNome() + " para " + destino.getNome());
        conversao.setOrigem(ProdutoRef.de(origem));
        conversao.setDestino(ProdutoRef.de(destino));
        conversao.setFator(fator(requisicao.getFator()));
        conversao.setInativo(false);
        conversao.setEmpresa(empresa);
        return repository.save(conversao);
    }

    // só o fator muda (para outro par, inclua outra); o nome e a unidade são copiados de novo do cadastro
    @Transactional
    public ProdutoConversaoEntity alterar(Integer id, ConversaoRequest requisicao) {
        Integer empresa = requisicaoInfo.getEmpresa();
        ProdutoConversaoEntity conversao = conversao(id, empresa);
        conversao.setFator(fator(requisicao.getFator()));
        conversao.setOrigem(ProdutoRef.de(produto(conversao.getOrigem().getId(), empresa)));
        conversao.setDestino(ProdutoRef.de(produto(conversao.getDestino().getId(), empresa)));
        return repository.save(conversao);
    }

    // inativa (o histórico das transferências fica)
    @Transactional
    public Integer inativar(Integer id) {
        ProdutoConversaoEntity conversao = conversao(id, requisicaoInfo.getEmpresa());
        conversao.setInativo(true);
        repository.save(conversao);
        return id;
    }

    @Transactional
    public TransferenciaFeita transferir(Integer id, TransferenciaRequest requisicao) {
        Integer empresa = requisicaoInfo.getEmpresa();
        ProdutoConversaoEntity conversao = conversao(id, empresa);
        double quantidade = requisicao.getQuantidade() == null ? 0 : arredondar(requisicao.getQuantidade());
        if (quantidade <= 0)
            throw new RegistroIncompativelException("Informe a quantidade a transferir");
        ProdutoEntity origem = produto(conversao.getOrigem().getId(), empresa);
        ProdutoEntity destino = produto(conversao.getDestino().getId(), empresa);
        for (ProdutoEntity produto : List.of(origem, destino))
            if (!produto.getEstoque().isAtivo())
                throw new RegistroIncompativelException("Ligue o controle de estoque de " + produto.getNome());
        double entra = arredondar(quantidade * conversao.getFator());
        inteiro(origem, quantidade);
        inteiro(destino, entra);
        ProdutoLoteEntity lote = requisicao.getLote() == null ? null : lote(requisicao.getLote(), empresa, origem, quantidade);

        produtoRepository.movimentarEstoque(origem.getId(), -quantidade);
        produtoRepository.movimentarEstoque(destino.getId(), entra);

        ProdutoTransferenciaEntity transferencia = new ProdutoTransferenciaEntity();
        transferencia.setConversao(conversao.getId());
        transferencia.setOrigem(ProdutoRef.de(origem));
        transferencia.setDestino(ProdutoRef.de(destino));
        transferencia.setQuantidadeOrigem(quantidade);
        transferencia.setQuantidadeDestino(entra);
        transferencia.setFator(conversao.getFator());
        if (requisicao.getObservacao() != null && !requisicao.getObservacao().isBlank())
            transferencia.setObservacao(Textos.ajusta(requisicao.getObservacao().trim(), 250));
        transferencia.setData(Data.of());
        transferencia.setUsuario(requisicaoInfo.getUsuario());
        if (lote != null) {
            lote.setSaldo(arredondar(lote.getSaldo() - quantidade));
            loteRepository.save(lote);
            transferencia.setLote(lote.getId());
            transferencia.setLoteRotulo(rotulo(lote));
        }
        transferencia.setEmpresa(empresa);
        transferenciaRepository.save(transferencia);

        // o saldo lido antes da movimentação (est_atual não é atualizado pela entidade) mais o que mudou
        double saldoOrigem = arredondar(origem.getEstoque().getAtual() - quantidade);
        double saldoDestino = arredondar(destino.getEstoque().getAtual() + entra);
        log.info("Transferência {}: {} {} de {} -> {} {} em {} (saldos {} / {})", transferencia.getId(), quantidade,
                sigla(origem.getUnidade()), origem.getNome(), entra, sigla(destino.getUnidade()), destino.getNome(),
                saldoOrigem, saldoDestino);
        return new TransferenciaFeita(transferencia, saldoOrigem, saldoDestino);
    }

    public Page<ProdutoTransferenciaEntity> historico(Pageable pageable) {
        return transferenciaRepository.findByEmpresaOrderByIdDesc(requisicaoInfo.getEmpresa(), pageable);
    }

    private ProdutoConversaoEntity conversao(Integer id, Integer empresa) {
        ProdutoConversaoEntity conversao = repository.findByIdAndEmpresa(id, empresa)
                .orElseThrow(() -> new RegistroNaoLocalizadoException("Conversão", id));
        if (conversao.isInativo())
            throw new RegistroIncompativelException("Esta conversão está inativa");
        return conversao;
    }

    // o lote é da origem, desta empresa, e tem saldo para a quantidade transferida
    private ProdutoLoteEntity lote(Integer id, Integer empresa, ProdutoEntity origem, double quantidade) {
        ProdutoLoteEntity lote = loteRepository.findByIdAndEmpresa(id, empresa)
                .orElseThrow(() -> new RegistroNaoLocalizadoException("Lote", id));
        if (!Objects.equals(lote.getProduto(), origem.getId()))
            throw new RegistroIncompativelException("O lote " + rotulo(lote) + " não é de " + origem.getNome());
        if (arredondar(lote.getSaldo()) < quantidade)
            throw new RegistroIncompativelException("O lote " + rotulo(lote) + " tem só " + String.valueOf(lote.getSaldo()).replace('.', ',').replaceAll(",0$", "")
                    + " de saldo: transfira até isso por ele, ou o resto sem lote");
        return lote;
    }

    // "id-código" (só o id, se o lote não tem código): o que a tela mostra e o histórico guarda
    private static String rotulo(ProdutoLoteEntity lote) {
        return lote.getCodigo() == null ? String.valueOf(lote.getId()) : Textos.ajusta(lote.getId() + "-" + lote.getCodigo(), 40);
    }

    // produto P da empresa (serviço não tem estoque)
    private ProdutoEntity produto(Integer id, Integer empresa) {
        ProdutoEntity produto = produtoRepository.findById(id)
                .filter(p -> Objects.equals(p.getEmpresa(), empresa))
                .orElseThrow(() -> new RegistroNaoLocalizadoException("Produto", id));
        if (produto.getTipo() != ProdutoTipo.P)
            throw new RegistroIncompativelException(produto.getNome() + " não é um produto (serviço não tem estoque)");
        return produto;
    }

    // unidade sem casas decimais (UN, PCT, FRD...): a quantidade precisa ser inteira ("12,5 pacotes" não existe)
    private static void inteiro(ProdutoEntity produto, double quantidade) {
        UnidadeMedida unidade = produto.getUnidade();
        if (unidade != null && unidade.getCasasDecimais() == 0 && quantidade != Math.rint(quantidade))
            throw new RegistroIncompativelException(produto.getNome() + " é contado em " + unidade.getLegenda().toLowerCase()
                    + " inteiro: a transferência daria " + String.valueOf(quantidade).replace('.', ','));
    }

    private static double fator(Double fator) {
        if (fator == null || fator <= 0)
            throw new RegistroIncompativelException("Informe o fator maior que zero (1 da origem = quanto do destino)");
        return arredondar(fator);
    }

    private static String sigla(UnidadeMedida unidade) {
        return unidade == null ? "" : unidade.getSigla();
    }

    private static double arredondar(double valor) {
        return Math.round(valor * 1000) / 1000.0;
    }
}
