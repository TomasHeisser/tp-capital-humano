package ar.utn.frsf.capitalhumano.controlador;

import ar.utn.frsf.capitalhumano.dto.AvanceImportacionDTO;
import ar.utn.frsf.capitalhumano.dto.ResultadoImportacionDTO;
import ar.utn.frsf.capitalhumano.gestor.GestorImportacionCandidatos;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import ar.utn.frsf.capitalhumano.dto.ErrorDTO;
import ar.utn.frsf.capitalhumano.configuracion.ConfiguracionSwagger;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.NoSuchElementException;

@Tag(name = ConfiguracionSwagger.CU006)
@RestController
@RequestMapping("/api/candidatos")
public class CandidatoController {

    private final GestorImportacionCandidatos gestor;

    public CandidatoController(GestorImportacionCandidatos gestor) {
        this.gestor = gestor;
    }

    // si no viene el archivo se pasa uno vacio y el gestor avisa que esta vacio
    @Operation(summary = "1) Importa candidatos desde un csv separado por \";\" con encabezado",
            description = """
                    CU006 pasos 2 a 5. En `archivo` elegir `db/candidatos.csv` del repo: con la base recién cargada da
                    creados 12, actualizados 3, eliminados 1 y 1 fila con error (la 9). La clave es el nro de candidato: si no existe se crea,
                    si existe se actualiza y con `Eliminado = True` se da de baja. El `id` es opcional: con él se puede consultar el avance o
                    cancelar desde los otros dos endpoints mientras importa. Si el archivo no es un csv con las 11 columnas: 400 y no se importa nada.""")
    @PostMapping(value = "/importacion", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResultadoImportacionDTO importar(@RequestPart(value = "archivo", required = false) MultipartFile archivo) throws IOException {
        return importar(archivo, null);
    }

    // lo mismo, pero con un id que elige la pantalla para poder seguir el avance y cancelar
    @Operation(summary = "1) Importa candidatos desde un csv separado por \";\" con encabezado",
            description = """
                    CU006 pasos 2 a 5. En `archivo` elegir `db/candidatos.csv` del repo: con la base recién cargada da
                    creados 12, actualizados 3, eliminados 1 y 1 fila con error (la 9). La clave es el nro de candidato: si no existe se crea,
                    si existe se actualiza y con `Eliminado = True` se da de baja. El `id` es opcional: con él se puede consultar el avance o
                    cancelar desde los otros dos endpoints mientras importa. Si el archivo no es un csv con las 11 columnas: 400 y no se importa nada.""")
    @PostMapping(value = "/importacion", params = "id", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResultadoImportacionDTO importar(@RequestPart(value = "archivo", required = false) MultipartFile archivo,
                                            @Parameter(description = "Opcional: id para seguir el avance o cancelar", example = "prueba1")
                                            @RequestParam(value = "id", required = false) String idImportacion) throws IOException {
        try (InputStream csv = archivo == null ? InputStream.nullInputStream() : archivo.getInputStream()) {
            return gestor.importar(csv, idImportacion);
        }
    }

    @Operation(summary = "2) Filas procesadas de una importación en curso",
            description = """
                    CU006, barra de avance: filas procesadas y total de la importación que se mandó con ese `id`.
                    Cuando la importación termina el id deja de existir y responde 404.""")
    @ApiResponse(responseCode = "200", description = "Correcto")
    @ApiResponse(responseCode = "404", description = "No hay una importación en curso con ese id", content = @Content(schema = @Schema(implementation = ErrorDTO.class)))
    @GetMapping("/importacion/{id}")
    public AvanceImportacionDTO avance(@Parameter(description = "Id que se mandó al importar", example = "prueba1") @PathVariable("id") String idImportacion) {
        return gestor.obtenerAvance(idImportacion)
                .orElseThrow(() -> new NoSuchElementException("No hay una importación en curso con ese id"));
    }

    @Operation(summary = "3) Cancela una importación en curso",
            description = """
                    CU006, botón Cancelar: el backend corta en la fila siguiente y deshace todo (no queda ningún candidato importado).
                    Devuelve `false` si no hay ninguna importación en curso con ese `id`.""")
    @DeleteMapping("/importacion/{id}")
    public boolean cancelar(@Parameter(description = "Id que se mandó al importar", example = "prueba1") @PathVariable("id") String idImportacion) {
        return gestor.cancelar(idImportacion);
    }
}
