package simplespdv.infra.business;


import static simplespdv.infra.business.BusinessMessage.E199;

public class ConsultaException extends BusinessException{
    public ConsultaException(String sufixo){
        super(E199,sufixo);
    }
}
