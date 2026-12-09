package ar.utn.frsf.capitalhumano.controlador;

import ar.utn.frsf.capitalhumano.dto.*;
import ar.utn.frsf.capitalhumano.gestor.GestorEvaluaciones;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "CU025 - Evaluar candidatos")
@RestController
@RequestMapping("/api/evaluaciones")
public class EvaluacionController {


    private final GestorEvaluaciones gestor;

    public EvaluacionController(GestorEvaluaciones gestor) {
        this.gestor = gestor;
    }

    @Operation(summary = "Busca candidatos por apellido, nombre y/o número (al menos un filtro)")
    @GetMapping("/candidatos")
    public List<CandidatoGestionDTO> buscarCandidatos(@ModelAttribute FiltroCandidatoDTO f) {
        return gestor.buscarCandidatos(f);
    }

    @Operation(summary = "Devuelve los candidatos que ya tienen un cuestionario activo o en proceso")
    @PostMapping("/verificacion-activos")
    public List<CandidatoGestionDTO> verificarActivos(@RequestBody List<Long> ids) {
        return gestor.verificarCuestionariosActivos(ids);
    }

    @Operation(summary = "Controla que todas las competencias del puesto sean evaluables y las devuelve con su ponderación")
    @GetMapping("/puestos/{id}/validacion")
    public List<CompetenciaRequeridaDTO> validarPuesto(@PathVariable("id") Long idPuesto) {
        return gestor.validarPuesto(idPuesto);
    }

    @Operation(summary = "Genera una clave de ingreso para cada candidato")
    @PostMapping("/claves")
    public List<CandidatoClaveDTO> generarClaves(@RequestBody List<Long> ids) {
        return gestor.generarClaves(ids);
    }

    @Operation(summary = "Registra la evaluación con la copia del modelo y un cuestionario por candidato")
    @PostMapping
    public EvaluacionDTO registrar(@RequestBody NuevaEvaluacionDTO e) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return gestor.registrarEvaluacion(e, username);
    }

    // en el JSON el contenido viaja en base64; la pantalla arma el .xlsx y lo descarga
    @Operation(summary = "Excel con los candidatos de la evaluación y sus claves (nombre y contenido en base64)")
    @GetMapping("/{id}/claves")
    public ArchivoDTO exportarClaves(@PathVariable("id") Long idEvaluacion) {
        return gestor.exportarClaves(idEvaluacion);
    }
}
