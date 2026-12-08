package com.ursia.tavalendo.exception;

import com.ursia.tavalendo.core.base.RespostaApi;
import com.ursia.tavalendo.exception.custom.AssinaturaSuspensaException;
import com.ursia.tavalendo.exception.custom.RecursoNaoEncontradoException;
import com.ursia.tavalendo.exception.custom.RegraNegocioException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.HashMap;
import java.util.Map;

/**
 * Interceptador global de exceções da API.
 * Trata erros de negócio, validação, autenticação, autorização e falhas inesperadas,
 * convertendo-os em respostas padronizadas RespostaApi com status HTTP corretos.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ResponseEntity<RespostaApi<Void>> tratarRecursoNaoEncontrado(
            RecursoNaoEncontradoException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(RespostaApi.erro(ex.getMessage(), HttpStatus.NOT_FOUND));
    }

    @ExceptionHandler(AssinaturaSuspensaException.class)
    public ResponseEntity<RespostaApi<Void>> tratarAssinaturaSuspensa(AssinaturaSuspensaException ex) {
        return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED)
                .body(RespostaApi.erro(ex.getMessage(), HttpStatus.PAYMENT_REQUIRED));
    }

    @ExceptionHandler(RegraNegocioException.class)
    public ResponseEntity<RespostaApi<Void>> tratarRegraNegocio(RegraNegocioException ex) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(RespostaApi.erro(ex.getMessage(), HttpStatus.UNPROCESSABLE_ENTITY));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<RespostaApi<Map<String, String>>> tratarValidacao(
            MethodArgumentNotValidException ex) {
        Map<String, String> erros = new HashMap<>();
        for (FieldError erro : ex.getBindingResult().getFieldErrors()) {
            erros.put(erro.getField(), erro.getDefaultMessage());
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(RespostaApi.erro(erros, "Erro de validação nos campos informados.",
                        HttpStatus.BAD_REQUEST));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<RespostaApi<Void>> tratarMensagemIlegivel(
            HttpMessageNotReadableException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(RespostaApi.erro("Requisição malformada. Verifique o corpo enviado.",
                        HttpStatus.BAD_REQUEST));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<RespostaApi<Void>> tratarRotaNaoEncontrada(
            NoResourceFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(RespostaApi.erro("Rota não encontrada.", HttpStatus.NOT_FOUND));
    }

    // deixa o Spring Security tratar — vira 401 pelo AuthenticationEntryPoint
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<RespostaApi<Void>> tratarAutenticacao(AuthenticationException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(RespostaApi.erro("Não autenticado.", HttpStatus.UNAUTHORIZED));
    }

    // deixa o Spring Security tratar — vira 403 pelo AccessDeniedHandler
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<RespostaApi<Void>> tratarAcessoNegado(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(RespostaApi.erro("Acesso negado.", HttpStatus.FORBIDDEN));
    }

    @ExceptionHandler(org.springframework.orm.ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<RespostaApi<Void>> tratarConflitoConcorrencia(
            org.springframework.orm.ObjectOptimisticLockingFailureException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(RespostaApi.erro("O registro foi alterado por outra operação. Recarregue e tente novamente.",
                        HttpStatus.CONFLICT));
    }

    // ---- Requisições malformadas: antes caíam no handler genérico e viravam 500 ----

    /** Ex.: {@code ?situacao=XYZ} ou {@code /produtos/abc}. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<RespostaApi<Void>> tratarTipoInvalido(MethodArgumentTypeMismatchException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(RespostaApi.erro("Valor inválido para o parâmetro '" + ex.getName() + "'.",
                        HttpStatus.BAD_REQUEST));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<RespostaApi<Void>> tratarParametroAusente(MissingServletRequestParameterException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(RespostaApi.erro("Parâmetro obrigatório ausente: " + ex.getParameterName() + ".",
                        HttpStatus.BAD_REQUEST));
    }

    /** Ex.: importação sem o campo {@code arquivo}. */
    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<RespostaApi<Void>> tratarParteAusente(MissingServletRequestPartException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(RespostaApi.erro("Parte obrigatória ausente: " + ex.getRequestPartName() + ".",
                        HttpStatus.BAD_REQUEST));
    }

    /** Ex.: {@code ?sort=campoInexistente} nas buscas paginadas. */
    @ExceptionHandler(PropertyReferenceException.class)
    public ResponseEntity<RespostaApi<Void>> tratarOrdenacaoInvalida(PropertyReferenceException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(RespostaApi.erro("Campo de ordenação inválido: " + ex.getPropertyName() + ".",
                        HttpStatus.BAD_REQUEST));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<RespostaApi<Void>> tratarArquivoGrande(MaxUploadSizeExceededException ex) {
        return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE)
                .body(RespostaApi.erro("O arquivo excede o tamanho máximo permitido (1 MB).",
                        HttpStatus.CONTENT_TOO_LARGE));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<RespostaApi<Void>> tratarMetodoNaoSuportado(HttpRequestMethodNotSupportedException ex) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .body(RespostaApi.erro("Método " + ex.getMethod() + " não suportado nesta rota.",
                        HttpStatus.METHOD_NOT_ALLOWED));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<RespostaApi<Void>> tratarTipoConteudoNaoSuportado(HttpMediaTypeNotSupportedException ex) {
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .body(RespostaApi.erro("Tipo de conteúdo não suportado.", HttpStatus.UNSUPPORTED_MEDIA_TYPE));
    }

    /**
     * Violação de restrição do banco (ex.: dois cadastros simultâneos com o mesmo e-mail, que passam
     * pela checagem prévia do service). Não expõe o detalhe do banco ao cliente.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<RespostaApi<Void>> tratarIntegridade(DataIntegrityViolationException ex) {
        log.warn("Violação de integridade: {}", ex.getMostSpecificCause().getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(RespostaApi.erro("O registro conflita com outro já existente. Verifique os dados e tente novamente.",
                        HttpStatus.CONFLICT));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<RespostaApi<Void>> tratarErroGenerico(Exception ex) {
        log.error("Erro interno não tratado: {}", ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(RespostaApi.erro("Ocorreu um erro interno no servidor.",
                        HttpStatus.INTERNAL_SERVER_ERROR));
    }
}