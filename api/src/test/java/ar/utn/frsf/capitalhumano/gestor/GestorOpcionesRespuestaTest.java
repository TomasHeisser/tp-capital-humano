package ar.utn.frsf.capitalhumano.gestor;

import ar.utn.frsf.capitalhumano.dao.OpcionRespuestaDAO;
import ar.utn.frsf.capitalhumano.dominio.OpcionRespuesta;
import ar.utn.frsf.capitalhumano.dto.ItemOpcionDTO;
import ar.utn.frsf.capitalhumano.dto.OpcionRespuestaDTO;
import ar.utn.frsf.capitalhumano.excepcion.ValidacionException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GestorOpcionesRespuestaTest {

    @Mock
    private OpcionRespuestaDAO opcionRespuestaDAO;
    @InjectMocks
    private GestorOpcionesRespuesta gestor;

    private OpcionRespuesta verdaderoFalso() {
        OpcionRespuesta o = new OpcionRespuesta("VERDADERO / FALSO", null);
        o.setId(1L);
        o.agregarItem(1, "VERDADERO");
        o.agregarItem(2, "FALSO");
        return o;
    }

    // el de los wireframes de CU029
    private OpcionRespuestaDTO frecuencia(Object... ordenYDescripcion) {
        List<ItemOpcionDTO> items = new ArrayList<>();
        for (int i = 0; i < ordenYDescripcion.length; i += 2) {
            items.add(new ItemOpcionDTO(null, (Integer) ordenYDescripcion[i], (String) ordenYDescripcion[i + 1]));
        }
        return new OpcionRespuestaDTO(null, "frecuencia ", "frecuencia con la que ocurre una conducta", items);
    }

    private ValidacionException fallaAlRegistrar(OpcionRespuestaDTO datos) {
        ValidacionException e = assertThrows(ValidacionException.class, () -> gestor.registrarOpcion(datos));
        verify(opcionRespuestaDAO, never()).guardar(any());
        return e;
    }

    @Test
    void listaLosConjuntosConSusOpciones() {
        when(opcionRespuestaDAO.buscarTodos()).thenReturn(List.of(verdaderoFalso()));
        List<OpcionRespuestaDTO> r = gestor.listarOpciones();
        assertEquals(1, r.size());
        assertEquals("FALSO", r.get(0).getItems().get(1).getDescripcion());
        assertEquals(2, r.get(0).getItems().get(1).getOrden());
    }

    @Test
    void obtenerUnoExistenteOFallaCon404() {
        when(opcionRespuestaDAO.buscarPorId(1L)).thenReturn(Optional.of(verdaderoFalso()));
        when(opcionRespuestaDAO.buscarPorId(9L)).thenReturn(Optional.empty());
        assertEquals("VERDADERO / FALSO", gestor.obtenerOpcion(1L).getNombre());
        assertThrows(NoSuchElementException.class, () -> gestor.obtenerOpcion(9L));
    }

    @Test
    void buscarPasaElNombreAlDao() {
        when(opcionRespuestaDAO.buscarPorNombre("esc")).thenReturn(List.of(verdaderoFalso()));
        assertEquals(1, gestor.buscarOpciones("esc").size());
        verify(opcionRespuestaDAO).buscarPorNombre("esc");
    }

    @Test
    void siOtroUsuarioRegistroElMismoNombreAlMismoTiempoAvisa() {
        when(opcionRespuestaDAO.guardar(any())).thenReturn(false);
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> gestor.registrarOpcion(frecuencia(1, "nunca", 2, "siempre")));
        assertEquals(GestorOpcionesRespuesta.NO_SE_PUDO, e.getMessage());
        assertEquals(List.of("Otro usuario registró una opción de respuesta con el nombre FRECUENCIA mientras se cargaba este formulario."),
                e.getErrores());
    }

    @Test
    void registraEnMayusculasYConLasOpcionesOrdenadas() {
        when(opcionRespuestaDAO.existeNombre("FRECUENCIA")).thenReturn(false);
        when(opcionRespuestaDAO.guardar(any())).thenReturn(true);

        assertTrue(gestor.registrarOpcion(frecuencia(2, "a veces", 1, " nunca", 3, "siempre")));

        ArgumentCaptor<OpcionRespuesta> captor = ArgumentCaptor.forClass(OpcionRespuesta.class);
        verify(opcionRespuestaDAO).guardar(captor.capture());
        OpcionRespuesta o = captor.getValue();
        assertEquals("FRECUENCIA", o.getNombre());
        assertEquals("FRECUENCIA CON LA QUE OCURRE UNA CONDUCTA", o.getDescripcion());
        assertEquals(List.of("NUNCA", "A VECES", "SIEMPRE"), o.getItems().stream().map(i -> i.getDescripcion()).toList());
        assertEquals(List.of(1, 2, 3), o.getItems().stream().map(i -> i.getOrden()).toList());
        assertSame(o, o.getItems().getFirst().getOpcionRespuesta());
    }

    @Test
    void datosIncompletosJuntaTodasLasOmisiones() {
        OpcionRespuestaDTO d = frecuencia(1, "nunca");
        d.setDescripcion("  ");
        when(opcionRespuestaDAO.existeNombre("FRECUENCIA")).thenReturn(false);

        ValidacionException e = fallaAlRegistrar(d);

        assertEquals(GestorOpcionesRespuesta.CORREGIR, e.getMessage());
        assertEquals(List.of("Debe ingresar la Descripción.", GestorOpcionesRespuesta.MINIMO_OPCIONES), e.getErrores());
    }

    @Test
    void sinNadaPideNombreDescripcionYOpciones() {
        ValidacionException e = fallaAlRegistrar(new OpcionRespuestaDTO(null, null, null, null));
        assertEquals(3, e.getErrores().size());
        assertEquals("Debe ingresar el Nombre.", e.getErrores().getFirst());
        verify(opcionRespuestaDAO, never()).existeNombre(anyString());
    }

    @Test
    void nombreExistenteAunqueEsteDadoDeBaja() {
        when(opcionRespuestaDAO.existeNombre("FRECUENCIA")).thenReturn(true);
        ValidacionException e = fallaAlRegistrar(frecuencia(1, "nunca", 2, "siempre"));
        assertEquals(GestorOpcionesRespuesta.NO_SE_PUDO, e.getMessage());
        assertEquals(List.of("Ya existe una opción de respuesta con el nombre FRECUENCIA."), e.getErrores());
    }

    @Test
    void ordenNoConsecutivoDiceCualFalta() {
        when(opcionRespuestaDAO.existeNombre("FRECUENCIA")).thenReturn(false);
        ValidacionException e = fallaAlRegistrar(frecuencia(1, "nunca", 2, "a veces", 4, "siempre"));
        assertEquals(GestorOpcionesRespuesta.NO_SE_PUDO, e.getMessage());
        assertEquals(List.of("El orden de visualización no es consecutivo: falta el orden 3."), e.getErrores());
    }

    @Test
    void ordenQueNoArrancaEnUnoAvisaVariosFaltantes() {
        when(opcionRespuestaDAO.existeNombre("FRECUENCIA")).thenReturn(false);
        ValidacionException e = fallaAlRegistrar(frecuencia(3, "nunca", 4, "siempre"));
        assertEquals(List.of("El orden de visualización no es consecutivo: faltan los órdenes 1, 2."), e.getErrores());
    }

    @Test
    void ordenFueraDeRangoONulo() {
        when(opcionRespuestaDAO.existeNombre("FRECUENCIA")).thenReturn(false);
        ValidacionException e = fallaAlRegistrar(frecuencia(0, "nunca", null, ""));
        assertEquals(GestorOpcionesRespuesta.CORREGIR, e.getMessage());
        assertTrue(e.getErrores().contains("El Orden de visualización de la opción NUNCA debe ser un número entero entre 1 y 999."));
        assertTrue(e.getErrores().contains("El Orden de visualización de la opción sin descripción debe ser un número entero entre 1 y 999."));
        assertTrue(e.getErrores().contains("Debe ingresar la Descripción de una opción."));
        // con ordenes invalidos no se controla si son consecutivos
        assertTrue(e.getErrores().stream().noneMatch(s -> s.contains("consecutivo")));
    }

    @Test
    void descripcionRepetidaSinImportarMayusculas() {
        when(opcionRespuestaDAO.existeNombre("FRECUENCIA")).thenReturn(false);
        ValidacionException e = fallaAlRegistrar(frecuencia(1, "nunca", 2, "a veces", 3, "Nunca"));
        assertEquals(List.of("La descripción NUNCA está más de una vez en la opción de respuesta."), e.getErrores());
    }

    @Test
    void textosLargosAvisanLaLongitud() {
        OpcionRespuestaDTO d = frecuencia(1, "x".repeat(101), 2, "siempre");
        d.setNombre("n".repeat(101));
        ValidacionException e = fallaAlRegistrar(d);
        assertEquals(GestorOpcionesRespuesta.CORREGIR, e.getMessage());
        assertTrue(e.getErrores().contains("El Nombre excede la longitud máxima de 100 caracteres (tiene 101)."));
        assertTrue(e.getErrores().contains("La Descripción de la opción de orden 1 excede la longitud máxima de 100 caracteres (tiene 101)."));
        // con el nombre demasiado largo no se pregunta si existe
        verify(opcionRespuestaDAO, never()).existeNombre(anyString());
    }

    @Test
    void ignoraItemsNulos() {
        OpcionRespuestaDTO d = frecuencia(1, "nunca", 2, "siempre");
        d.getItems().add(null);
        when(opcionRespuestaDAO.existeNombre("FRECUENCIA")).thenReturn(false);
        when(opcionRespuestaDAO.guardar(any())).thenReturn(true);
        assertTrue(gestor.registrarOpcion(d));
    }
}
