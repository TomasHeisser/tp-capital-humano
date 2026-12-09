package ar.utn.frsf.capitalhumano.controlador;

import ar.utn.frsf.capitalhumano.dominio.TipoReporte;
import ar.utn.frsf.capitalhumano.dto.*;
import ar.utn.frsf.capitalhumano.gestor.GestorReportes;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springdoc.core.annotations.ParameterObject;
import ar.utn.frsf.capitalhumano.configuracion.ConfiguracionSwagger;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = ConfiguracionSwagger.CU027)
@RestController
@RequestMapping("/api/reportes")
public class ReporteController {

    private final GestorReportes gestor;

    public ReporteController(GestorReportes gestor) {
        this.gestor = gestor;
    }

    @Operation(summary = "1) Busca puestos con sus estadísticas",
            description = """
                    CU027 y CU028 pasos 2 y 3: puestos con la cantidad de candidatos y de cuestionarios completos. Criterios "contiene",
                    sin distinguir mayúsculas ni tildes; al menos uno (si no, 400).""")
    @ApiResponse(responseCode = "200", description = "Correcto")
    @ApiResponse(responseCode = "400", description = "Sin ningún criterio de búsqueda", content = @Content(schema = @Schema(implementation = ErrorDTO.class)))
    @GetMapping("/puestos")
    public List<PuestoEstadisticaDTO> buscarPuestos(@ParameterObject @ModelAttribute FiltroPuestoDTO f) {
        return gestor.buscarPuestos(f);
    }

    @Operation(summary = "2) Evaluaciones del puesto",
            description = """
                    CU028 paso 5: evaluaciones del puesto con su fecha de creación y cantidad de candidatos. Si no tiene ninguna (puesto 4)
                    devuelve una lista vacía y la pantalla muestra el mensaje de 6.A.""")
    @Parameter(name = "id", in = ParameterIn.PATH, description = "Id del puesto", example = "1")
    @GetMapping("/puestos/{id}/evaluaciones")
    public List<EvaluacionDTO> listarEvaluaciones(@PathVariable("id") Long idPuesto) {
        return gestor.listarEvaluaciones(idPuesto);
    }

    @Operation(summary = "3) Candidatos con el cuestionario completo en el puesto",
            description = """
                    CU027 paso 4: candidatos que completaron el cuestionario del puesto, por fecha de finalización.""")
    @Parameter(name = "id", in = ParameterIn.PATH, description = "Id del puesto", example = "1")
    @GetMapping("/puestos/{id}/evaluados")
    public List<CandidatoEvaluadoDTO> listarEvaluados(@PathVariable("id") Long idPuesto) {
        return gestor.listarEvaluados(idPuesto);
    }

    @Operation(summary = "4) Emite el reporte de orden de mérito o el comparativo",
            description = """
                    CU028 paso 7 (`ORDEN_MERITO`, con idPuesto e idsEvaluaciones) o CU027 paso 7 (`COMPARATIVO`, con idPuesto e
                    idCuestionario). En el orden de mérito del puesto 1 quedan GÓMEZ 8,25 y SÁNCHEZ 7,90; FERNÁNDEZ (5,10) no alcanzó el mínimo.""")
    @Parameter(name = "tipo", in = ParameterIn.PATH, description = "ORDEN_MERITO o COMPARATIVO", example = "ORDEN_MERITO")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
                    @ExampleObject(name = "Orden de mérito del puesto 1 (tipo ORDEN_MERITO)", value = """
                            {"idPuesto":1,"idsEvaluaciones":[1,2],"idCuestionario":null}"""),
                    @ExampleObject(name = "Comparativo de GÓMEZ (poner tipo = COMPARATIVO)", value = """
                            {"idPuesto":1,"idsEvaluaciones":[],"idCuestionario":1}""")}))
    @PostMapping("/{tipo}")
    public ReporteDTO emitir(@PathVariable TipoReporte tipo, @RequestBody CriterioReporteDTO criterio) {
        return gestor.emitirReporte(tipo, criterio);
    }
}
