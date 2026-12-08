package ar.utn.frsf.capitalhumano.controlador;

import ar.utn.frsf.capitalhumano.dto.AvanceImportacionDTO;
import ar.utn.frsf.capitalhumano.dto.ResultadoImportacionDTO;
import ar.utn.frsf.capitalhumano.gestor.GestorImportacionCandidatos;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.NoSuchElementException;

@Tag(name = "Candidatos")
@RestController
@RequestMapping("/api/candidatos")
public class CandidatoController {

    private final GestorImportacionCandidatos gestor;

    public CandidatoController(GestorImportacionCandidatos gestor) {
        this.gestor = gestor;
    }

    // si no viene el archivo se pasa uno vacio y el gestor avisa que esta vacio
    @Operation(summary = "Importa candidatos desde un csv separado por \";\" con encabezado (CU006)")
    @PostMapping(value = "/importacion", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResultadoImportacionDTO importar(@RequestPart(value = "archivo", required = false) MultipartFile archivo) throws IOException {
        return importar(archivo, null);
    }

    // lo mismo, pero con un id que elige la pantalla para poder seguir el avance y cancelar
    @Operation(summary = "Importa candidatos (CU006) con un id para consultar el avance o cancelar mientras importa")
    @PostMapping(value = "/importacion", params = "id", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResultadoImportacionDTO importar(@RequestPart(value = "archivo", required = false) MultipartFile archivo,
                                            @RequestParam("id") String idImportacion) throws IOException {
        try (InputStream csv = archivo == null ? InputStream.nullInputStream() : archivo.getInputStream()) {
            return gestor.importar(csv, idImportacion);
        }
    }

    @Operation(summary = "Filas procesadas de una importación en curso (barra de avance del CU006)")
    @GetMapping("/importacion/{id}")
    public AvanceImportacionDTO avance(@PathVariable("id") String idImportacion) {
        return gestor.obtenerAvance(idImportacion)
                .orElseThrow(() -> new NoSuchElementException("No hay una importación en curso con ese id"));
    }

    @Operation(summary = "Cancela una importación en curso (no queda importado ningún candidato); false si no hay ninguna en curso con ese id")
    @DeleteMapping("/importacion/{id}")
    public boolean cancelar(@PathVariable("id") String idImportacion) {
        return gestor.cancelar(idImportacion);
    }
}
