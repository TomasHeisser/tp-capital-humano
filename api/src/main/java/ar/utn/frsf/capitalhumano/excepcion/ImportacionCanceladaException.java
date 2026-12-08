package ar.utn.frsf.capitalhumano.excepcion;

/**
 * CU006: el consultor cancelo mientras se importaba; se deshace todo lo importado (responde 422).
 */
public class ImportacionCanceladaException extends NegocioException {

    public ImportacionCanceladaException(String mensaje) {
        super(mensaje);
    }
}
