package ar.utn.frsf.capitalhumano.dto;

import io.swagger.v3.oas.annotations.Parameter;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Criterios de busqueda de preguntas (todos opcionales, pero tiene que venir al menos uno).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FiltroPreguntaDTO {

    @Parameter(description = "Id de la competencia")
    private Long idCompetencia;
    @Parameter(description = "Id del factor", example = "1")
    private Long idFactor;
    @Parameter(description = "Nombre de la pregunta (contiene)", example = "wbs")
    private String nombre;
}
