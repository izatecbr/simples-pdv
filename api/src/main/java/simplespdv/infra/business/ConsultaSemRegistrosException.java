package simplespdv.infra.business;

import static simplespdv.infra.business.BusinessMessage.E204;

public class ConsultaSemRegistrosException extends BusinessException {
    public ConsultaSemRegistrosException() {
        super(E204);
    }
}
