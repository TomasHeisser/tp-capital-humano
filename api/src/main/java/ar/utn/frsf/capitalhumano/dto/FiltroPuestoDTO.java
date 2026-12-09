package ar.utn.frsf.capitalhumano.dto;

import io.swagger.v3.oas.annotations.Parameter;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Criterios de busqueda de puestos (todos con "contiene").
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FiltroPuestoDTO {

    @Parameter(description = "Código del puesto (contiene)", example = "dev")
    private String codigo;
    @Parameter(description = "Nombre del puesto (contiene)")
    private String nombre;
    @Parameter(description = "Nombre de la empresa (contiene)")
    private String empresa;
}
