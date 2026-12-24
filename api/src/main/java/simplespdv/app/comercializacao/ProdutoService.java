package simplespdv.app.comercializacao;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import simplespdv.app.acesso.EmpresaService;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.business.RegistroNaoLocalizadoException;
import simplespdv.infra.security.RequisicaoInfo;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Os produtos vendidos. O SKU (o código de barras da unidade) é único: o mesmo item nunca vira dois produtos, mesmo
 * comprado de vários fornecedores
 */
@Service
@RequiredArgsConstructor
public class ProdutoService {
    private static final Set<String> CSOSN = Set.of("102", "103", "300", "400", "500");

    private final ProdutoRepository repository;
    private final EmpresaService empresaService;
    private final JsonMapper json;
    private final RequisicaoInfo requisicaoInfo;

    public List<ProdutoResponse> listar(String termo) {
        return repository.buscar(empresaService.atual().getId(), termo == null ? "" : termo.trim()).stream().map(this::resposta).toList();
    }

    public ProdutoResponse detalhe(Integer id) {
        return resposta(buscar(id));
    }

    public Optional<ProdutoEntity> porSku(Integer empresa, String sku) {
        String s = sku(sku);
        return s == null ? Optional.empty() : repository.findFirstByEmpresaAndSku(empresa, s);
    }

    public ProdutoEntity buscar(Integer id) {
        Integer empresa = empresaService.atual().getId();
        return repository.findById(id == null ? 0 : id)
                .filter(p -> Objects.equals(p.getEmpresa(), empresa))
                .orElseThrow(() -> new RegistroNaoLocalizadoException("Produto", id));
    }

    // id nulo = novo. O saldo não muda por aqui; o preço de venda, só pelo administrador (sem ele, o novo nasce sem preço)
    @Transactional
    public ProdutoEntity salvar(Integer id, ProdutoRequest dados) {
        if (dados == null || vazio(dados.getNome()))
            throw new RegistroIncompativelException("Informe a descrição do produto");
        Integer empresa = empresaService.atual().getId();
        ProdutoEntity p = id == null ? new ProdutoEntity() : buscar(id);
        String sku = sku(dados.getSku());
        porSku(empresa, sku).filter(outro -> !Objects.equals(outro.getId(), p.getId())).ifPresent(outro -> {
            throw new RegistroIncompativelException("O SKU " + sku + " já é do produto \"" + outro.getNome() + "\"");
        });
        String unidade = vazio(dados.getUnidade()) ? "UN" : dados.getUnidade().trim().toUpperCase(Locale.ROOT);
        if (unidade.length() > 6)
            throw new RegistroIncompativelException("A unidade tem até 6 letras (ex.: UN, KG)");
        if (dados.getPreco() != null && dados.getPreco() < 0)
            throw new RegistroIncompativelException("O preço não pode ser negativo");
        double preco = dados.getPreco() == null ? 0 : Math.round(dados.getPreco() * 100) / 100.0;
        if (!requisicaoInfo.isAdmin() && Math.abs(preco - p.getPreco()) > 0.004)
            throw new RegistroIncompativelException("O preço de venda só pode ser alterado pelo administrador");
        if (dados.getMeta() != null && (dados.getMeta() < 0 || dados.getMeta() > 999999))
            throw new RegistroIncompativelException("Meta por dia inválida");
        // a meta também é do administrador: sem ele, fica a que estava
        if (dados.getMeta() != null && requisicaoInfo.isAdmin())
            p.setMeta(dados.getMeta());
        String nome = dados.getNome().trim();
        p.setNome(nome.length() > 120 ? nome.substring(0, 120) : nome);
        p.setSku(sku);
        p.setUnidade(unidade);
        p.setPreco(preco);
        p.setFiscal(json.writeValueAsString(fiscal(dados.getFiscal(), sku)));
        p.setEmpresa(empresa);
        return repository.save(p);
    }

    public ProdutoResponse resposta(ProdutoEntity p) {
        ProdutoFiscalRegistro f = fiscal(p);
        List<String> pendencias = new ArrayList<>();
        if (p.getPreco() <= 0)
            pendencias.add("preço de venda");
        if (p.getSku() == null)
            pendencias.add("SKU");
        if (f.getNcm() == null)
            pendencias.add("NCM");
        return new ProdutoResponse(p.getId(), p.getNome(), p.getSku(), p.getUnidade(), p.getPreco(), p.getSaldo(), p.getMeta(), f, pendencias);
    }

    public ProdutoFiscalRegistro fiscal(ProdutoEntity p) {
        try {
            return p.getFiscal() == null ? new ProdutoFiscalRegistro() : json.readValue(p.getFiscal(), ProdutoFiscalRegistro.class);
        } catch (Exception e) {
            return new ProdutoFiscalRegistro();
        }
    }

    // só dígitos nos códigos; o que foi informado precisa ter o tamanho certo (o que falta aparece como pendência)
    private static ProdutoFiscalRegistro fiscal(ProdutoFiscalRegistro informado, String sku) {
        ProdutoFiscalRegistro f = new ProdutoFiscalRegistro();
        ProdutoFiscalRegistro i = informado == null ? f : informado;
        f.setNcm(digitos(i.getNcm()));
        f.setCest(digitos(i.getCest()));
        f.setOrigem(digitos(i.getOrigem()));
        f.setCsosn(digitos(i.getCsosn()));
        f.setCfop(digitos(i.getCfop()));
        f.setPisCst(digitos(i.getPisCst()));
        f.setCofinsCst(digitos(i.getCofinsCst()));
        f.setCclasstrib(digitos(i.getCclasstrib()));
        f.setEan(sku != null && sku.matches("\\d{8}|\\d{12,14}") ? sku : null);
        if (f.getNcm() != null && f.getNcm().length() != 8)
            throw new RegistroIncompativelException("Fiscal: o NCM tem 8 dígitos");
        if (f.getCest() != null && f.getCest().length() != 7)
            throw new RegistroIncompativelException("Fiscal: o CEST tem 7 dígitos");
        if (f.getOrigem() != null && !f.getOrigem().matches("[0-8]"))
            throw new RegistroIncompativelException("Fiscal: a origem vai de 0 a 8");
        if (f.getCsosn() != null && !CSOSN.contains(f.getCsosn()))
            throw new RegistroIncompativelException("Fiscal: CSOSN inválido (102, 103, 300, 400 ou 500)");
        if (f.getCfop() != null && f.getCfop().length() != 4)
            throw new RegistroIncompativelException("Fiscal: o CFOP tem 4 dígitos");
        if (f.getCclasstrib() != null && f.getCclasstrib().length() != 6)
            throw new RegistroIncompativelException("Fiscal: o cClassTrib tem 6 dígitos");
        return f;
    }

    private static String sku(String texto) {
        return vazio(texto) ? null : texto.trim().toUpperCase(Locale.ROOT);
    }

    private static String digitos(String texto) {
        String d = texto == null ? "" : texto.replaceAll("\\D", "");
        return d.isEmpty() ? null : d;
    }

    private static boolean vazio(String texto) {
        return texto == null || texto.isBlank();
    }
}
