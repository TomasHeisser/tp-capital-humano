package ar.utn.frsf.capitalhumano.controlador;

import ar.utn.frsf.capitalhumano.dto.BloqueDTO;
import ar.utn.frsf.capitalhumano.dto.CuestionarioDTO;
import ar.utn.frsf.capitalhumano.dto.RespuestaDTO;
import ar.utn.frsf.capitalhumano.gestor.GestorCuestionario;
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

// solo el candidato duenio del cuestionario puede llegar aca (lo controla la seguridad)
@Tag(name = ConfiguracionSwagger.CU026)
@RestController
@RequestMapping("/api/cuestionarios")
public class CuestionarioController {

    private final GestorCuestionario gestor;

    public CuestionarioController(GestorCuestionario gestor) {
        this.gestor = gestor;
    }

    @Operation(summary = "1) Ingreso al cuestionario",
            description = """
                    CU026 paso 1, con el token del **candidato** (el id tiene que ser el de su cuestionario; si no, 403). Cuenta el acceso y
                    devuelve las instrucciones (activo), el bloque pendiente (en proceso, 1.C) o el motivo por el que se cerró (1.A, 1.B,
                    máximo de accesos). LÓPEZ = 5, DÍAZ = 6, MARTÍNEZ = 7.""")
    @Parameter(name = "id", in = ParameterIn.PATH, description = "Id del cuestionario del candidato", example = "5")
    @PostMapping("/{id}/ingreso")
    public CuestionarioDTO ingresar(@PathVariable("id") Long idCuestionario) {
        return gestor.ingresar(idCuestionario);
    }

    @Operation(summary = "2) Acepta las instrucciones y devuelve el primer bloque",
            description = """
                    CU026 pasos 2 y 3: sortea las preguntas de cada factor, arma los bloques y devuelve el primero.
                    Antes hay que pasar por `1) Ingreso al cuestionario` (paso 1); si no, 422.""")
    @Parameter(name = "id", in = ParameterIn.PATH, description = "Id del cuestionario del candidato", example = "5")
    @ApiResponse(responseCode = "200", description = "Correcto")
    @ApiResponse(responseCode = "422", description = "El cuestionario no está activo, no se pasó por el ingreso o ya se había comenzado con otro pedido igual", content = @Content(schema = @Schema(implementation = ErrorDTO.class)))
    @PostMapping("/{id}/comienzo")
    public BloqueDTO comenzar(@PathVariable("id") Long idCuestionario) {
        return gestor.comenzar(idCuestionario);
    }

    @Operation(summary = "3) Guarda las respuestas de un bloque",
            description = """
                    CU026 pasos 4 a 8: una respuesta por cada pregunta del bloque (los ids salen de la respuesta de /comienzo o de /ingreso).
                    Devuelve el bloque siguiente o, en el último, el cuestionario completo con M35. Faltan preguntas: 400 con la lista (6.A).
                    Si se pasó el tiempo máximo: 422 con M32.""")
    @Parameter(name = "id", in = ParameterIn.PATH, description = "Id del cuestionario del candidato", example = "5")
    @Parameter(name = "nro", in = ParameterIn.PATH, description = "Número de bloque", example = "1")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
                    @ExampleObject(name = "Respuestas (reemplazar por los ids del bloque)", value = """
                            [{"idPregunta":1,"idOpcion":1},{"idPregunta":2,"idOpcion":3}]""")}))
    @ApiResponse(responseCode = "200", description = "Correcto")
    @ApiResponse(responseCode = "422", description = "El cuestionario venció (M32), no está en proceso o el bloque ya se había enviado con otro pedido igual", content = @Content(schema = @Schema(implementation = ErrorDTO.class)))
    @PostMapping("/{id}/bloques/{nro}")
    public CuestionarioDTO responderBloque(@PathVariable("id") Long idCuestionario, @PathVariable("nro") Integer nroBloque,
                                           @RequestBody List<RespuestaDTO> r) {
        return gestor.responderBloque(idCuestionario, nroBloque, r);
    }
}
