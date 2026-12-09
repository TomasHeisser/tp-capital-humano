package ar.utn.frsf.capitalhumano.dto;

import io.swagger.v3.oas.annotations.Parameter;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Filtros de la busqueda de candidatos (al menos uno).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FiltroCandidatoDTO {

    @Parameter(description = "Apellido (contiene)", example = "acosta")
    private String apellido;
    @Parameter(description = "Nombre (contiene)")
    private String nombre;
    @Parameter(description = "Número de candidato")
    private Long nroCandidato;
}
