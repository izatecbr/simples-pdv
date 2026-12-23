package simplespdv.app.tef;

import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import simplespdv.app.comum.Data;
import simplespdv.infra.business.RegistroIncompativelException;
import simplespdv.infra.business.RegistroNaoLocalizadoException;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * As operações da maquininha. Uma por vez, todas na mesma fila; quem pediu acompanha pela situação (GET /tef/{id}).
 * O dinheiro nunca fica sem dono: a aprovada só é confirmada (CNF) depois da venda gravada. Sem venda (recusada, a tela fechou,
 * faltou energia), é desfeita (NCN): na hora, ao ligar o sistema ou, no máximo, dois minutos depois.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TefService {
    private static final Set<String> MEIOS = Set.of("PIX", "DEBITO", "CREDITO");
    private static final int ESPERA_VENDA = 2; // minutos
    // 4 (fixo) + 8 (vias do cliente e da loja separadas) + 128 (NSU longo, o do Pix)
    private static final String CAPACIDADES = "140";

    private final TefRepository repository;
    private final PayGo paygo;
    private final AtomicBoolean ocupado = new AtomicBoolean();
    private final ScheduledExecutorService fila = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "tef");
        t.setDaemon(true);
        return t;
    });

    // o que a tela de pagamento precisa saber
    public record Situacao(Integer id, String status, String mensagem) {
    }

    public record AvulsaRequest(String meio, Double valor, Integer parcelas, String rede, Boolean segurar) {
    }

    public record Painel(boolean ligado, boolean instalado, List<TefEntity> operacoes) {
    }

    public boolean ligado() {
        return paygo.ligado();
    }

    // ─── os pedidos ─────────────────────────────────────────────────────────────────────────────────────────────

    // o pagamento de uma venda do autoatendimento. Desligada: SIMULADO, a tela aprova sozinha
    public Situacao pagar(String meio, Double valor) {
        if (!paygo.ligado())
            return new Situacao(null, "SIMULADO", null);
        return situacao(iniciar(cobranca(meio, valor, 1, null, false), false));
    }

    // sem venda, pela tela Maquininha: confirma sozinha, a não ser que peçam para segurar
    public TefEntity avulsa(AvulsaRequest d) {
        int parcelas = d.parcelas() == null ? 1 : d.parcelas();
        if (parcelas < 1 || parcelas > 99 || (parcelas > 1 && !"CREDITO".equals(d.meio())))
            throw new RegistroIncompativelException("Parcelas: de 1 a 99, só no crédito");
        return iniciar(cobranca(d.meio(), d.valor(), parcelas, d.rede(), true), Boolean.TRUE.equals(d.segurar()));
    }

    public TefEntity cancelar(Integer id) {
        TefEntity o = buscar(id);
        if (!o.isAvulsa() || !"CRT".equals(o.getTipo()))
            throw new RegistroIncompativelException("Só cobrança avulsa é cancelada aqui: a de uma venda depende do estorno da venda");
        if (!"CF".equals(o.getStatus()))
            throw new RegistroIncompativelException("Só uma cobrança confirmada pode ser cancelada");
        TefEntity c = nova("CNC", o.getValor());
        c.setOriginal(o.getId());
        c.setMeio(o.getMeio());
        c.setRede(o.getRede());
        c.setAvulsa(true);
        return iniciar(c, false);
    }

    // o menu do PayGo: teste de comunicação, relatórios, reimpressão
    public TefEntity administrativa() {
        TefEntity a = nova("ADM", 0);
        a.setAvulsa(true);
        return iniciar(a, false);
    }

    // a que ficou segurada
    public TefEntity decidir(Integer id, boolean confirmar) {
        TefEntity o = buscar(id);
        if (!o.isAvulsa() || repository.mudar(id, "AP", confirmar ? "VD" : "DE") == 0)
            throw new RegistroIncompativelException("Esta operação não está esperando decisão");
        resolverDepois();
        return buscar(id);
    }

    public Situacao situacao(Integer id) {
        return situacao(buscar(id));
    }

    public Painel painel() {
        return new Painel(paygo.ligado(), paygo.instalado(), repository.findAllByOrderByIdDesc(Limit.of(200)));
    }

    // ─── a venda ────────────────────────────────────────────────────────────────────────────────────────────────

    // dentro da transação da venda: gravou junto, vai ser confirmada; a venda falhou, volta a esperar
    public void usar(Integer id, String meio, double valor) {
        if (id == null || repository.usar(id, meio, valor) == 0)
            throw new RegistroIncompativelException("O pagamento não foi aprovado na maquininha: pague de novo");
    }

    // a venda não foi gravada: devolve o dinheiro. A que já é de uma venda não muda
    public void abandonar(Collection<Integer> ids) {
        ids.stream().filter(Objects::nonNull).filter(id -> repository.findById(id).filter(o -> !o.isAvulsa()).isPresent())
                .forEach(id -> repository.mudar(id, "AP", "DE"));
    }

    // confirma ou desfaz o que estiver faltando, sem prender quem chamou
    public void resolverDepois() {
        if (paygo.ligado())
            fila.execute(() -> protegido(() -> resolver(null)));
    }

    // ─── ligar e desligar ───────────────────────────────────────────────────────────────────────────────────────

    @EventListener(ApplicationReadyEvent.class)
    public void iniciar() {
        if (!paygo.ligado())
            return;
        // o que ficou aprovado sem venda quando o sistema parou
        fila.execute(() -> protegido(() -> {
            repository.findByStatusInOrderById(List.of("AP")).forEach(o -> repository.mudar(o.getId(), "AP", "DE"));
            resolver(null);
        }));
        fila.scheduleWithFixedDelay(() -> protegido(() -> resolver(null)), 30, 30, TimeUnit.SECONDS);
    }

    @PreDestroy
    public void parar() {
        fila.shutdownNow();
    }

    // ─── a fila ─────────────────────────────────────────────────────────────────────────────────────────────────

    private interface Passo {
        void executar() throws IOException, InterruptedException;
    }

    private void protegido(Passo passo) {
        try {
            passo.executar();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            // fica gravado como estava: a próxima passada tenta de novo
            log.error("TEF: falha na conversa com o PayGo", e);
        }
    }

    private TefEntity iniciar(TefEntity o, boolean segurar) {
        if (!paygo.ligado())
            throw new RegistroIncompativelException("A maquininha está desligada: informe TEF_REGISTRO em dados\\tef.txt e reinicie");
        if (!ocupado.compareAndSet(false, true))
            throw new RegistroIncompativelException("A maquininha está em uso: termine a operação que está nela");
        try {
            // só números e nunca repetido, nem se o banco for refeito: os segundos do relógio
            o.setNumero(Math.max(System.currentTimeMillis() / 1000, repository.ultimoNumero() + 1));
            TefEntity salva = repository.saveAndFlush(o);
            fila.execute(() -> {
                try {
                    protegido(() -> executar(salva.getId(), segurar));
                } finally {
                    ocupado.set(false);
                }
            });
            return salva;
        } catch (RuntimeException e) {
            ocupado.set(false);
            throw e;
        }
    }

    private void executar(Integer id, boolean segurar) throws IOException, InterruptedException {
        TefEntity o = buscar(id);
        try {
            if (!resolver(id)) {
                negar(o, "O PayGo não respondeu: confira se ele está aberto");
                return;
            }
            if (!paygo.enviar(o.getTipo(), o.getNumero(), campos(o))) {
                negar(o, paygo.instalado() ? "O PayGo não respondeu: confira se ele está aberto" : "O PayGo não está instalado neste computador");
                return;
            }
        } catch (IOException e) {
            log.error("TEF {}: não foi possível falar com o PayGo", o.getNumero(), e);
            negar(o, "Não foi possível falar com o PayGo: chame um atendente");
            return;
        }
        log.info("TEF {}: {} de {} no PayGo", o.getNumero(), o.getTipo(), o.getValor());
        // sem prazo, como manda a documentação: o cliente está com o cartão na mão
        while (true) {
            Optional<Map<String, String>> r = paygo.resposta();
            if (r.isPresent()) {
                if (String.valueOf(o.getNumero()).equals(r.get().get("001-000")))
                    break;
                perdida(r.get());
            }
            Thread.sleep(300);
        }
        receber(o, paygo.resposta().orElseThrow());
        if ("AP".equals(o.getStatus()) && (!"CRT".equals(o.getTipo()) || (o.isAvulsa() && !segurar)))
            repository.mudar(id, "AP", "VD");
        paygo.concluir();
        resolver(null);
    }

    // grava o resultado antes de apagar o arquivo
    private void receber(TefEntity o, Map<String, String> r) {
        boolean aprovada = "0".equals(r.get("009-000"));
        o.setResposta(LocalDateTime.now());
        o.setMensagem(corta(r.get("030-000"), 200));
        o.setStatus(aprovada ? "AP" : "NG");
        if (aprovada) {
            String espera = r.get("729-000");
            o.setConfirmar(espera == null ? !"0".equals(r.getOrDefault("028-000", "0")) : "2".equals(espera));
            o.setControle(corta(r.get("027-000"), 30));
            o.setNsu(corta(r.get("012-000"), 40));
            o.setAutorizacao(corta(r.get("013-000"), 10));
            o.setComprovanteDia(corta(r.get("022-000"), 8));
            o.setComprovanteHora(corta(r.get("023-000"), 6));
            if (r.get("010-000") != null)
                o.setRede(corta(r.get("010-000"), 20));
            o.setCartao(corta(r.getOrDefault("748-000", r.get("040-000")), 50));
            String unica = via(r, "029-");
            o.setViaCliente(Optional.ofNullable(via(r, "713-")).orElse(unica));
            o.setViaLoja(Optional.ofNullable(via(r, "715-")).orElse(unica));
            // não pedimos desconto nem troco: o valor tem que ser o da venda
            if ("CRT".equals(o.getTipo()) && r.get("003-000") != null && Long.parseLong(r.get("003-000")) != Math.round(o.getValor() * 100)) {
                o.setStatus("DE");
                o.setMensagem("A maquininha aprovou outro valor: pagamento desfeito");
            }
        }
        repository.saveAndFlush(o);
        log.info("TEF {}: {} ({})", o.getNumero(), o.getStatus(), o.getMensagem());
    }

    /**
     * Fecha o que ficou aberto: respostas esquecidas na pasta, aprovadas sem venda, confirmações e desfazimentos por enviar.
     * atual = a operação que vai começar (tudo antes dela precisa estar fechado). false = o PayGo não respondeu
     */
    private boolean resolver(Integer atual) throws IOException, InterruptedException {
        Optional<Map<String, String>> r = paygo.resposta();
        if (r.isPresent())
            perdida(r.get());
        for (TefEntity o : repository.findByStatusInOrderById(List.of("EN", "AP"))) {
            if (o.getId().equals(atual))
                continue;
            if ("EN".equals(o.getStatus())) {
                if (atual != null)
                    negar(o, "Interrompida: sem resposta do PayGo");
            } else if (atual != null || (!o.isAvulsa() && o.getResposta().isBefore(LocalDateTime.now().minusMinutes(ESPERA_VENDA))))
                repository.mudar(o.getId(), "AP", "DE");
        }
        for (TefEntity o : repository.findByStatusInOrderById(List.of("VD", "DE"))) {
            boolean confirma = "VD".equals(o.getStatus());
            if (o.isConfirmar() && !paygo.enviar(confirma ? "CNF" : "NCN", o.getNumero(), Map.of("027-000", Objects.toString(o.getControle(), ""))))
                return false;
            if (!confirma && !o.isConfirmar()) {
                // a rede não deixa desfazer esta: ficou cobrada
                o.setStatus("CF");
                o.setMensagem("Cobrada sem venda, e a rede não deixa desfazer: cancele no menu administrativo");
                repository.saveAndFlush(o);
                log.error("TEF {}: cobrada sem venda, precisa de cancelamento", o.getNumero());
                continue;
            }
            repository.mudar(o.getId(), o.getStatus(), confirma ? "CF" : "DF");
            if (confirma && o.getOriginal() != null)
                repository.mudar(o.getOriginal(), "CF", "CA");
            log.info("TEF {}: {}", o.getNumero(), confirma ? "confirmada" : "desfeita");
        }
        return true;
    }

    // resposta que ninguém está esperando (o sistema parou no meio): aprovada, é desfeita, porque não há venda
    private void perdida(Map<String, String> r) throws IOException, InterruptedException {
        String numero = Objects.toString(r.get("001-000"), "");
        TefEntity o = numero.matches("\\d{1,18}") ? repository.findByNumero(Long.parseLong(numero)).orElse(null) : null;
        log.warn("TEF {}: resposta esquecida na pasta do PayGo", numero);
        if (o != null && Set.of("EN", "NG").contains(o.getStatus())) {
            receber(o, r);
            repository.mudar(o.getId(), "AP", "DE");
        } else if (o == null && "0".equals(r.get("009-000")) && "2".equals(r.get("729-000")) && numero.matches("\\d{1,18}")) {
            // o banco foi trocado e não a conhece: sem venda também
            paygo.concluir();
            paygo.enviar("NCN", Long.parseLong(numero), Map.of("027-000", Objects.toString(r.get("027-000"), "")));
            return;
        }
        paygo.concluir();
    }

    private void negar(TefEntity o, String mensagem) {
        o.setStatus("NG");
        o.setMensagem(mensagem);
        repository.saveAndFlush(o);
        log.warn("TEF {}: {}", o.getNumero(), mensagem);
    }

    // ─── os campos do pedido ────────────────────────────────────────────────────────────────────────────────────

    private Map<String, String> campos(TefEntity o) {
        Map<String, String> c = new LinkedHashMap<>();
        if (!"ADM".equals(o.getTipo())) {
            c.put("003-000", String.valueOf(Math.round(o.getValor() * 100)));
            c.put("004-000", "0");
            c.put("010-000", o.getRede());
        }
        if ("CNC".equals(o.getTipo())) {
            TefEntity venda = buscar(o.getOriginal());
            c.put("012-000", venda.getNsu());
            c.put("013-000", venda.getAutorizacao());
            c.put("022-000", venda.getComprovanteDia());
            c.put("023-000", venda.getComprovanteHora());
        }
        c.put("706-000", CAPACIDADES);
        c.put("716-000", "IZATEC");
        if ("CRT".equals(o.getTipo())) {
            if (o.getParcelas() > 1)
                c.put("018-000", String.valueOf(o.getParcelas()));
            switch (o.getMeio()) {
                case "CREDITO" -> {
                    c.put("731-000", "1");
                    c.put("732-000", o.getParcelas() > 1 ? "3" : "1"); // 3 = parcelado pela loja
                    c.put("749-000", "1");
                }
                case "DEBITO" -> {
                    c.put("731-000", "2");
                    c.put("749-000", "1");
                }
                default -> {
                    c.put("749-000", "8"); // carteira digital
                    c.put("750-000", "4"); // QR Code dinâmico
                }
            }
        }
        c.put("735-000", "SIMPLES PDV");
        c.put("736-000", "1.0");
        return c;
    }

    private TefEntity cobranca(String meio, Double valor, int parcelas, String rede, boolean avulsa) {
        if (meio == null || !MEIOS.contains(meio))
            throw new RegistroIncompativelException("A maquininha aceita Pix, débito e crédito");
        if (valor == null || Math.round(valor * 100) <= 0 || valor > 999999.99)
            throw new RegistroIncompativelException("Valor inválido");
        TefEntity o = nova("CRT", Math.round(valor * 100) / 100.0);
        o.setMeio(meio);
        o.setParcelas(parcelas);
        o.setRede(rede == null || rede.isBlank() ? null : corta(rede.trim(), 8));
        o.setAvulsa(avulsa);
        return o;
    }

    private static TefEntity nova(String tipo, double valor) {
        TefEntity o = new TefEntity();
        o.setTipo(tipo);
        o.setStatus("EN");
        o.setValor(valor);
        o.setData(Data.of());
        return o;
    }

    private TefEntity buscar(Integer id) {
        return repository.findById(id == null ? 0 : id).orElseThrow(() -> new RegistroNaoLocalizadoException("Operação", id));
    }

    private static Situacao situacao(TefEntity o) {
        return new Situacao(o.getId(), o.getStatus(), o.getMensagem());
    }

    // as linhas do comprovante vêm entre aspas; os espaços da frente centralizam
    private static String via(Map<String, String> r, String campo) {
        List<String> linhas = r.entrySet().stream().filter(e -> e.getKey().startsWith(campo) && !e.getKey().endsWith("-000"))
                .map(e -> e.getValue().replaceAll("^\"|\"$", "")).toList();
        return linhas.isEmpty() ? null : corta(String.join("\n", linhas), 8000);
    }

    private static String corta(String t, int tamanho) {
        return t == null || t.length() <= tamanho ? t : t.substring(0, tamanho);
    }
}
