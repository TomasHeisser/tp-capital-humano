package ar.utn.frsf.capitalhumano.controlador;

import ar.utn.frsf.capitalhumano.dto.CompetenciaDTO;
import ar.utn.frsf.capitalhumano.dto.FactorDTO;
import ar.utn.frsf.capitalhumano.gestor.GestorCompetencias;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import ar.utn.frsf.capitalhumano.dto.ErrorDTO;
import ar.utn.frsf.capitalhumano.configuracion.ConfiguracionSwagger;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = ConfiguracionSwagger.CU012)
@RestController
@RequestMapping("/api")
public class CompetenciaController {

    private final GestorCompetencias gestor;

    public CompetenciaController(GestorCompetencias gestor) {
        this.gestor = gestor;
    }

    // si viene ?nombre= entra por aca (CU012); sin el parametro va a listarCompetencias.
    // En Swagger los dos son un solo GET: se documenta este y el otro queda oculto
    @Operation(summary = "1) Busca competencias por nombre",
            description = """
                    CU012 pasos 2 y 3. Nombre "contiene", sin distinguir mayúsculas ni tildes; sin nombre lista todas las activas
                    (alternativo 3). Ordenadas por nombre. Sin el parámetro es el mismo GET que usan los combos de CU009, CU017, CU020 y CU021.""")
    @Parameter(name = "nombre", in = ParameterIn.QUERY, description = "Nombre de la competencia (contiene); vacío lista todas", example = "gestion")
    @GetMapping(value = "/competencias", params = "nombre")
    public List<CompetenciaDTO> buscarCompetencias(@RequestParam(required = false) String nombre) {
        return gestor.buscarCompetencias(nombre);
    }

    @Operation(hidden = true)
    @GetMapping("/competencias")
    public List<CompetenciaDTO> listarCompetencias() {
        return gestor.listarCompetencias();
    }

    @Operation(summary = "2) Da de alta una competencia",
            description = """
                    CU013 pasos 2 a 5. Código, nombre y descripción obligatorios. Código o nombre que ya existen (sin distinguir
                    mayúsculas ni tildes): 400 con el aviso de 2.B.""")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
                    @ExampleObject(name = "Competencia NEGOCIACIÓN", value = """
                            {"codigo":"COMP-NEG","nombre":"NEGOCIACIÓN","descripcion":"CAPACIDAD PARA LLEGAR A ACUERDOS."}"""),
                    @ExampleObject(name = "Nombre existente (2.B)", value = """
                            {"codigo":"COMP-OTRA","nombre":"LEALTAD","descripcion":"D"}""")}))
    @PostMapping("/competencias")
    public boolean registrarCompetencia(@RequestBody CompetenciaDTO c) {
        return gestor.registrarCompetencia(c);
    }

    @Operation(summary = "5) Busca factores por nombre de competencia y/o de factor",
            description = """
                    CU016 pasos 2 y 3. Los dos criterios son "contiene", sin distinguir mayúsculas ni tildes; sin ninguno lista todos.
                    Ordenados por nombre de factor.""")
    @Parameter(name = "competencia", in = ParameterIn.QUERY, description = "Nombre de la competencia (contiene)", example = "proyectos")
    @Parameter(name = "nombre", in = ParameterIn.QUERY, description = "Nombre del factor (contiene)", example = "")
    @GetMapping("/factores")
    public List<FactorDTO> buscarFactores(@RequestParam(value = "competencia", required = false) String nombreComp,
                                          @RequestParam(value = "nombre", required = false) String nombreFactor) {
        return gestor.buscarFactores(nombreComp, nombreFactor);
    }

    @Operation(summary = "3) Lista los factores activos de una competencia",
            description = """
                    Factores de la competencia ordenados por nro de orden (combo de factores de CU020 y CU021, grilla de CU017). Si la competencia no existe, lista vacía.""")
    @Parameter(name = "id", in = ParameterIn.PATH, description = "Id de la competencia (1 = GESTIÓN DE PROYECTOS)", example = "1")
    @GetMapping("/competencias/{id}/factores")
    public List<FactorDTO> listarFactores(@PathVariable("id") Long idCompetencia) {
        return gestor.listarFactores(idCompetencia);
    }

    @Operation(summary = "4) Números de orden libres para un factor nuevo",
            description = """
                    CU017 paso 1: los números de 1 a 10 que no usa ningún factor de la competencia (incluidos los dados de baja), más el
                    siguiente al mayor usado.""")
    @Parameter(name = "id", in = ParameterIn.PATH, description = "Id de la competencia", example = "1")
    @ApiResponse(responseCode = "200", description = "Correcto")
    @ApiResponse(responseCode = "404", description = "La competencia no existe", content = @Content(schema = @Schema(implementation = ErrorDTO.class)))
    @GetMapping("/competencias/{id}/ordenes-disponibles")
    public List<Integer> ordenesDisponibles(@PathVariable("id") Long idCompetencia) {
        return gestor.obtenerOrdenesDisponibles(idCompetencia);
    }

    @Operation(summary = "6) Da de alta un factor",
            description = """
                    CU017 pasos 2 a 5. Código, nombre, descripción, competencia y nro de orden libre. Código repetido, nombre repetido en la
                    misma competencia o nro de orden ocupado: 400 con el aviso que corresponde (2.B y 2.C).""")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
                    @ExampleObject(name = "Factor GESTIÓN DE RIESGOS", value = """
                            {"codigo":"FAC-GP-RIE","nombre":"GESTIÓN DE RIESGOS","descripcion":"IDENTIFICACIÓN Y TRATAMIENTO DE RIESGOS.","nroOrden":4,"idCompetencia":1}"""),
                    @ExampleObject(name = "Nro de orden ocupado (2.C)", value = """
                            {"codigo":"FAC-GP-OTR","nombre":"OTRO FACTOR","descripcion":"D","nroOrden":1,"idCompetencia":1}""")}))
    @PostMapping("/factores")
    public boolean registrarFactor(@RequestBody FactorDTO f) {
        return gestor.registrarFactor(f);
    }
}
