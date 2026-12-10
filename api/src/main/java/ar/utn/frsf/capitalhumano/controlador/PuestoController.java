package ar.utn.frsf.capitalhumano.controlador;

import ar.utn.frsf.capitalhumano.dto.EmpresaDTO;
import ar.utn.frsf.capitalhumano.dto.FiltroPuestoDTO;
import ar.utn.frsf.capitalhumano.dto.PuestoAltaDTO;
import ar.utn.frsf.capitalhumano.dto.PuestoDTO;
import ar.utn.frsf.capitalhumano.gestor.GestorPuestos;
import io.swagger.v3.oas.annotations.Operation;
import ar.utn.frsf.capitalhumano.dto.ErrorDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import org.springdoc.core.annotations.ParameterObject;
import ar.utn.frsf.capitalhumano.configuracion.ConfiguracionSwagger;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = ConfiguracionSwagger.CU008)
@RestController
@RequestMapping("/api")
public class PuestoController {

    private final GestorPuestos gestor;

    public PuestoController(GestorPuestos gestor) {
        this.gestor = gestor;
    }

    @Operation(summary = "1) Busca puestos por código, nombre y/o empresa",
            description = """
                    CU008 pasos 2 y 3. Los tres criterios son "contiene", sin distinguir mayúsculas ni tildes, y hay que poner al menos uno
                    (si no, 400 con "Debe ingresar al menos un criterio de búsqueda"). Ordenados por código.""")
    @ApiResponse(responseCode = "200", description = "Correcto")
    @ApiResponse(responseCode = "400", description = "Sin ningún criterio de búsqueda", content = @Content(schema = @Schema(implementation = ErrorDTO.class)))
    @GetMapping("/puestos")
    public List<PuestoDTO> buscar(@ParameterObject @ModelAttribute FiltroPuestoDTO filtro) {
        return gestor.buscarPuestos(filtro);
    }

    @Operation(summary = "3) Lista las empresas precargadas",
            description = """
                    CU009 paso 1: empresas para el combo del alta de puesto, ordenadas por nombre.""")
    @GetMapping("/empresas")
    public List<EmpresaDTO> listarEmpresas() {
        return gestor.listarEmpresas();
    }

    @Operation(summary = "2) Da de alta un puesto con sus competencias y ponderaciones",
            description = """
                    CU009 pasos 2 a 5. Código, nombre, descripción, empresa y al menos una competencia, cada una una sola vez y con ponderación
                    de 0 a 10. Datos faltantes o inválidos, o código o nombre que ya existen: 400 con la lista de errores.""")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
                    @ExampleObject(name = "Puesto DEV-SS-05 con dos competencias", value = """
                            {"codigo":"DEV-SS-05","nombre":"DESARROLLADOR JAVA SEMI SENIOR","descripcion":"DESARROLLO DE APLICACIONES JAVA.","idEmpresa":1,"competencias":[{"idCompetencia":3,"ponderacion":6},{"idCompetencia":2,"ponderacion":7.5}]}"""),
                    @ExampleObject(name = "Código existente (2.B)", value = """
                            {"codigo":"LP-02","nombre":"OTRO PUESTO","descripcion":"D","idEmpresa":2,"competencias":[{"idCompetencia":1,"ponderacion":7}]}""")}))
    @PostMapping("/puestos")
    public boolean registrar(@RequestBody PuestoAltaDTO p) {
        return gestor.registrarPuesto(p);
    }
}
