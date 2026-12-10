package ar.utn.frsf.capitalhumano.configuracion;

import ar.utn.frsf.capitalhumano.autenticacion.ServicioToken;
import ar.utn.frsf.capitalhumano.dominio.Rol;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class FiltroJwtTest {

    private final ServicioToken servicioToken = spy(new ServicioToken("", "secreto-de-prueba-para-los-tests", 8));
    private final FiltroJwt filtro = new FiltroJwt(servicioToken);

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    private MockFilterChain pasar(String encabezado) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/puestos");
        if (encabezado != null) {
            request.addHeader("Authorization", encabezado);
        }
        MockFilterChain chain = new MockFilterChain();
        filtro.doFilter(request, new MockHttpServletResponse(), chain);
        return chain;
    }

    @Test
    void conTokenValidoQuedaAutenticadoConSuRolYCuestionario() throws Exception {
        String token = servicioToken.generarToken("LÓPEZ, CAMILA", Rol.CANDIDATO, 40L);

        MockFilterChain chain = pasar("Bearer " + token);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertEquals("LÓPEZ, CAMILA", auth.getPrincipal());
        assertEquals("ROLE_CANDIDATO", auth.getAuthorities().iterator().next().getAuthority());
        assertEquals(40L, auth.getDetails());
        assertNotNull(chain.getRequest());
        // valida antes de leer los claims
        var orden = inOrder(servicioToken);
        orden.verify(servicioToken).validarToken(token);
        orden.verify(servicioToken).obtenerUsuario(token);
    }

    @Test
    void conTokenInvalidoNoLeeLosClaimsNiAutentica() throws Exception {
        MockFilterChain chain = pasar("Bearer cualquier.cosa.rara");

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertNotNull(chain.getRequest()); // sigue la cadena y Spring Security responde 401
        verify(servicioToken).validarToken("cualquier.cosa.rara");
        verify(servicioToken, never()).obtenerUsuario(anyString());
    }

    @Test
    void conTokenVencidoNoAutentica() throws Exception {
        ServicioToken vencido = new ServicioToken("", "secreto-de-prueba-para-los-tests", 0);

        pasar("Bearer " + vencido.generarToken("JPEREZ", Rol.CONSULTOR));

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void sinEncabezadoNiValida() throws Exception {
        MockFilterChain chain = pasar(null);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertNotNull(chain.getRequest());
        verify(servicioToken, never()).validarToken(anyString());
    }
}
