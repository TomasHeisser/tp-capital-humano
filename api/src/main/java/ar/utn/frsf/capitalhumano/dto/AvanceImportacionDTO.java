package ar.utn.frsf.capitalhumano.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * CU006: cuantas filas del csv se procesaron de cuantas hay (para la barra de avance).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AvanceImportacionDTO {

    private int procesadas;
    private int total;
}
