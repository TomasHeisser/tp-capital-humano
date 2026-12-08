package ar.utn.frsf.capitalhumano.gestor;

import ar.utn.frsf.capitalhumano.dao.CompetenciaDAO;
import ar.utn.frsf.capitalhumano.dao.FactorDAO;
import ar.utn.frsf.capitalhumano.dominio.Competencia;
import ar.utn.frsf.capitalhumano.dominio.Factor;
import ar.utn.frsf.capitalhumano.dto.CompetenciaDTO;
import ar.utn.frsf.capitalhumano.dto.FactorDTO;
import ar.utn.frsf.capitalhumano.excepcion.ValidacionException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GestorCompetenciasTest {

    @Mock
    private CompetenciaDAO competenciaDAO;
    @Mock
    private FactorDAO factorDAO;
    @InjectMocks
    private GestorCompetencias gestor;

    // GESTION DE PROYECTOS con sus 3 factores (1, 2 y 3)
    private Competencia gestionDeProyectos() {
        Competencia c = new Competencia("COMP-GP", "GESTIÓN DE PROYECTOS", "DESC");
        c.setId(1L);
        c.getFactores().add(new Factor("FAC-GP-ALC", "GESTIÓN DEL ALCANCE", null, 1, c));
        c.getFactores().add(new Factor("FAC-GP-TIE", "GESTIÓN DEL TIEMPO", null, 2, c));
        c.getFactores().add(new Factor("FAC-GP-COS", "GESTIÓN DE COSTOS", null, 3, c));
        lenient().when(competenciaDAO.buscarPorId(1L)).thenReturn(Optional.of(c));
        return c;
    }

    private static FactorDTO riesgos(Integer orden) {
        return new FactorDTO(null, " fac-gp-rie ", "gestión de riesgos", "identificación y tratamiento de riesgos.", orden, 1L, null);
    }

    @Test
    void listaCompetenciasYFactoresComoDTO() {
        Competencia c = new Competencia("COMP-GP", "GESTIÓN DE PROYECTOS", "DESC");
        c.setId(1L);
        Factor f = new Factor("FAC-GP-ALC", "GESTIÓN DEL ALCANCE", null, 1, c);
        f.setId(2L);
        when(competenciaDAO.buscarTodos()).thenReturn(List.of(c));
        when(factorDAO.buscarPorCompetencia(1L)).thenReturn(List.of(f));

        assertEquals(List.of(new CompetenciaDTO(1L, "COMP-GP", "GESTIÓN DE PROYECTOS", "DESC")), gestor.listarCompetencias());
        assertEquals(List.of(new FactorDTO(2L, "FAC-GP-ALC", "GESTIÓN DEL ALCANCE", null, 1, 1L, "GESTIÓN DE PROYECTOS")),
                gestor.listarFactores(1L));
    }

    @Test
    void buscaCompetenciasYFactoresConLosFiltrosDelDao() {
        Competencia c = gestionDeProyectos();
        when(competenciaDAO.buscarPorNombre("gesti")).thenReturn(List.of(c));
        when(factorDAO.buscarPorFiltros("proyectos", null)).thenReturn(c.getFactores());

        assertEquals("COMP-GP", gestor.buscarCompetencias("gesti").getFirst().getCodigo());
        assertEquals(3, gestor.buscarFactores("proyectos", null).size());
    }

    @Test
    void registraLaCompetenciaEnMayusculas() {
        when(competenciaDAO.guardar(any())).thenReturn(true);

        assertTrue(gestor.registrarCompetencia(new CompetenciaDTO(null, " comp-neg ", "negociación", "acuerdos con clientes.")));

        ArgumentCaptor<Competencia> captor = ArgumentCaptor.forClass(Competencia.class);
        verify(competenciaDAO).guardar(captor.capture());
        assertEquals("COMP-NEG", captor.getValue().getCodigo());
        assertEquals("NEGOCIACIÓN", captor.getValue().getNombre());
        assertEquals("ACUERDOS CON CLIENTES.", captor.getValue().getDescripcion());
    }

    @Test
    void siOtroUsuarioRegistroLaCompetenciaAlMismoTiempoAvisa() {
        when(competenciaDAO.guardar(any())).thenReturn(false);
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> gestor.registrarCompetencia(new CompetenciaDTO(null, "comp-neg", "negociación", "acuerdos.")));
        assertEquals(GestorCompetencias.NO_SE_PUDO_COMPETENCIA, e.getMessage());
        assertEquals(List.of("Otro usuario registró una competencia con el código COMP-NEG o con el nombre NEGOCIACIÓN"
                + " mientras se cargaba este formulario."), e.getErrores());
    }

    @Test
    void competenciaConDatosIncompletos() {
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> gestor.registrarCompetencia(new CompetenciaDTO(null, "COMP-X", " ", null)));
        assertEquals(GestorCompetencias.CORREGIR_COMPETENCIA, e.getMessage());
        assertEquals(List.of("Debe ingresar el Nombre.", "Debe ingresar la Descripción."), e.getErrores());
        verify(competenciaDAO, never()).guardar(any());
    }

    @Test
    void competenciaConCodigoYNombreExistentes() {
        when(competenciaDAO.existeCodigo("COMP-LEA")).thenReturn(true);
        when(competenciaDAO.existeNombre("LEALTAD")).thenReturn(true);
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> gestor.registrarCompetencia(new CompetenciaDTO(null, "comp-lea", "lealtad", "compromiso con la empresa.")));
        assertEquals(GestorCompetencias.NO_SE_PUDO_COMPETENCIA, e.getMessage());
        assertEquals(List.of("Ya existe una competencia con el código COMP-LEA.", "Ya existe una competencia con el nombre LEALTAD."),
                e.getErrores());
    }

    @Test
    void competenciaConTextosLargos() {
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> gestor.registrarCompetencia(new CompetenciaDTO(null, "C".repeat(21), "N".repeat(101), "D".repeat(501))));
        assertEquals(3, e.getErrores().size());
        assertTrue(e.getErrores().getFirst().startsWith("El Código excede la longitud máxima de 20"));
        verify(competenciaDAO, never()).existeCodigo(anyString());
    }

    @Test
    void ordenesLibresDel1Al10MasElSiguienteAlMayor() {
        assertEquals(List.of(4, 5, 6, 7, 8, 9, 10), GestorCompetencias.ordenesLibres(Set.of(1, 2, 3)));
        assertEquals(List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10), GestorCompetencias.ordenesLibres(Set.of()));
        assertEquals(List.of(11), GestorCompetencias.ordenesLibres(Set.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10)));
        assertEquals(List.of(2, 3, 4, 5, 6, 7, 8, 9, 10, 16), GestorCompetencias.ordenesLibres(Set.of(1, 15)));
    }

    @Test
    void losFactoresDadosDeBajaOcupanSuNumero() {
        Competencia c = gestionDeProyectos();
        Factor viejo = new Factor("FAC-GP-VIE", "VIEJO", null, 5, c);
        viejo.setFechaBaja(LocalDateTime.now());
        c.getFactores().add(viejo);

        assertEquals(List.of(4, 6, 7, 8, 9, 10), gestor.obtenerOrdenesDisponibles(1L));
    }

    @Test
    void ordenesDeUnaCompetenciaQueNoExisteODadaDeBajaDa404() {
        Competencia c = gestionDeProyectos();
        c.setFechaBaja(LocalDateTime.now());
        when(competenciaDAO.buscarPorId(9L)).thenReturn(Optional.empty());
        assertThrows(NoSuchElementException.class, () -> gestor.obtenerOrdenesDisponibles(1L));
        assertThrows(NoSuchElementException.class, () -> gestor.obtenerOrdenesDisponibles(9L));
    }

    @Test
    void registraElFactorEnLaCompetenciaConSuOrden() {
        Competencia c = gestionDeProyectos();
        when(factorDAO.guardar(any())).thenReturn(true);

        assertTrue(gestor.registrarFactor(riesgos(4)));

        ArgumentCaptor<Factor> captor = ArgumentCaptor.forClass(Factor.class);
        verify(factorDAO).guardar(captor.capture());
        Factor f = captor.getValue();
        assertEquals("FAC-GP-RIE", f.getCodigo());
        assertEquals("GESTIÓN DE RIESGOS", f.getNombre());
        assertEquals("IDENTIFICACIÓN Y TRATAMIENTO DE RIESGOS.", f.getDescripcion());
        assertEquals(4, f.getNroOrden());
        assertSame(c, f.getCompetencia());
    }

    @Test
    void siOtroUsuarioRegistroElFactorAlMismoTiempoAvisa() {
        gestionDeProyectos();
        when(factorDAO.guardar(any())).thenReturn(false);
        ValidacionException e = assertThrows(ValidacionException.class, () -> gestor.registrarFactor(riesgos(4)));
        assertEquals(GestorCompetencias.NO_SE_PUDO_FACTOR, e.getMessage());
        assertEquals(List.of("Otro usuario registró un factor con el código FAC-GP-RIE, con el nombre GESTIÓN DE RIESGOS"
                + " o con el nro de orden 4 en la competencia GESTIÓN DE PROYECTOS mientras se cargaba este formulario."), e.getErrores());
    }

    @Test
    void factorConDatosIncompletos() {
        gestionDeProyectos();
        FactorDTO d = riesgos(null);
        d.setNombre(null);
        d.setDescripcion("");

        ValidacionException e = assertThrows(ValidacionException.class, () -> gestor.registrarFactor(d));

        assertEquals(GestorCompetencias.CORREGIR_FACTOR, e.getMessage());
        assertEquals(List.of("Debe ingresar el Nombre.", "Debe ingresar la Descripción.", "Debe seleccionar el Nro de orden."),
                e.getErrores());
        verify(factorDAO, never()).guardar(any());
    }

    @Test
    void factorSinCompetenciaNiOrdenValido() {
        FactorDTO d = riesgos(0);
        d.setIdCompetencia(null);
        ValidacionException e = assertThrows(ValidacionException.class, () -> gestor.registrarFactor(d));
        assertTrue(e.getErrores().contains("Debe seleccionar la Competencia."));
        assertTrue(e.getErrores().contains("El Nro de orden debe ser mayor que cero."));
        verify(factorDAO, never()).existeNombreEnCompetencia(anyString(), anyLong());
    }

    @Test
    void factorDeUnaCompetenciaQueNoExiste() {
        when(competenciaDAO.buscarPorId(1L)).thenReturn(Optional.empty());
        ValidacionException e = assertThrows(ValidacionException.class, () -> gestor.registrarFactor(riesgos(4)));
        assertEquals(List.of("La competencia elegida no existe o fue dada de baja."), e.getErrores());
    }

    @Test
    void factorConCodigoYNombreExistentes() {
        gestionDeProyectos();
        when(factorDAO.existeCodigo("FAC-GP-COS")).thenReturn(true);
        when(factorDAO.existeNombreEnCompetencia("GESTIÓN DE COSTOS", 1L)).thenReturn(true);
        FactorDTO d = riesgos(4);
        d.setCodigo("fac-gp-cos");
        d.setNombre("gestión de costos");

        ValidacionException e = assertThrows(ValidacionException.class, () -> gestor.registrarFactor(d));

        assertEquals(GestorCompetencias.NO_SE_PUDO_FACTOR, e.getMessage());
        assertEquals(List.of("Ya existe un factor con el código FAC-GP-COS.",
                "Ya existe un factor con el nombre GESTIÓN DE COSTOS en la competencia GESTIÓN DE PROYECTOS."), e.getErrores());
    }

    @Test
    void factorConNroDeOrdenQueYaSeOcupo() {
        gestionDeProyectos();
        ValidacionException e = assertThrows(ValidacionException.class, () -> gestor.registrarFactor(riesgos(3)));
        assertEquals(GestorCompetencias.NO_SE_PUDO_FACTOR, e.getMessage());
        assertEquals(List.of("El nro de orden 3 ya existe para la competencia GESTIÓN DE PROYECTOS: fue asignado a otro factor "
                + "mientras se cargaba este formulario. Elija otro número libre."), e.getErrores());
    }

    @Test
    void factorConTextosLargosNoConsultaSiExisten() {
        gestionDeProyectos();
        FactorDTO d = riesgos(4);
        d.setCodigo("C".repeat(21));
        d.setNombre("N".repeat(101));
        ValidacionException e = assertThrows(ValidacionException.class, () -> gestor.registrarFactor(d));
        assertEquals(GestorCompetencias.CORREGIR_FACTOR, e.getMessage());
        verify(factorDAO, never()).existeCodigo(anyString());
        verify(factorDAO, never()).existeNombreEnCompetencia(anyString(), anyLong());
    }
}
