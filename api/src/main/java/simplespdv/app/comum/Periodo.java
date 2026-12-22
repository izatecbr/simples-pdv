package simplespdv.app.comum;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Data;
import simplespdv.infra.util.Periodos;

import java.time.LocalDate;

@Data
@Embeddable
public class Periodo {
    @Column(name = "per_numero")
    private int numero;
    @Column(name = "per_legenda")
    private String legenda;
    public static Periodo of(){
        return of(LocalDate.now());
    }
    public static Periodo of(LocalDate data){
        Periodo periodo = new Periodo();
        periodo.setNumero(Periodos.anoMes(data));
        periodo.setLegenda(Periodos.mesAno(data));
        return periodo;
    }
}
