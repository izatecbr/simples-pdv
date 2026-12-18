package simplespdv.app.cadastros.produto;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import simplespdv.app.cadastros.fornecedor.ProdutoFornecedorRepository;
import simplespdv.app.cadastros.grupo.GrupoRepository;
import simplespdv.app.comum.UnidadeMedida;
import simplespdv.infra.business.BusinessException;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.business.RegistroNaoLocalizadoException;
import simplespdv.infra.security.RequisicaoInfo;
import simplespdv.infra.util.Textos;
import simplespdv.infra.util.Validacoes;

import simplespdv.app.fiscais.FiscalJson;
import simplespdv.app.fiscais.ProdutoFiscal;
import java.util.Set;
import java.util.List;
import java.util.Objects;

// Produtos e serviços da empresa: incluir, alterar e consultar (sem exclusão: o que não se usa mais é inativado)
@Slf4j
@Service
public class ProdutoService {
    @Autowired
    private FiscalJson fiscalJson;

    private static final Set<String> CSOSN_NFCE = Set.of("102", "103", "300", "400", "500");
    // as classificações (cClassTrib) aceitas pelo izapay-nfe
    private static final Set<String> CCLASSTRIB_NFCE = Set.of("000001", "200003", "200034");

    @Autowired
    private ProdutoRepository repository;
    @Autowired
    private GrupoRepository grupoRepository;
    @Autowired
    private RequisicaoInfo requisicaoInfo;
    @Autowired
    private ProdutoFornecedorRepository produtoFornecedorRepository;

    @Transactional
    public Integer incluir(ProdutoRequest requisicao) {
        return gravar(new ProdutoEntity(), requisicao);
    }

    @Transactional
    public Integer alterar(Integer id, ProdutoRequest requisicao) {
        return gravar(buscarEntity(id), requisicao);
    }

    private Integer gravar(ProdutoEntity entidade, ProdutoRequest requisicao) {
        Validacoes.requerido(requisicao.getNome(), "Nome");
        Validacoes.requerido(requisicao.getTipo(), "Tipo");
        UnidadeMedida unidade = requisicao.getUnidade() == null ? UnidadeMedida.UN : requisicao.getUnidade();
        // unidade de compra (CX, FRD, PCT...): produto de COMPRA (não vai para a venda; liga ao de venda pela conversão).
        // Só produto (P): serviço é sempre de venda
        if (!unidade.isVenda() && requisicao.getTipo() != ProdutoTipo.P)
            throw new RegistroIncompativelException("A unidade %s é de compra: só para produto".formatted(unidade.getSigla()));
        if (requisicao.getPreco() != null && requisicao.getPreco() < 0)
            throw new RegistroIncompativelException("O preço não pode ser negativo");
        if (requisicao.getDesconto() != null && (requisicao.getDesconto() < 0 || requisicao.getDesconto() > 100))
            throw new RegistroIncompativelException("O desconto vai de 0 a 100%");
        Integer empresa = requisicaoInfo.getEmpresa();
        String sku = requisicao.getSku() == null || requisicao.getSku().isBlank() ? null
                : Textos.ajusta(requisicao.getSku().trim().toUpperCase(), 60);
        // na inclusão o id ainda é nulo (0 não existe)
        Integer id = entidade.getId() == null ? 0 : entidade.getId();
        if (sku != null && repository.existsByEmpresaAndSkuIgnoreCaseAndIdNot(empresa, sku, id))
            throw new BusinessException("SKU duplicado", "Já existe um produto com este SKU nesta empresa.");
        if (requisicao.getGrupo() != null && !grupoRepository.existsByIdAndEmpresa(requisicao.getGrupo(), empresa))
            throw new RegistroIncompativelException("Grupo não localizado");
        // subgrupo: só com grupo, e tem que ser um subgrupo daquele grupo
        Integer subgrupo = requisicao.getGrupo() == null ? null : requisicao.getSubgrupo();
        if (subgrupo != null && !grupoRepository.existsByIdAndEmpresaAndPai(subgrupo, empresa, requisicao.getGrupo()))
            throw new RegistroIncompativelException("O subgrupo não pertence ao grupo escolhido");

        entidade.setEmpresa(empresa);
        entidade.setNome(Textos.ajusta(requisicao.getNome().trim(), 120));
        entidade.setSku(sku);
        entidade.setTipo(requisicao.getTipo());
        entidade.setUnidade(unidade);
        entidade.setPreco(requisicao.getPreco() == null ? 0 : Math.round(requisicao.getPreco() * 100) / 100.0);
        // promoção: nulo = mantém o atual (a tela que não conhece o campo não zera o desconto ao gravar)
        if (requisicao.getDesconto() != null)
            entidade.setDesconto(Math.round(requisicao.getDesconto() * 100) / 100.0);
        entidade.setGrupo(requisicao.getGrupo());
        entidade.setSubgrupo(subgrupo);
        entidade.setInativo(requisicao.isInativo());
        // a unidade decide: de venda (UN, KG, L...) = produto de venda; de compra (CX, FRD...) = produto de compra
        // vendido no PDV: o que o cadastro disser (o fardo também pode ser vendido); sem informar, pela unidade
        entidade.setVenda(requisicao.getVenda() != null ? requisicao.getVenda() : unidade.isVenda());
        // controle de estoque: ativo, mínimo (não faltar), máximo (não estragar) e a meta de venda do mês; o saldo
        // (est_atual) não é gravado por aqui
        ProdutoEstoque informado = requisicao.getEstoque() == null ? new ProdutoEstoque() : requisicao.getEstoque();
        if (informado.getMinimo() < 0 || informado.getMaximo() < 0 || informado.getMeta() < 0)
            throw new RegistroIncompativelException("Estoque mínimo, máximo e meta não podem ser negativos");
        if (entidade.getEstoque() == null)
            entidade.setEstoque(new ProdutoEstoque());
        entidade.getEstoque().setAtivo(informado.isAtivo());
        entidade.getEstoque().setMinimo(informado.getMinimo());
        entidade.getEstoque().setMaximo(informado.getMaximo());
        entidade.getEstoque().setMeta(informado.getMeta());
        if (requisicao.getFiscal() != null)
            entidade.setFiscal(fiscalJson.gravar(fiscal(requisicao.getFiscal(), requisicao.getTipo())));
        repository.save(entidade);
        log.info("Produto gravado: Id:{}, Nome:{}, Tipo:{}", entidade.getId(), entidade.getNome(), entidade.getTipo());
        return entidade.getId();
    }

    // os fornecedores do produto e o código dele em cada um (das notas de compra)
    public List<ProdutoFornecedorRepository.Vinculo> fornecedores(Integer id) {
        buscarEntity(id);
        return produtoFornecedorRepository.doProduto(id);
    }

    public ProdutoEntity buscarEntity(Integer id) {
        ProdutoEntity entidade = repository.findById(id).orElseThrow(RegistroNaoLocalizadoException::new);
        if (!Objects.equals(entidade.getEmpresa(), requisicaoInfo.getEmpresa()))
            throw new RegistroNaoLocalizadoException();
        return entidade;
    }

    // tipos: filtro opcional (ex.: S = serviços) | estoque = true: só os ativos que controlam estoque (entrada avulsa)
    public Page<ProdutoResponse> listar(String localiza, List<ProdutoTipo> tipos, boolean estoque, Pageable pageable) {
        Integer empresa = requisicaoInfo.getEmpresa();
        String texto = Textos.localiza(localiza);
        if (estoque)
            return repository.findByEmpresaAndEstoqueAtivoTrueAndInativoFalseAndLocalizaContaining(empresa, texto, pageable);
        return tipos == null || tipos.isEmpty()
                ? repository.findByEmpresaAndLocalizaContaining(empresa, texto, pageable)
                : repository.findByEmpresaAndTipoInAndLocalizaContaining(empresa, tipos, texto, pageable);
    }

    // aba Fiscal: só dígitos nos códigos; CFOP pelo CSOSN quando vazio (500 = 5405, os demais 5102); PIS/COFINS
    // padrão 99. Ativo (só produto P, o único que sai na NFC-e): confere o que a nota exige, para o erro aparecer aqui
    // e não na hora de emitir
    private ProdutoFiscal fiscal(ProdutoFiscal informado, ProdutoTipo tipo) {
        ProdutoFiscal f = new ProdutoFiscal();
        f.setAtivo(informado.isAtivo() && tipo == ProdutoTipo.P);
        f.setNcm(digitos(informado.getNcm()));
        f.setCest(digitos(informado.getCest()));
        f.setIndEscala(vazio(informado.getIndEscala()) ? null : informado.getIndEscala().trim().toUpperCase());
        f.setOrigem(vazio(informado.getOrigem()) ? null : informado.getOrigem().trim());
        f.setCsosn(vazio(informado.getCsosn()) ? null : informado.getCsosn().trim());
        String cfop = digitos(informado.getCfop());
        f.setCfop(cfop != null ? cfop : f.getCsosn() == null ? null : "500".equals(f.getCsosn()) ? "5405" : "5102");
        f.setPisCst(vazio(informado.getPisCst()) ? "99" : informado.getPisCst().trim());
        f.setCofinsCst(vazio(informado.getCofinsCst()) ? "99" : informado.getCofinsCst().trim());
        f.setEan(digitos(informado.getEan()));
        f.setCclasstrib(digitos(informado.getCclasstrib()));
        if (!f.isAtivo())
            return f;
        if (f.getNcm() == null || f.getNcm().length() != 8)
            throw new RegistroIncompativelException("Fiscal: o NCM tem 8 dígitos");
        if (f.getCest() != null && f.getCest().length() != 7)
            throw new RegistroIncompativelException("Fiscal: o CEST tem 7 dígitos");
        if (f.getIndEscala() != null && !Set.of("S", "N").contains(f.getIndEscala()))
            throw new RegistroIncompativelException("Fiscal: indicador de escala é S ou N");
        if (f.getOrigem() == null || !f.getOrigem().matches("[0-8]"))
            throw new RegistroIncompativelException("Fiscal: escolha a origem da mercadoria");
        if (f.getCsosn() == null || !CSOSN_NFCE.contains(f.getCsosn()))
            throw new RegistroIncompativelException("Fiscal: escolha o CSOSN (102, 103, 300, 400 ou 500)");
        if (f.getCfop().length() != 4)
            throw new RegistroIncompativelException("Fiscal: o CFOP tem 4 dígitos");
        if (f.getEan() != null && !Set.of(8, 12, 13, 14).contains(f.getEan().length()))
            throw new RegistroIncompativelException("Fiscal: o código de barras (EAN) tem 8, 12, 13 ou 14 dígitos");
        if (!CCLASSTRIB_NFCE.contains(f.getCclasstrib()))
            throw new RegistroIncompativelException("Fiscal: escolha a classificação tributária (cClassTrib)");
        return f;
    }

    private static String digitos(String texto) {
        String d = texto == null ? "" : texto.replaceAll("\\D", "");
        return d.isEmpty() ? null : d;
    }

    private static boolean vazio(String texto) {
        return texto == null || texto.isBlank();
    }
}
