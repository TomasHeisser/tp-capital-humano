package ar.utn.frsf.capitalhumano.configuracion;

import ar.utn.frsf.capitalhumano.dto.ErrorDTO;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.tags.Tag;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Swagger (/swagger-ui.html): el token JWT para el boton Authorize, los grupos ordenados por CU y
 * las respuestas de error comunes a todos los endpoints. Es solo documentacion, no cambia la API.
 */
@Configuration
@SecurityScheme(name = ConfiguracionSwagger.JWT, type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT",
        description = "Pegar el token que devuelve POST /api/auth/login (sin la palabra Bearer). "
                + "Para CU026 tiene que ser el token del candidato; para el resto, el del consultor.")
public class ConfiguracionSwagger {

    public static final String JWT = "jwt";

    // los nombres de los grupos (los usan los @Tag de los controllers), en el orden en que se recorren
    public static final String CU001 = "CU001 Autenticar usuario";
    public static final String CU006 = "CU006 Importar candidatos";
    public static final String CU008 = "CU008 y CU009 Puestos";
    public static final String CU012 = "CU012, CU013, CU016 y CU017 Competencias y factores";
    public static final String CU020 = "CU020 a CU023 y CU033 Preguntas";
    public static final String CU024 = "CU024 y CU029 Opciones de respuesta";
    public static final String CU025 = "CU025 Evaluar candidatos";
    public static final String CU026 = "CU026 Completar cuestionario";
    public static final String CU027 = "CU027 y CU028 Reportes";

    private static final String RECORRIDO = """
            API REST de Capit@l Humano. Los ejemplos de cada endpoint sirven con la base recién cargada \
            (`docker compose down -v` y `docker compose up -d --wait`).

            **Cómo recorrer los CU desde acá**
            1. *CU001*: en `POST /api/auth/login` elegir el ejemplo del consultor y **Execute**. \
            Copiar el `token` de la respuesta.
            2. Botón **Authorize** (arriba a la derecha): pegar el token y **Authorize**. Queda guardado aunque se recargue la página.
            3. Recorrer los grupos en orden. Los endpoints de cada grupo están numerados en el orden en que aparecen; \
            cada uno dice qué paso del CU resuelve y trae un ejemplo listo para ejecutar.
            4. *CU026* es del candidato: autenticarse con el ejemplo del candidato (LÓPEZ, cuestionario 5), \
            **Authorize** con ese token y seguir ingreso → comienzo → bloques.

            Los errores vuelven como `ErrorDTO` (`mensaje` y `errores`): 400 datos inválidos o repetidos, 401 sin token o \
            vencido, 403 sin permiso, 404 no existe, 409 pregunta duplicada, 422 regla de negocio y 503 servicio de IA.""";

    @Bean
    public OpenAPI documentacion() {
        return new OpenAPI()
                .info(new Info().title("Capit@l Humano – API").version("2.0").description(RECORRIDO))
                .addSecurityItem(new SecurityRequirement().addList(JWT))
                .tags(List.of(
                        new Tag().name(CU001).description("Autenticación del consultor (LDAP) o del candidato; devuelve el token"),
                        new Tag().name(CU006).description("Importación de candidatos desde un csv, con avance y cancelación"),
                        new Tag().name(CU008).description("Búsqueda y alta de puestos con sus competencias"),
                        new Tag().name(CU012).description("Búsqueda y alta de competencias y de sus factores"),
                        new Tag().name(CU020).description("Gestión de preguntas: buscar, alta, modificación, baja y generar con IA"),
                        new Tag().name(CU024).description("Búsqueda y alta de conjuntos de opciones de respuesta"),
                        new Tag().name(CU025).description("Evaluación de candidatos para un puesto, con claves y Excel"),
                        new Tag().name(CU026).description("Del candidato: hacer Authorize con el token que recibe el candidato al autenticarse"),
                        new Tag().name(CU027).description("Reporte comparativo y orden de mérito")));
    }

    // agrega con el ErrorDTO el 401 y el 403 a todos menos a /api/auth/login, y el 400 a los que reciben un cuerpo
    // o un id numerico en la ruta (las busquedas que exigen un criterio lo declaran en su controller).
    // Tambien ordena las rutas por grupo y por el numero del titulo ("1) ...")
    @Bean
    public OpenApiCustomizer erroresComunes() {
        return api -> {
            List<String> grupos = api.getTags().stream().map(Tag::getName).toList();
            Paths ordenadas = new Paths();
            api.getPaths().entrySet().stream()
                    .sorted(Comparator.comparing((Map.Entry<String, PathItem> e) -> posicion(e.getValue(), grupos)))
                    .forEach(e -> ordenadas.addPathItem(e.getKey(), e.getValue()));
            api.setPaths(ordenadas);
            Schema<?> error = ModelConverters.getInstance().readAllAsResolvedSchema(ErrorDTO.class).schema;
            api.getComponents().addSchemas("ErrorDTO", error);
            Content conError = new Content().addMediaType("application/json",
                    new MediaType().schema(new Schema<>().$ref("#/components/schemas/ErrorDTO")));
            api.getPaths().forEach((ruta, item) -> item.readOperations().forEach(op -> {
                ApiResponses r = op.getResponses();
                // springdoc pone "OK" en los 200 que no tienen descripcion propia
                ApiResponse correcto = r.get("200");
                if (correcto != null && "OK".equals(correcto.getDescription())) {
                    correcto.setDescription("Correcto");
                }
                boolean cuerpo = op.getRequestBody() != null;
                if (cuerpo || idNumerico(op)) {
                    String motivo = !cuerpo ? "El id de la ruta no es un número"
                            : idNumerico(op) ? "Datos inválidos o id de la ruta que no es un número" : "Datos inválidos";
                    r.putIfAbsent("400", new ApiResponse().description(motivo).content(conError));
                }
                if (!ruta.equals("/api/auth/login")) {
                    r.putIfAbsent("401", new ApiResponse().description("Falta el token o venció").content(conError));
                    r.putIfAbsent("403", new ApiResponse().description("El token no tiene permiso para esta operación").content(conError));
                }
            }));
        };
    }

    private static final Pattern NUMERO = Pattern.compile("^(\\d+)\\)");

    // con /{id} (o /{nro}) numerico, un texto en la ruta da 400 (ManejadorErrores)
    private static boolean idNumerico(Operation op) {
        return op.getParameters() != null && op.getParameters().stream().anyMatch(p -> "path".equals(p.getIn())
                && p.getSchema() != null && esEntero(p.getSchema()));
    }

    // en OpenAPI 3.1 (lo que arma springdoc) el tipo viene en "types"; en 3.0, en "type"
    private static boolean esEntero(Schema<?> s) {
        return "integer".equals(s.getType()) || (s.getTypes() != null && s.getTypes().contains("integer"));
    }

    // grupo * 100 + el menor numero de sus operaciones. Sin numero va al final del grupo y sin grupo
    // (o con uno que no esta en la lista) al final de todo
    static int posicion(PathItem item, List<String> grupos) {
        return item.readOperations().stream().mapToInt(op -> {
            int grupo = op.getTags() == null || op.getTags().isEmpty() ? -1 : grupos.indexOf(op.getTags().getFirst());
            if (grupo < 0) {
                grupo = grupos.size();
            }
            Matcher m = NUMERO.matcher(op.getSummary() == null ? "" : op.getSummary());
            return grupo * 100 + (m.find() ? Integer.parseInt(m.group(1)) : 99);
        }).min().orElse(Integer.MAX_VALUE);
    }
}
