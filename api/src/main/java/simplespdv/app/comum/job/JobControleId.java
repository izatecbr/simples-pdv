package simplespdv.app.comum.job;

import java.io.Serializable;

// chave da tab_job_controle: a empresa e o nome da rotina
public record JobControleId(Integer empresa, String job) implements Serializable {
    public JobControleId() {
        this(null, null);
    }
}
