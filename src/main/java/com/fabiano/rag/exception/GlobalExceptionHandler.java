package com.fabiano.rag.exception;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.exception.SdkServiceException;
import software.amazon.awssdk.services.bedrockagent.model.ConflictException;

import java.util.List;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    static final String METRICA_ERROS = "tutor.erros";

    private final MeterRegistry meterRegistry;

    public GlobalExceptionHandler(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<Map<String, String>> erros = ex.getBindingResult().getFieldErrors().stream()
                .map(erro -> Map.of("campo", erro.getField(), "mensagem", String.valueOf(erro.getDefaultMessage())))
                .toList();
        ProblemDetail problema = problema(HttpStatus.BAD_REQUEST, "Dados inválidos",
                "Um ou mais campos da requisição são inválidos.");
        problema.setProperty("erros", erros);
        registrarErro(TipoErro.VALIDACAO);
        return ResponseEntity.badRequest().body(problema);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        registrarErro(TipoErro.CORPO_INVALIDO);
        return ResponseEntity.badRequest().body(problema(HttpStatus.BAD_REQUEST, "Corpo inválido",
                "O corpo da requisição está ausente ou não é um JSON válido."));
    }

    @ExceptionHandler(DocumentoInvalidoException.class)
    public ResponseEntity<ProblemDetail> tratarDocumentoInvalido(DocumentoInvalidoException ex) {
        registrarErro(TipoErro.DOCUMENTO_INVALIDO);
        return resposta(HttpStatus.BAD_REQUEST, "Documento inválido", ex.getMessage());
    }

    @Override
    protected ResponseEntity<Object> handleMaxUploadSizeExceededException(
            MaxUploadSizeExceededException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        registrarErro(TipoErro.ARQUIVO_GRANDE);
        return ResponseEntity.status(413).body(problema(HttpStatus.CONTENT_TOO_LARGE, "Arquivo grande demais",
                "Limite de 50 MB por arquivo e 51 MB por requisição."));
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ProblemDetail> tratarConflito(ConflictException ex) {
        registrarErro(TipoErro.IMPORTACAO_EM_ANDAMENTO);
        return resposta(HttpStatus.CONFLICT, "Importação em andamento",
                "Documento armazenado. Aguarde o término da importação antes de tentar novamente.");
    }

    @ExceptionHandler(SdkServiceException.class)
    public ResponseEntity<ProblemDetail> tratarErroDoProvedorDeIa(SdkServiceException ex) {
        log.warn("Bedrock recusou a requisição: tipo={} status={} requestId={}",
                ex.getClass().getSimpleName(), ex.statusCode(), ex.requestId());

        if (ex.isThrottlingException()) {
            registrarErro(TipoErro.LIMITE_PROVEDOR_IA);
            return resposta(HttpStatus.TOO_MANY_REQUESTS, "Limite do provedor de IA atingido",
                    "Muitas requisições ao modelo. Tente novamente em alguns segundos.");
        }

        registrarErro(TipoErro.FALHA_PROVEDOR_IA);
        return resposta(HttpStatus.BAD_GATEWAY, "Falha no provedor de IA",
                "O provedor de IA não conseguiu processar a requisição.");
    }

    @ExceptionHandler(SdkException.class)
    public ResponseEntity<ProblemDetail> tratarProvedorDeIaInacessivel(SdkException ex) {
        log.error("Falha de comunicação com o provedor tipo={}", ex.getClass().getSimpleName());
        registrarErro(TipoErro.PROVEDOR_IA_INDISPONIVEL);
        return resposta(HttpStatus.SERVICE_UNAVAILABLE, "Provedor de IA indisponível",
                "Não foi possível conectar ao provedor de IA. Tente novamente mais tarde.");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> tratarErroInesperado(Exception ex) {
        log.error("Erro inesperado ao processar a requisição tipo={}", ex.getClass().getSimpleName());
        registrarErro(TipoErro.INESPERADO);
        return resposta(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno",
                "Ocorreu um erro inesperado. Tente novamente mais tarde.");
    }

    private ResponseEntity<ProblemDetail> resposta(HttpStatus status, String titulo, String detalhe) {
        return ResponseEntity.status(status).body(problema(status, titulo, detalhe));
    }

    private ProblemDetail problema(HttpStatus status, String titulo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setTitle(titulo);
        return problema;
    }

    private void registrarErro(TipoErro tipo) {
        Counter.builder(METRICA_ERROS)
                .description("Erros devolvidos pela API do tutor, por tipo")
                .tag("tipo", tipo.getTag())
                .register(meterRegistry)
                .increment();
    }
}
