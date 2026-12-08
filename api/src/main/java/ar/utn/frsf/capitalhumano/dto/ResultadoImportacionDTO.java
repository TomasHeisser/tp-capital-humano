package ar.utn.frsf.capitalhumano.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Estadistica de la importacion de candidatos (CU006) y el detalle de las filas que no se importaron.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ResultadoImportacionDTO {

    private int creados;
    private int actualizados;
    private int eliminados;
    private List<String> filasConError;
}
