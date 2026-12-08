package ar.utn.frsf.capitalhumano.controlador;

import ar.utn.frsf.capitalhumano.dto.OpcionRespuestaDTO;
import ar.utn.frsf.capitalhumano.gestor.GestorOpcionesRespuesta;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Opciones de respuesta")
@RestController
@RequestMapping("/api/opciones-respuesta")
public class OpcionRespuestaController {

    private final GestorOpcionesRespuesta gestor;

    public OpcionRespuestaController(GestorOpcionesRespuesta gestor) {
        this.gestor = gestor;
    }

    // si viene ?nombre= entra por aca (CU024); sin el parametro va a listarOpciones.
    // En Swagger los dos quedan como un solo GET, por eso el nombre figura como opcional
    @Operation(summary = "Busca conjuntos de opciones de respuesta por nombre (contiene); sin nombre lista todos")
    @GetMapping(params = "nombre")
    public List<OpcionRespuestaDTO> buscar(@RequestParam(required = false) String nombre) {
        return gestor.buscarOpciones(nombre);
    }

    @Operation(summary = "Lista los conjuntos de opciones de respuesta activos con sus opciones")
    @GetMapping
    public List<OpcionRespuestaDTO> listarOpciones() {
        return gestor.listarOpciones();
    }

    @Operation(summary = "Devuelve un conjunto de opciones de respuesta")
    @GetMapping("/{id}")
    public OpcionRespuestaDTO obtener(@PathVariable Long id) {
        return gestor.obtenerOpcion(id);
    }

    @Operation(summary = "Da de alta un conjunto de opciones de respuesta (CU029)")
    @PostMapping
    public boolean registrar(@RequestBody OpcionRespuestaDTO o) {
        return gestor.registrarOpcion(o);
    }
}
