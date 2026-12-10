package ar.utn.frsf.capitalhumano.controlador;

import ar.utn.frsf.capitalhumano.dto.FiltroPreguntaDTO;
import ar.utn.frsf.capitalhumano.dto.PreguntaDTO;
import ar.utn.frsf.capitalhumano.dto.PreguntaResumenDTO;
import ar.utn.frsf.capitalhumano.dto.SolicitudIADTO;
import ar.utn.frsf.capitalhumano.gestor.GestorPreguntas;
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

@Tag(name = ConfiguracionSwagger.CU020)
@RestController
@RequestMapping("/api/preguntas")
public class PreguntaController {

    private final GestorPreguntas gestor;

    public PreguntaController(GestorPreguntas gestor) {
        this.gestor = gestor;
    }

    @Operation(summary = "1) Busca preguntas por competencia, factor y/o nombre",
            description = """
                    CU020 pasos 2 y 3. Al menos un criterio (si no, 400 con "Debe ingresar al menos un criterio de búsqueda"). El nombre es
                    "contiene", sin distinguir mayúsculas ni tildes. Ordenadas por competencia, nro de orden del factor y nombre.""")
    @ApiResponse(responseCode = "200", description = "Correcto")
    @ApiResponse(responseCode = "400", description = "Sin ningún criterio de búsqueda o con un número mal escrito", content = @Content(schema = @Schema(implementation = ErrorDTO.class)))
    @GetMapping
    public List<PreguntaResumenDTO> buscar(@ParameterObject @ModelAttribute FiltroPreguntaDTO filtro) {
        return gestor.buscarPreguntas(filtro);
    }

    @Operation(summary = "4) Devuelve una pregunta con la ponderación de cada opción",
            description = """
                    CU022 paso 1: datos de la pregunta para modificarla.""")
    @Parameter(name = "id", in = ParameterIn.PATH, description = "Id de la pregunta", example = "2")
    @ApiResponse(responseCode = "200", description = "Correcto")
    @ApiResponse(responseCode = "404", description = "La pregunta no existe o está dada de baja", content = @Content(schema = @Schema(implementation = ErrorDTO.class)))
    @GetMapping("/{id}")
    public PreguntaDTO obtener(@PathVariable Long id) {
        return gestor.obtenerPregunta(id);
    }

    @Operation(summary = "3) Da de alta una pregunta con sus ponderaciones",
            description = """
                    CU021 pasos 2 a 5. Las ponderaciones van de 0 a 10, una por cada opción del conjunto elegido, y tienen que sumar 10.
                    Datos faltantes, largos de más o ponderaciones inválidas: 400. Nombre o enunciado que ya existen en el factor: 409 (M20).""")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
                    @ExampleObject(name = "Pregunta ALCANCE Y CAMBIOS (verdadero / falso)", value = """
                            {"idCompetencia":1,"idFactor":1,"nombre":"ALCANCE Y CAMBIOS","enunciado":"¿TODO CAMBIO DE ALCANCE DEBE PASAR POR CONTROL DE CAMBIOS?","descripcion":null,"idOpcionRespuesta":1,"ponderaciones":[{"idItem":1,"ponderacion":10},{"idItem":2,"ponderacion":0}]}"""),
                    @ExampleObject(name = "Nombre existente en el factor (M20)", value = """
                            {"idCompetencia":1,"idFactor":1,"nombre":"WBS EN EL ALCANCE","enunciado":"¿TODO CAMBIO DE ALCANCE DEBE PASAR POR CONTROL DE CAMBIOS?","descripcion":null,"idOpcionRespuesta":1,"ponderaciones":[{"idItem":1,"ponderacion":10},{"idItem":2,"ponderacion":0}]}""")}))
    @ApiResponse(responseCode = "200", description = "Correcto")
    @ApiResponse(responseCode = "409", description = "Ya existe una pregunta con ese nombre o enunciado en el factor (M20)", content = @Content(schema = @Schema(implementation = ErrorDTO.class)))
    @PostMapping
    public boolean registrar(@RequestBody PreguntaDTO p) {
        return gestor.registrarPregunta(p);
    }

    // como en el diagrama, el id de la pregunta viene dentro del DTO
    @Operation(summary = "2) Modifica una pregunta",
            description = """
                    CU022 pasos 2 a 5. El `id` va dentro del `PreguntaDTO`; la competencia y el factor no se cambian.
                    Mismos controles que el alta (400 y 409).""")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
                    @ExampleObject(name = "Modificar la pregunta 2", value = """
                            {"id":2,"nombre":"LÍNEA BASE DE REQUERIMIENTOS","enunciado":"¿LA LÍNEA BASE DE REQUERIMIENTOS SE APRUEBA ANTES DE PLANIFICAR?","descripcion":null,"idOpcionRespuesta":1,"ponderaciones":[{"idItem":1,"ponderacion":7.5},{"idItem":2,"ponderacion":2.5}]}""")}))
    @ApiResponse(responseCode = "200", description = "Correcto")
    @ApiResponse(responseCode = "404", description = "La pregunta no existe o está dada de baja", content = @Content(schema = @Schema(implementation = ErrorDTO.class)))
    @ApiResponse(responseCode = "409", description = "Ya existe una pregunta con ese nombre o enunciado en el factor (M20)", content = @Content(schema = @Schema(implementation = ErrorDTO.class)))
    @PutMapping
    public boolean modificar(@RequestBody PreguntaDTO p) {
        return gestor.modificarPregunta(p);
    }

    @Operation(summary = "5) Baja lógica de una pregunta",
            description = """
                    CU023 pasos 2 a 4: marca la fecha de baja y deja el registro de auditoría con el consultor del token.""")
    @Parameter(name = "id", in = ParameterIn.PATH, description = "Id de la pregunta", example = "3")
    @ApiResponse(responseCode = "200", description = "Correcto")
    @ApiResponse(responseCode = "404", description = "La pregunta no existe o ya está dada de baja", content = @Content(schema = @Schema(implementation = ErrorDTO.class)))
    @DeleteMapping("/{id}")
    public boolean darDeBaja(@PathVariable Long id) {
        String username = usuarioAutenticado();
        return gestor.darDeBajaPregunta(id, username);
    }

    @Operation(summary = "6) Propone una pregunta con el asistente de IA",
            description = """
                    CU033. Devuelve una pregunta propuesta para la competencia y el factor (no la guarda: se revisa y se da de alta con
                    POST /api/preguntas). Con `IA_PROVEEDOR=simulado` o sin clave de Gemini responde el asistente simulado.
                    Si Gemini no responde: 503 con M24.""")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
                    @ExampleObject(name = "GESTIÓN DEL TIEMPO", value = """
                            {"idCompetencia":1,"idFactor":2}""")}))
    @ApiResponse(responseCode = "200", description = "Correcto")
    @ApiResponse(responseCode = "503", description = "No se pudo comunicar con el servicio de IA (M24)", content = @Content(schema = @Schema(implementation = ErrorDTO.class)))
    @PostMapping("/ia")
    public PreguntaDTO generarConIA(@RequestBody SolicitudIADTO s) {
        return gestor.generarPreguntaIA(s);
    }

    // el filtro del JWT deja el username del consultor como nombre de la autenticacion
    private String usuarioAutenticado() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }
}
