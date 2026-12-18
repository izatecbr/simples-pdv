package simplespdv.infra.business;

// usuário logado sem admin numa rota que não tem @Todos (ver AcessoInterceptor)
public class AcessoRestritoException extends BusinessException {
    public AcessoRestritoException() {
        super(BusinessMessage.E197);
    }
}
