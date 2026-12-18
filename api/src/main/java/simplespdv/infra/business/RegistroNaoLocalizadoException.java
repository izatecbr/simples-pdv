package simplespdv.infra.business;


public class RegistroNaoLocalizadoException extends BusinessException {
    public RegistroNaoLocalizadoException(String entidade, String campo, Object valor) {
        super(BusinessMessage.E404,entidade,campo, valor.toString());
    }
    public RegistroNaoLocalizadoException(String entidade, Object valor) {
        super(BusinessMessage.E404, entidade, "ID", valor.toString());
    }
    
    public RegistroNaoLocalizadoException() {
        super(BusinessMessage.E404,"entidade", "Parâmetro","Valor informado");
    }

}
