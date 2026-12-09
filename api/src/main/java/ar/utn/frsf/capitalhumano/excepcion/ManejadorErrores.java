package ar.utn.frsf.capitalhumano.excepcion;

import ar.utn.frsf.capitalhumano.dto.ErrorDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;
import java.util.NoSuchElementException;

/**
 * Pasa las excepciones a un ErrorDTO con el codigo HTTP que corresponde,
 * asi los controllers no tienen que atrapar nada. El codigo lo pone el @ResponseStatus de cada metodo.
 */
@Slf4j
@RestControllerAdvice
public class ManejadorErrores {

    // el del diagrama: los errores de negocio son 422, salvo los de abajo que tienen su propio codigo
    @ExceptionHandler(NegocioException.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
    public ErrorDTO manejar(NegocioException e) {
        return new ErrorDTO(e.getMessage(), e.getErrores());
    }

    @ExceptionHandler({ValidacionException.class, RespuestasIncompletasException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorDTO validacion(NegocioException e) {
        return manejar(e);
    }

    @ExceptionHandler(PreguntaDuplicadaException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorDTO duplicada(NegocioException e) {
        return manejar(e);
    }

    @ExceptionHandler(ServicioIAException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public ErrorDTO servicioIA(NegocioException e) {
        return manejar(e);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorDTO rutaInexistente(NoResourceFoundException e) {
        return new ErrorDTO("La dirección pedida no existe", List.of());
    }

    // buscarPorId(...).orElseThrow() cuando no existe
    @ExceptionHandler(NoSuchElementException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorDTO noEncontrado(NoSuchElementException e) {
        String mensaje = e.getMessage() == null || e.getMessage().equals("No value present")
                ? "El dato buscado no existe" : e.getMessage();
        return new ErrorDTO(mensaje, List.of());
    }

    // por ejemplo, querer completar un cuestionario que no esta en proceso
    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
    public ErrorDTO estadoInvalido(IllegalStateException e) {
        return new ErrorDTO(e.getMessage(), List.of());
    }

    // BindException: un filtro de busqueda con un numero mal escrito (por ejemplo ?idFactor=abc)
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class, MissingServletRequestPartException.class,
            HttpMediaTypeNotSupportedException.class, BindException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorDTO pedidoMalArmado(Exception e) {
        return new ErrorDTO("Los datos enviados no tienen el formato esperado", List.of());
    }

    // la ruta existe pero no con ese metodo (por ejemplo PUT /api/preguntas/{id}: el id va en el cuerpo)
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    @ResponseStatus(HttpStatus.METHOD_NOT_ALLOWED)
    public ErrorDTO metodoNoPermitido(HttpRequestMethodNotSupportedException e) {
        return new ErrorDTO("La dirección pedida no acepta el método " + e.getMethod(), List.of());
    }

    // CU006: el csv supera lo que acepta el servidor (spring.servlet.multipart.max-file-size)
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorDTO archivoGrande(MaxUploadSizeExceededException e) {
        return new ErrorDTO("No se pudo importar el archivo:", List.of("El archivo supera el tamaño máximo permitido (1 MB)."));
    }

    // CU006: el archivo no llego entero (por ejemplo, la pantalla corto la subida al cancelar y salir).
    // No es un error del sistema: va al log como info, sin toda la traza
    @ExceptionHandler(MultipartException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorDTO subidaIncompleta(MultipartException e) {
        log.info("Se cortó la subida de un archivo: {}", e.getMessage());
        return new ErrorDTO("No se pudo importar el archivo:", List.of("El archivo no llegó completo."));
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ErrorDTO inesperado(Exception e) {
        log.error("Error no esperado", e);
        return new ErrorDTO("Ocurrió un error inesperado. Intente nuevamente", List.of());
    }
}
