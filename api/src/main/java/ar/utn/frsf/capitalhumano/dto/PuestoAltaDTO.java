package ar.utn.frsf.capitalhumano.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Datos del alta de un puesto (CU009) con sus caracteristicas: las competencias y la ponderacion minima de cada una.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PuestoAltaDTO {

    private String codigo;
    private String nombre;
    private String descripcion;
    private Long idEmpresa;
    private List<CompetenciaRequeridaDTO> competencias;
}
