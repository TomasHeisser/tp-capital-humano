package ar.utn.frsf.capitalhumano.configuracion;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ConfiguracionSwaggerTest {

    private final ConfiguracionSwagger config = new ConfiguracionSwagger();

    private static PathItem ruta(String grupo, String titulo) {
        return ruta(grupo, titulo, "Correcto");
    }

    // con "OK" es como lo arma springdoc cuando el endpoint no declara el 200
    private static PathItem ruta(String grupo, String titulo, String descripcion200) {
        Operation op = new Operation().summary(titulo).tags(List.of(grupo))
                .responses(new ApiResponses().addApiResponse("200", new ApiResponse().description(descripcion200)));
        return new PathItem().get(op);
    }

    // un POST con cuerpo, para ver que a ese si le agrega el 400
    private static PathItem alta(String grupo, String titulo) {
        Operation op = new Operation().summary(titulo).tags(List.of(grupo)).requestBody(new RequestBody())
                .responses(new ApiResponses().addApiResponse("200", new ApiResponse().description("Correcto")));
        return new PathItem().post(op);
    }

    // arma la documentacion con las rutas desordenadas y le agrega los errores comunes
    private OpenAPI documentar() {
        OpenAPI api = config.documentacion().components(new Components());
        api.setPaths(new Paths()
                .addPathItem("/api/reportes/{tipo}", ruta(ConfiguracionSwagger.CU027, "4) Emite el reporte"))
                .addPathItem("/api/evaluaciones/claves", alta(ConfiguracionSwagger.CU025, "4) Genera una clave"))
                .addPathItem("/api/evaluaciones/candidatos", ruta(ConfiguracionSwagger.CU025, "1) Busca candidatos", "OK"))
                .addPathItem("/api/reportes/puestos/{id}/evaluaciones", ruta(ConfiguracionSwagger.CU027, "2) Evaluaciones del puesto"))
                .addPathItem("/api/auth/login", alta(ConfiguracionSwagger.CU001, "Autenticación")));
        config.erroresComunes().customise(api);
        return api;
    }

    @Test
    void ordenaLasRutasPorGrupoYPorNumeroDePaso() {
        assertThat(documentar().getPaths().keySet()).containsExactly(
                "/api/auth/login", "/api/evaluaciones/candidatos", "/api/evaluaciones/claves",
                "/api/reportes/puestos/{id}/evaluaciones", "/api/reportes/{tipo}");
    }

    @Test
    void agregaLosErroresComunesMenosALaAutenticacion() {
        OpenAPI api = documentar();
        assertThat(api.getPaths().get("/api/evaluaciones/claves").getPost().getResponses()).containsKeys("200", "400", "401", "403");
        assertThat(api.getPaths().get("/api/auth/login").getPost().getResponses()).containsKeys("200", "400").doesNotContainKeys("401", "403");
        assertThat(api.getComponents().getSchemas()).containsKey("ErrorDTO");
        assertThat(api.getPaths().get("/api/evaluaciones/candidatos").getGet().getResponses().get("200").getDescription()).isEqualTo("Correcto");
    }

    @Test
    void elTokenVaEnTodoYLosGruposEnOrden() {
        OpenAPI api = config.documentacion();
        assertThat(api.getSecurity().get(0)).containsKey(ConfiguracionSwagger.JWT);
        assertThat(api.getTags()).hasSize(9);
        assertThat(api.getTags().get(0).getName()).isEqualTo(ConfiguracionSwagger.CU001);
        assertThat(api.getTags().get(8).getName()).isEqualTo(ConfiguracionSwagger.CU027);
    }

    @Test
    void el400SoloVaConCuerpoOConIdNumerico() {
        OpenAPI api = documentar();
        // GET sin cuerpo ni id: no puede dar 400
        assertThat(api.getPaths().get("/api/evaluaciones/candidatos").getGet().getResponses())
                .containsKeys("401", "403").doesNotContainKey("400");
        // GET con un filtro opcional en la URL (?nombre=) y GET con id numerico en la ruta
        PathItem conFiltro = ruta(ConfiguracionSwagger.CU012, "1) Busca competencias");
        conFiltro.getGet().addParametersItem(new Parameter().in("query").name("nombre").schema(new StringSchema()));
        PathItem conId = ruta(ConfiguracionSwagger.CU025, "6) Excel");
        conId.getGet().addParametersItem(new Parameter().in("path").name("id").schema(new IntegerSchema()));
        // como lo arma springdoc (OpenAPI 3.1): el tipo en "types" y "type" vacio
        PathItem conId31 = ruta(ConfiguracionSwagger.CU012, "3) Factores");
        conId31.getGet().addParametersItem(new Parameter().in("path").name("id").schema(new Schema<>().types(Set.of("integer"))));
        PathItem conTexto = ruta(ConfiguracionSwagger.CU006, "2) Avance");
        conTexto.getGet().addParametersItem(new Parameter().in("path").name("id").schema(new StringSchema()));
        OpenAPI otra = config.documentacion().components(new Components());
        otra.setPaths(new Paths().addPathItem("/api/competencias", conFiltro).addPathItem("/api/evaluaciones/{id}/claves", conId)
                .addPathItem("/api/competencias/{id}/factores", conId31)
                .addPathItem("/api/candidatos/importacion/{id}", conTexto));
        config.erroresComunes().customise(otra);
        assertThat(otra.getPaths().get("/api/competencias").getGet().getResponses()).doesNotContainKey("400");
        assertThat(otra.getPaths().get("/api/evaluaciones/{id}/claves").getGet().getResponses().get("400").getDescription())
                .isEqualTo("El id de la ruta no es un número");
        assertThat(otra.getPaths().get("/api/candidatos/importacion/{id}").getGet().getResponses()).doesNotContainKey("400");
        assertThat(otra.getPaths().get("/api/competencias/{id}/factores").getGet().getResponses()).containsKey("400");
    }

    @Test
    void sinGrupoOConUnGrupoDesconocidoVaAlFinal() {
        List<String> grupos = List.of(ConfiguracionSwagger.CU001, ConfiguracionSwagger.CU006);
        PathItem sinTags = new PathItem().get(new Operation().summary("1) Algo").tags(List.of()));
        PathItem sinLista = new PathItem().get(new Operation().summary("1) Algo"));
        PathItem otroGrupo = ruta("OTRO", "1) Algo");
        PathItem conGrupo = ruta(ConfiguracionSwagger.CU006, "3) Algo");
        assertThat(ConfiguracionSwagger.posicion(sinTags, grupos)).isEqualTo(201);
        assertThat(ConfiguracionSwagger.posicion(sinLista, grupos)).isEqualTo(201);
        assertThat(ConfiguracionSwagger.posicion(otroGrupo, grupos)).isEqualTo(201);
        assertThat(ConfiguracionSwagger.posicion(conGrupo, grupos)).isEqualTo(103);
    }
}
