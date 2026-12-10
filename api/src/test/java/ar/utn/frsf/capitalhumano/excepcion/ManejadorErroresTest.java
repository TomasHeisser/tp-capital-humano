package ar.utn.frsf.capitalhumano.excepcion;

import ar.utn.frsf.capitalhumano.dto.FiltroCandidatoDTO;
import ar.utn.frsf.capitalhumano.dto.FiltroPreguntaDTO;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

import java.util.List;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ManejadorErroresTest {

    // un controller de mentira que tira la excepcion que se le pide
    @RestController
    static class Lanzador {
        @GetMapping("/error/{cual}")
        String lanzar(@PathVariable String cual) {
            throw switch (cual) {
                case "validacion" -> new ValidacionException("No se pudo registrar la pregunta. Corrija lo siguiente:",
                        List.of("Falta el nombre", "Falta el factor"));
                case "incompletas" -> new RespuestasIncompletasException("x");
                case "duplicada" -> new PreguntaDuplicadaException("x");
                case "noEvaluables" -> new CompetenciasNoEvaluablesException("x");
                case "ia" -> new ServicioIAException("x");
                case "negocio" -> new NegocioException("x");
                case "noExiste" -> new NoSuchElementException();
                case "noExisteConMensaje" -> new NoSuchElementException("No existe");
                case "estado" -> new IllegalStateException("x");
                case "grande" -> new MaxUploadSizeExceededException(1024 * 1024);
                case "cortada" -> new MultipartException("Failed to parse multipart servlet request", new java.io.EOFException());
                default -> new RuntimeException("x");
            };
        }

        // los filtros llegan igual que en PreguntaController y EvaluacionController
        @GetMapping("/filtro/preguntas")
        String preguntas(@ModelAttribute FiltroPreguntaDTO filtro) {
            return "ok";
        }

        @GetMapping("/filtro/candidatos")
        String candidatos(@ModelAttribute FiltroCandidatoDTO filtro) {
            return "ok";
        }
    }

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new Lanzador())
            .setControllerAdvice(new ManejadorErrores()).build();

    private void espera(String cual, int codigo) throws Exception {
        mvc.perform(get("/error/" + cual)).andExpect(status().is(codigo));
    }

    @Test
    void cadaErrorDeNegocioConSuCodigo() throws Exception {
        espera("validacion", 400);
        espera("incompletas", 400);
        espera("duplicada", 409);
        espera("noEvaluables", 422);
        espera("ia", 503);
        espera("negocio", 422);
    }

    @Test
    void elCuerpoEsElErrorDTOConMensajeYTodosLosErrores() throws Exception {
        mvc.perform(get("/error/validacion"))
                .andExpect(jsonPath("$.mensaje").value("No se pudo registrar la pregunta. Corrija lo siguiente:"))
                .andExpect(jsonPath("$.errores.length()").value(2));
    }

    @Test
    void manejarDevuelveElErrorDTOComoEnElDiagrama() {
        var dto = new ManejadorErrores().manejar(new NegocioException("x", List.of("a")));
        assertEquals("x", dto.getMensaje());
        assertEquals(List.of("a"), dto.getErrores());
    }

    @Test
    void otrosErrores() throws Exception {
        espera("noExiste", 404);
        mvc.perform(get("/error/noExiste")).andExpect(jsonPath("$.mensaje").value("El dato buscado no existe"));
        mvc.perform(get("/error/noExisteConMensaje")).andExpect(jsonPath("$.mensaje").value("No existe"));
        espera("estado", 422);
        mvc.perform(put("/error/validacion")).andExpect(status().is(405))
                .andExpect(jsonPath("$.mensaje").value("La dirección pedida no acepta el método PUT"));
        espera("otro", 500);
        mvc.perform(get("/error/grande")).andExpect(status().is(400))
                .andExpect(jsonPath("$.mensaje").value("No se pudo importar el archivo:"))
                .andExpect(jsonPath("$.errores[0]").value("El archivo supera el tamaño máximo permitido (1 MB)."));
    }

    @Test
    void unaSubidaCortadaDa400YNo500() throws Exception {
        mvc.perform(get("/error/cortada")).andExpect(status().is(400))
                .andExpect(jsonPath("$.mensaje").value("No se pudo importar el archivo:"))
                .andExpect(jsonPath("$.errores[0]").value("El archivo no llegó completo."));
    }

    @Test
    void unFiltroConUnNumeroMalEscritoDa400YNo500() throws Exception {
        mvc.perform(get("/filtro/preguntas").param("idFactor", "abc")).andExpect(status().is(400))
                .andExpect(jsonPath("$.mensaje").value("Los datos enviados no tienen el formato esperado"));
        mvc.perform(get("/filtro/preguntas").param("idCompetencia", "x")).andExpect(status().is(400));
        mvc.perform(get("/filtro/candidatos").param("nroCandidato", "abc")).andExpect(status().is(400));
        // con numeros bien escritos pasa
        mvc.perform(get("/filtro/preguntas").param("idFactor", "1")).andExpect(status().isOk());
        mvc.perform(get("/filtro/candidatos").param("nroCandidato", "1008")).andExpect(status().isOk());
    }
}
