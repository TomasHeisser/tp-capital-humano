package ar.utn.frsf.capitalhumano.controlador;

import ar.utn.frsf.capitalhumano.dto.*;
import ar.utn.frsf.capitalhumano.gestor.GestorEvaluaciones;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import ar.utn.frsf.capitalhumano.dto.ErrorDTO;
import org.springdoc.core.annotations.ParameterObject;
import ar.utn.frsf.capitalhumano.configuracion.ConfiguracionSwagger;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = ConfiguracionSwagger.CU025)
@RestController
@RequestMapping("/api/evaluaciones")
public class EvaluacionController {


    private final GestorEvaluaciones gestor;

    public EvaluacionController(GestorEvaluaciones gestor) {
        this.gestor = gestor;
    }

    @Operation(summary = "1) Busca candidatos por apellido, nombre y/o número",
            description = """
                    CU025 pasos 2 y 3. Apellido y nombre "contiene", sin distinguir mayúsculas ni tildes; número exacto. Al menos un filtro
                    (si no, 400). Solo candidatos activos, ordenados por apellido y nombre.""")
    @ApiResponse(responseCode = "200", description = "Correcto")
    @ApiResponse(responseCode = "400", description = "Sin ningún criterio de búsqueda o con un número mal escrito", content = @Content(schema = @Schema(implementation = ErrorDTO.class)))
    @GetMapping("/candidatos")
    public List<CandidatoGestionDTO> buscarCandidatos(@ParameterObject @ModelAttribute FiltroCandidatoDTO f) {
        return gestor.buscarCandidatos(f);
    }

    @Operation(summary = "2) Candidatos que ya tienen un cuestionario activo o en proceso",
            description = """
                    CU025 paso 6: de los ids que se mandan, devuelve los que no se pueden evaluar (lista vacía: se puede seguir).
                    Con [18, 14] devuelve a MARTÍNEZ (en proceso).""")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
                    @ExampleObject(name = "ACOSTA (18)", value = """
                            [18]"""),
                    @ExampleObject(name = "ACOSTA y MARTÍNEZ (6.A)", value = """
                            [18, 14]""")}))
    @PostMapping("/verificacion-activos")
    public List<CandidatoGestionDTO> verificarActivos(@RequestBody List<Long> ids) {
        return gestor.verificarCuestionariosActivos(ids);
    }

    @Operation(summary = "3) Controla que las competencias del puesto sean evaluables",
            description = """
                    CU025 pasos 8 y 9: devuelve las competencias requeridas con su ponderación. Si alguna no tiene ningún factor con al
                    menos 2 preguntas: 422 con la lista (9.A). El puesto 2 (LP-02) da 422 por COMUNICACIÓN.""")
    @Parameter(name = "id", in = ParameterIn.PATH, description = "Id del puesto (1 = DEV-JR-01)", example = "1")
    @ApiResponse(responseCode = "200", description = "Correcto")
    @ApiResponse(responseCode = "404", description = "El puesto no existe", content = @Content(schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "422", description = "Hay competencias no evaluables (9.A)", content = @Content(schema = @Schema(implementation = ErrorDTO.class)))
    @GetMapping("/puestos/{id}/validacion")
    public List<CompetenciaRequeridaDTO> validarPuesto(@PathVariable("id") Long idPuesto) {
        return gestor.validarPuesto(idPuesto);
    }

    @Operation(summary = "4) Genera una clave de ingreso para cada candidato",
            description = """
                    CU025 paso 11: una clave de 8 letras y dígitos por candidato (sin O, 0, I ni 1, para que no se confundan).""")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
                    @ExampleObject(name = "ACOSTA (18)", value = """
                            [18]""")}))
    @PostMapping("/claves")
    public List<CandidatoClaveDTO> generarClaves(@RequestBody List<Long> ids) {
        return gestor.generarClaves(ids);
    }

    @Operation(summary = "5) Registra la evaluación",
            description = """
                    CU025 paso 12: guarda la evaluación con la copia del modelo del puesto y un cuestionario activo por candidato con la
                    clave generada. Vuelve a controlar que ninguno tenga un cuestionario activo o en proceso (422 con M27). Antes de
                    ejecutar, reemplazar la clave del ejemplo por la que devolvió POST /api/evaluaciones/claves (o dejarla, sirve igual).""")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
                    @ExampleObject(name = "ACOSTA para el puesto 1", value = """
                            {"idPuesto":1,"candidatos":[{"idCandidato":18,"apellido":"ACOSTA","nombre":"MARTÍN","tipoDocumento":"DNI","nroDocumento":"33444555","clave":"K7W2P9XR"}]}""")}))
    @ApiResponse(responseCode = "200", description = "Correcto")
    @ApiResponse(responseCode = "422", description = "Algún candidato ya tiene un cuestionario activo o en proceso (M27)", content = @Content(schema = @Schema(implementation = ErrorDTO.class)))
    @PostMapping
    public EvaluacionDTO registrar(@RequestBody NuevaEvaluacionDTO e) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return gestor.registrarEvaluacion(e, username);
    }

    // en el JSON el contenido viaja en base64; la pantalla arma el .xlsx y lo descarga
    @Operation(summary = "6) Excel con los candidatos de la evaluación y sus claves",
            description = """
                    CU025 pasos 14 a 16: devuelve el `ArchivoDTO` (nombre del .xlsx y su contenido en base64). En la pantalla el navegador
                    pregunta dónde guardarlo; desde acá se ve el JSON. Usar el id que devolvió POST /api/evaluaciones (las del seed son 1 a 3).""")
    @Parameter(name = "id", in = ParameterIn.PATH, description = "Id de la evaluación", example = "1")
    @ApiResponse(responseCode = "200", description = "Correcto")
    @ApiResponse(responseCode = "404", description = "La evaluación no existe", content = @Content(schema = @Schema(implementation = ErrorDTO.class)))
    @GetMapping("/{id}/claves")
    public ArchivoDTO exportarClaves(@PathVariable("id") Long idEvaluacion) {
        return gestor.exportarClaves(idEvaluacion);
    }
}
