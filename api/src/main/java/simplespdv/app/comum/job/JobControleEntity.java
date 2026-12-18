package simplespdv.app.comum.job;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Até onde cada rotina já processou, por empresa (ex.: LOTE_SAIDA = id do último item de venda descontado dos lotes).
 * Assim a rotina pega tudo o que aconteceu desde a última vez, seja um dia ou um mês depois, sem contar nada duas vezes.
 */
@Data
@Entity
@IdClass(JobControleId.class)
@Table(name = "tab_job_controle", schema = "simples")
public class JobControleEntity {
    @Id
    @Column(name = "empresa_id")
    private Integer empresa;
    @Id
    private String job;
    @Column(name = "ultimo_id")
    private long ultimoId;
    @Column(name = "dt_execucao")
    private LocalDateTime execucao;

    public static JobControleEntity novo(Integer empresa, String job) {
        JobControleEntity controle = new JobControleEntity();
        controle.empresa = empresa;
        controle.job = job;
        return controle;
    }
}
