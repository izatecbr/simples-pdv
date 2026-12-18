package simplespdv.app.comum;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.time.LocalDate;
import java.time.LocalTime;

@lombok.Data
@Embeddable
public class Data {
    @Column(name = "dt_dia")
    private LocalDate dia;
    @Column(name = "dt_hora")
    private LocalTime hora;
    public static Data of(){
        Data data = new Data();
        data.setDia(LocalDate.now());
        data.setHora(LocalTime.now().withNano(0));
        return data;
    }
}
