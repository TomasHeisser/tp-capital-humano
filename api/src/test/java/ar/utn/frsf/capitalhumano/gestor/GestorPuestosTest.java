package ar.utn.frsf.capitalhumano.gestor;

import ar.utn.frsf.capitalhumano.dao.CompetenciaDAO;
import ar.utn.frsf.capitalhumano.dao.EmpresaDAO;
import ar.utn.frsf.capitalhumano.dao.PuestoDAO;
import ar.utn.frsf.capitalhumano.dominio.Competencia;
import ar.utn.frsf.capitalhumano.dominio.CompetenciaRequerida;
import ar.utn.frsf.capitalhumano.dominio.Empresa;
import ar.utn.frsf.capitalhumano.dominio.Puesto;
import ar.utn.frsf.capitalhumano.dto.CompetenciaRequeridaDTO;
import ar.utn.frsf.capitalhumano.dto.EmpresaDTO;
import ar.utn.frsf.capitalhumano.dto.FiltroPuestoDTO;
import ar.utn.frsf.capitalhumano.dto.PuestoAltaDTO;
import ar.utn.frsf.capitalhumano.dto.PuestoDTO;
import ar.utn.frsf.capitalhumano.excepcion.ValidacionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GestorPuestosTest {

    @Mock
    private PuestoDAO puestoDAO;
    @Mock
    private EmpresaDAO empresaDAO;
    @Mock
    private CompetenciaDAO competenciaDAO;
    @InjectMocks
    private GestorPuestos gestor;

    @BeforeEach
    void empresas() {
        lenient().when(empresaDAO.buscarPorId(1L)).thenReturn(Optional.of(tecnosur()));
    }

    private static Empresa tecnosur() {
        Empresa e = new Empresa("TECNOSUR S.A.");
        e.setId(1L);
        return e;
    }

    private Competencia competencia(long id, String nombre) {
        Competencia c = new Competencia("COMP-" + id, nombre, null);
        c.setId(id);
        lenient().when(competenciaDAO.buscarPorId(id)).thenReturn(Optional.of(c));
        return c;
    }

    private static CompetenciaRequeridaDTO req(Long id, String pond) {
        return new CompetenciaRequeridaDTO(id, null, pond == null ? null : new BigDecimal(pond));
    }

    // el del wireframe de CU009
    private PuestoAltaDTO desarrollador(CompetenciaRequeridaDTO... competencias) {
        return new PuestoAltaDTO(" dev-jr-05 ", "desarrollador java semi senior",
                "desarrollo de aplicaciones java.", 1L, new ArrayList<>(List.of(competencias)));
    }

    private ValidacionException fallaAlRegistrar(PuestoAltaDTO datos) {
        ValidacionException e = assertThrows(ValidacionException.class, () -> gestor.registrarPuesto(datos));
        verify(puestoDAO, never()).guardar(any());
        return e;
    }

    @Test
    void buscaYDevuelveLasFilasDeLaGrilla() {
        Puesto p = new Puesto("DEV-JR-01", "DESARROLLADOR JAVA JUNIOR", null, tecnosur());
        p.setId(1L);
        when(puestoDAO.buscarPorFiltros(null, "java", null)).thenReturn(List.of(p));

        List<PuestoDTO> r = gestor.buscarPuestos(new FiltroPuestoDTO(null, "java", null));

        assertEquals(List.of(new PuestoDTO(1L, "DEV-JR-01", "DESARROLLADOR JAVA JUNIOR", "TECNOSUR S.A.")), r);
    }

    @Test
    void sinCriterioNoBusca() {
        var e = assertThrows(ValidacionException.class, () -> gestor.buscarPuestos(new FiltroPuestoDTO(" ", null, "")));
        assertEquals("Debe ingresar al menos un criterio de búsqueda", e.getMessage());
        assertThrows(ValidacionException.class, () -> gestor.buscarPuestos(null));
        verifyNoInteractions(puestoDAO);
    }

    @Test
    void listaLasEmpresas() {
        when(empresaDAO.buscarTodos()).thenReturn(List.of(tecnosur()));
        assertEquals(List.of(new EmpresaDTO(1L, "TECNOSUR S.A.")), gestor.listarEmpresas());
    }

    @Test
    void registraElPuestoEnMayusculasConSusCompetencias() {
        Competencia java = competencia(3, "PROGRAMACIÓN JAVA");
        Competencia lealtad = competencia(2, "LEALTAD");
        when(empresaDAO.buscarPorId(1L)).thenReturn(Optional.of(tecnosur()));
        when(puestoDAO.guardar(any())).thenReturn(true);

        assertTrue(gestor.registrarPuesto(desarrollador(req(3L, "6"), req(2L, "7.5"))));

        ArgumentCaptor<Puesto> captor = ArgumentCaptor.forClass(Puesto.class);
        verify(puestoDAO).guardar(captor.capture());
        verify(empresaDAO, times(1)).buscarPorId(1L);
        Puesto p = captor.getValue();
        assertEquals("DEV-JR-05", p.getCodigo());
        assertEquals("DESARROLLADOR JAVA SEMI SENIOR", p.getNombre());
        assertEquals("DESARROLLO DE APLICACIONES JAVA.", p.getDescripcion());
        assertEquals("TECNOSUR S.A.", p.getEmpresa().getNombre());
        List<CompetenciaRequerida> reqs = p.getCompetenciasRequeridas();
        assertEquals(List.of(java, lealtad), reqs.stream().map(CompetenciaRequerida::getCompetencia).toList());
        assertEquals(new BigDecimal("7.5"), reqs.get(1).getPonderacion());
        assertSame(p, reqs.getFirst().getPuesto());
    }

    @Test
    void datosIncompletosJuntaTodasLasOmisiones() {
        PuestoAltaDTO d = new PuestoAltaDTO("DEV-JR-01", " ", null, null, null);

        ValidacionException e = fallaAlRegistrar(d);

        assertEquals(GestorPuestos.CORREGIR, e.getMessage());
        assertEquals(List.of("Debe ingresar el Nombre del puesto.", "Debe ingresar la Descripción.",
                "Debe seleccionar la Empresa.", GestorPuestos.SIN_COMPETENCIAS), e.getErrores().subList(0, 4));
    }

    @Test
    void codigoYNombreExistentesAunqueEsteDadoDeBaja() {
        competencia(1, "GESTIÓN DE PROYECTOS");
        when(puestoDAO.existeCodigo("LP-02")).thenReturn(true);
        when(puestoDAO.existeNombre("LÍDER DE PROYECTO")).thenReturn(true);
        when(empresaDAO.buscarPorId(2L)).thenReturn(Optional.of(new Empresa("LOGÍSTICA DEL LITORAL")));
        PuestoAltaDTO d = new PuestoAltaDTO("lp-02", "líder de proyecto", "coordina equipos de desarrollo.", 2L,
                List.of(req(1L, "7")));

        ValidacionException e = fallaAlRegistrar(d);

        assertEquals(GestorPuestos.NO_SE_PUDO, e.getMessage());
        assertEquals(List.of("Ya existe un puesto con el código LP-02.", "Ya existe un puesto con el nombre LÍDER DE PROYECTO."),
                e.getErrores());
    }

    @Test
    void competenciaRepetidaYPonderacionFueraDeRango() {
        competencia(3, "PROGRAMACIÓN JAVA");
        competencia(1, "GESTIÓN DE PROYECTOS");
        competencia(2, "LEALTAD");

        ValidacionException e = fallaAlRegistrar(desarrollador(req(3L, "6"), req(1L, "4"), req(2L, "7"), req(2L, "12"), req(2L, "-1")));

        assertEquals(GestorPuestos.NO_SE_PUDO, e.getMessage());
        assertEquals(List.of("La competencia LEALTAD ya fue agregada: cada competencia puede existir una sola vez por puesto.",
                GestorPuestos.FUERA_DE_RANGO), e.getErrores());
    }

    @Test
    void ponderacionVaciaOConMasDeDosDecimales() {
        competencia(3, "PROGRAMACIÓN JAVA");
        competencia(1, "GESTIÓN DE PROYECTOS");

        ValidacionException e = fallaAlRegistrar(desarrollador(req(3L, null), req(1L, "4.125")));

        assertEquals(List.of("Debe ingresar la Ponderación de la competencia PROGRAMACIÓN JAVA.",
                "La ponderación de la competencia GESTIÓN DE PROYECTOS admite hasta 2 decimales."), e.getErrores());
    }

    @Test
    void competenciaSinElegirOQueNoExisteODadaDeBaja() {
        Competencia vieja = competencia(7, "VIEJA");
        vieja.setFechaBaja(LocalDateTime.now());
        when(competenciaDAO.buscarPorId(9L)).thenReturn(Optional.empty());

        ValidacionException e = fallaAlRegistrar(desarrollador(req(null, "5"), req(9L, "5"), req(7L, "5")));

        assertTrue(e.getErrores().contains("Debe seleccionar la Competencia de cada característica."));
        assertEquals(2, e.getErrores().stream().filter(s -> s.equals("La competencia elegida no existe o fue dada de baja.")).count());
    }

    @Test
    void textosLargosAvisanLaLongitudYNoConsultanSiExisten() {
        competencia(3, "PROGRAMACIÓN JAVA");
        PuestoAltaDTO d = desarrollador(req(3L, "6"));
        d.setCodigo("C".repeat(21));
        d.setNombre("N".repeat(101));
        d.setDescripcion("D".repeat(501));

        ValidacionException e = fallaAlRegistrar(d);

        assertEquals(GestorPuestos.CORREGIR, e.getMessage());
        assertEquals(3, e.getErrores().size());
        assertTrue(e.getErrores().getFirst().startsWith("El Código excede la longitud máxima de 20"));
        verify(puestoDAO, never()).existeCodigo(anyString());
        verify(puestoDAO, never()).existeNombre(anyString());
    }

    @Test
    void empresaQueNoExisteVaAlPanelConLosDemasErrores() {
        competencia(3, "PROGRAMACIÓN JAVA");
        when(empresaDAO.buscarPorId(1L)).thenReturn(Optional.empty());
        ValidacionException e = fallaAlRegistrar(desarrollador(req(3L, "6"), req(3L, "11")));
        assertEquals(GestorPuestos.NO_SE_PUDO, e.getMessage());
        assertEquals(List.of("La empresa elegida no existe.",
                "La competencia PROGRAMACIÓN JAVA ya fue agregada: cada competencia puede existir una sola vez por puesto.",
                GestorPuestos.FUERA_DE_RANGO), e.getErrores());
    }

    @Test
    void siOtroUsuarioLoRegistroAlMismoTiempoGuardarDaFalseYAvisa() {
        competencia(3, "PROGRAMACIÓN JAVA");
        when(puestoDAO.guardar(any())).thenReturn(false);
        ValidacionException e = assertThrows(ValidacionException.class, () -> gestor.registrarPuesto(desarrollador(req(3L, "6"))));
        assertEquals(GestorPuestos.NO_SE_PUDO, e.getMessage());
        assertEquals(List.of("Otro usuario registró un puesto con el código DEV-JR-05 o con el nombre DESARROLLADOR JAVA SEMI SENIOR"
                + " mientras se cargaba este formulario."), e.getErrores());
    }
}
