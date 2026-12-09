package ar.utn.frsf.capitalhumano.controlador;

import ar.utn.frsf.capitalhumano.dto.OpcionRespuestaDTO;
import ar.utn.frsf.capitalhumano.gestor.GestorOpcionesRespuesta;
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

@Tag(name = ConfiguracionSwagger.CU024)
@RestController
@RequestMapping("/api/opciones-respuesta")
public class OpcionRespuestaController {

    private final GestorOpcionesRespuesta gestor;

    public OpcionRespuestaController(GestorOpcionesRespuesta gestor) {
        this.gestor = gestor;
    }

    // si viene ?nombre= entra por aca (CU024); sin el parametro va a listarOpciones.
    // En Swagger los dos son un solo GET: se documenta este y el otro queda oculto
    @Operation(summary = "1) Busca conjuntos de opciones de respuesta por nombre",
            description = """
                    CU024 pasos 2 y 3. Nombre "contiene", sin distinguir mayúsculas ni tildes; sin nombre lista todos (alternativo 3).
                    Cada conjunto viene con sus opciones en orden. Sin el parámetro es el mismo GET que usa el combo de CU021.""")
    @Parameter(name = "nombre", in = ParameterIn.QUERY, description = "Nombre del conjunto (contiene); vacío lista todos", example = "escala")
    @GetMapping(params = "nombre")
    public List<OpcionRespuestaDTO> buscar(@RequestParam(required = false) String nombre) {
        return gestor.buscarOpciones(nombre);
    }

    @Operation(hidden = true)
    @GetMapping
    public List<OpcionRespuestaDTO> listarOpciones() {
        return gestor.listarOpciones();
    }

    @Operation(summary = "3) Devuelve un conjunto de opciones de respuesta",
            description = """
                    Un conjunto con sus opciones en orden.""")
    @Parameter(name = "id", in = ParameterIn.PATH, description = "Id del conjunto", example = "2")
    @ApiResponse(responseCode = "200", description = "Correcto")
    @ApiResponse(responseCode = "404", description = "El conjunto no existe", content = @Content(schema = @Schema(implementation = ErrorDTO.class)))
    @GetMapping("/{id}")
    public OpcionRespuestaDTO obtener(@PathVariable Long id) {
        return gestor.obtenerOpcion(id);
    }

    @Operation(summary = "2) Da de alta un conjunto de opciones de respuesta",
            description = """
                    CU029 pasos 2 a 5. Nombre, descripción y al menos 2 opciones con orden consecutivo desde 1 y descripciones distintas.
                    Nombre existente, orden no consecutivo o descripción repetida: 400 (2.B, 2.C y 2.D).""")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
                    @ExampleObject(name = "Conjunto FRECUENCIA", value = """
                            {"nombre":"FRECUENCIA","descripcion":"FRECUENCIA CON LA QUE OCURRE UNA CONDUCTA","items":[{"orden":1,"descripcion":"NUNCA"},{"orden":2,"descripcion":"A VECES"},{"orden":3,"descripcion":"SIEMPRE"}]}"""),
                    @ExampleObject(name = "Orden no consecutivo (2.C)", value = """
                            {"nombre":"OTRA ESCALA","descripcion":"D","items":[{"orden":1,"descripcion":"BAJO"},{"orden":3,"descripcion":"ALTO"}]}""")}))
    @PostMapping
    public boolean registrar(@RequestBody OpcionRespuestaDTO o) {
        return gestor.registrarOpcion(o);
    }
}
