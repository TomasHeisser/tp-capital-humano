package ar.utn.frsf.capitalhumano.controlador;

import ar.utn.frsf.capitalhumano.dto.CredencialesDTO;
import ar.utn.frsf.capitalhumano.dto.SesionDTO;
import ar.utn.frsf.capitalhumano.gestor.GestorAutenticacion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import ar.utn.frsf.capitalhumano.configuracion.ConfiguracionSwagger;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

@Tag(name = ConfiguracionSwagger.CU001)
@RestController
@RequestMapping("/api/auth")
public class AutenticacionController {

    private final GestorAutenticacion gestor;

    public AutenticacionController(GestorAutenticacion gestor) {
        this.gestor = gestor;
    }

    @Operation(summary = "Autenticación del consultor (LDAP) o del candidato (documento y clave)",
            description = """
                    CU001. El consultor se valida contra el LDAP con usuario y contraseña; el candidato con tipo y nro de documento y la clave
                    de su cuestionario. Devuelve el `token` (dura 8 horas) para pegar en **Authorize**; el candidato recibe además el
                    `idCuestionario`. Datos inválidos: 400 con M01 (consultor) o M02 (candidato, también si el cuestionario ya no admite ingresos).""")
    @SecurityRequirements
    @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = {
                    @ExampleObject(name = "Consultor JPEREZ", value = """
                            {"tipoAcceso":"CONSULTOR","usuario":"JPEREZ","contrasenia":"jperez2026"}"""),
                    @ExampleObject(name = "Candidato LÓPEZ (cuestionario 5)", value = """
                            {"tipoAcceso":"CANDIDATO","tipoDocumento":"DNI","nroDocumento":"40111222","clave":"T6Q9D2LM"}"""),
                    @ExampleObject(name = "Candidato MARTÍNEZ (en proceso, cuestionario 7)", value = """
                            {"tipoAcceso":"CANDIDATO","tipoDocumento":"DNI","nroDocumento":"28765432","clave":"M4X7P2QA"}"""),
                    @ExampleObject(name = "Contraseña inválida (M01)", value = """
                            {"tipoAcceso":"CONSULTOR","usuario":"JPEREZ","contrasenia":"otra"}""")}))
    @PostMapping("/login")
    public SesionDTO login(@RequestBody CredencialesDTO cred) {
        return gestor.autenticar(cred);
    }
}
