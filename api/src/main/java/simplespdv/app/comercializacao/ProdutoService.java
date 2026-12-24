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

    // id nulo = novo. O saldo não muda por aqui; o preço de venda, só pelo administrador (sem ele, o novo nasce sem preço).
    // Habilitado, só sem pendência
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
        if (dados.getEstoque() != null)
            estoque(p.getEstoque(), dados.getEstoque());
        String nome = dados.getNome().trim();
        p.setNome(nome.length() > 120 ? nome.substring(0, 120) : nome);
        p.setSku(sku);
        p.setUnidade(unidade);
        p.setPreco(preco);
        ProdutoFiscalRegistro fiscal = fiscal(dados.getFiscal(), sku);
        p.getFiscal().setConteudo(json.writeValueAsString(fiscal));
        if (dados.getFiscalHabilitado() != null)
            p.getFiscal().setHabilitado(dados.getFiscalHabilitado());
        if (fiscal.getNcm() == null)
            p.getFiscal().setHabilitado(false);
        p.setEmpresa(empresa);
        if (dados.getHabilitado() != null)
            p.setHabilitado(dados.getHabilitado());
        List<String> pendencias = pendencias(p, fiscal);
        if (p.isHabilitado() && !pendencias.isEmpty())
            throw new RegistroIncompativelException("Para ficar habilitado, falta: " + String.join(", ", pendencias));
        reenviar(p);
        return repository.save(p);
    }

    public record Pendente(Integer produto, String nome, String motivo) {
    }

    public record Habilitacao(int habilitados, List<Pendente> pendentes) {
    }

    // os revisados, de uma vez: o que ainda tem pendência fica como está, com o motivo
    @Transactional
    public Habilitacao habilitar(List<Integer> ids) {
        if (ids == null || ids.isEmpty())
            throw new RegistroIncompativelException("Selecione os produtos");
        int habilitados = 0;
        List<Pendente> pendentes = new ArrayList<>();
        for (Integer id : ids) {
            ProdutoEntity p = buscar(id);
            List<String> pendencias = pendencias(p, fiscal(p));
            if (!pendencias.isEmpty())
                pendentes.add(new Pendente(p.getId(), p.getNome(), String.join(", ", pendencias)));
            else if (!p.isHabilitado()) {
                p.setHabilitado(true);
                reenviar(p);
                repository.save(p);
                habilitados++;
            }
        }
        return new Habilitacao(habilitados, pendentes);
    }

    // a meta é do administrador: sem ele, fica a que estava
    private void estoque(ProdutoEstoque e, ProdutoEstoque informado) {
        for (double v : new double[]{informado.getMinimo(), informado.getMaximo(), informado.getMeta()})
            if (!(v >= 0 && v <= 999999))
                throw new RegistroIncompativelException("Estoque: o mínimo, o máximo e a meta vão de 0 a 999.999");
        if (informado.getMaximo() > 0 && informado.getMaximo() < informado.getMinimo())
            throw new RegistroIncompativelException("Estoque: o máximo é menor que o mínimo");
        e.setMinimo(informado.getMinimo());
        e.setMaximo(informado.getMaximo());
        if (requisicaoInfo.isAdmin())
            e.setMeta(informado.getMeta());
    }

    // o cadastro mudou: vai de novo para o ERP e para a base comercial
    private static void reenviar(ProdutoEntity p) {
        p.setIntegrado(false);
        p.setReplicado(false);
    }

    private static List<String> pendencias(ProdutoEntity p, ProdutoFiscalRegistro f) {
        List<String> pendencias = new ArrayList<>();
        if (p.getPreco() <= 0)
            pendencias.add("preço de venda");
        if (p.getSku() == null)
            pendencias.add("SKU");
        if (f.getNcm() == null)
            pendencias.add("NCM");
        else if (!p.getFiscal().isHabilitado())
            pendencias.add("habilitar o fiscal");
        return pendencias;
    }

    public ProdutoResponse resposta(ProdutoEntity p) {
        ProdutoFiscalRegistro f = fiscal(p);
        return new ProdutoResponse(p.getId(), p.getNome(), p.getSku(), p.getUnidade(), p.getPreco(), p.getEstoque(), f,
                p.getFiscal().isHabilitado(), p.isHabilitado(), pendencias(p, f));
    }

    public ProdutoFiscalRegistro fiscal(ProdutoEntity p) {
        try {
            String conteudo = p.getFiscal().getConteudo();
            return conteudo == null ? new ProdutoFiscalRegistro() : json.readValue(conteudo, ProdutoFiscalRegistro.class);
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
