package ar.utn.frsf.capitalhumano.controlador;

import ar.utn.frsf.capitalhumano.dto.CompetenciaDTO;
import ar.utn.frsf.capitalhumano.dto.FactorDTO;
import ar.utn.frsf.capitalhumano.gestor.GestorCompetencias;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Competencias y factores")
@RestController
@RequestMapping("/api")
public class CompetenciaController {

    private final GestorCompetencias gestor;

    public CompetenciaController(GestorCompetencias gestor) {
        this.gestor = gestor;
    }

    // si viene ?nombre= entra por aca (CU012); sin el parametro va a listarCompetencias.
    // En Swagger los dos quedan como un solo GET, por eso el nombre figura como opcional
    @Operation(summary = "Busca competencias por nombre (contiene); sin nombre lista todas")
    @GetMapping(value = "/competencias", params = "nombre")
    public List<CompetenciaDTO> buscarCompetencias(@RequestParam(required = false) String nombre) {
        return gestor.buscarCompetencias(nombre);
    }

    @Operation(summary = "Lista las competencias activas")
    @GetMapping("/competencias")
    public List<CompetenciaDTO> listarCompetencias() {
        return gestor.listarCompetencias();
    }

    @Operation(summary = "Da de alta una competencia (CU013)")
    @PostMapping("/competencias")
    public boolean registrarCompetencia(@RequestBody CompetenciaDTO c) {
        return gestor.registrarCompetencia(c);
    }

    @Operation(summary = "Busca factores por nombre de competencia y/o de factor (contiene), ordenados por nombre de factor")
    @GetMapping("/factores")
    public List<FactorDTO> buscarFactores(@RequestParam(value = "competencia", required = false) String nombreComp,
                                          @RequestParam(value = "nombre", required = false) String nombreFactor) {
        return gestor.buscarFactores(nombreComp, nombreFactor);
    }

    @Operation(summary = "Lista los factores activos de una competencia")
    @GetMapping("/competencias/{id}/factores")
    public List<FactorDTO> listarFactores(@PathVariable("id") Long idCompetencia) {
        return gestor.listarFactores(idCompetencia);
    }

    @Operation(summary = "Números de orden libres para un factor nuevo de la competencia (CU017)")
    @GetMapping("/competencias/{id}/ordenes-disponibles")
    public List<Integer> ordenesDisponibles(@PathVariable("id") Long idCompetencia) {
        return gestor.obtenerOrdenesDisponibles(idCompetencia);
    }

    @Operation(summary = "Da de alta un factor (CU017)")
    @PostMapping("/factores")
    public boolean registrarFactor(@RequestBody FactorDTO f) {
        return gestor.registrarFactor(f);
    }
}
