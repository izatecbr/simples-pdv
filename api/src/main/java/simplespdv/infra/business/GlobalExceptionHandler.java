package simplespdv.infra.business;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cglib.proxy.UndeclaredThrowableException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import simplespdv.infra.response.Response;
import simplespdv.infra.response.ResponseFactory;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    // ResponseEntityExceptionHandler já trata MaxUploadSizeExceededException via
    // handleException(Exception, WebRequest) — por isso é esse método protegido que se
    // sobrescreve, e não um novo @ExceptionHandler (que ficaria ambíguo com o herdado e
    // impede até a aplicação de subir).
    @Override
    protected ResponseEntity<Object> handleMaxUploadSizeExceededException(
            MaxUploadSizeExceededException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Response error = ResponseFactory.error(Integer.valueOf(HttpStatus.PAYLOAD_TOO_LARGE.value()),
                "Arquivo excede o tamanho máximo permitido", "Envie um arquivo menor");
        HttpHeaders jsonHeaders = new HttpHeaders();
        jsonHeaders.setContentType(MediaType.APPLICATION_JSON);
        return handleExceptionInternal(e, error, jsonHeaders, HttpStatus.PAYLOAD_TOO_LARGE, request);
    }

    @ExceptionHandler(Exception.class)
    private ResponseEntity<Object> handleGeneral(Exception e, WebRequest request) {
        String message = "";
        if (e.getClass().isAssignableFrom(UndeclaredThrowableException.class)) {
            UndeclaredThrowableException exception = (UndeclaredThrowableException) e;
            Class<? extends Throwable> exceptionClass = exception.getUndeclaredThrowable().getClass();
            return handleBusinessException((BusinessException) exception.getUndeclaredThrowable(), request);
        } else {
            // erro não previsto: o detalhe vai para o log (a resposta não expõe a causa)
            log.error("Erro não tratado em {}", request.getDescription(false), e);
            BusinessMessage be = BusinessMessage.E501;
            Response error = ResponseFactory.error(Integer.valueOf(HttpStatus.INTERNAL_SERVER_ERROR.value()), be.getMessage().concat(message), be.getSuggestion());
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            return handleExceptionInternal(e, error, headers, HttpStatus.INTERNAL_SERVER_ERROR, request);
        }

    }
    @ExceptionHandler({BusinessException.class})
    private ResponseEntity<Object> handleBusinessException(BusinessException be, WebRequest request) {
        Response error = ResponseFactory.error(be.getErrorCode(), be.getMessage(), be.getSuggestion());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity response = handleExceptionInternal(be, error, headers, HttpStatus.resolve(be.getHttpStatus()), request);
        return response;
    }
}
