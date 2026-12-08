package ar.utn.frsf.capitalhumano.gestor;

import ar.utn.frsf.capitalhumano.dao.CandidatoDAO;
import ar.utn.frsf.capitalhumano.dominio.Candidato;
import ar.utn.frsf.capitalhumano.dominio.Genero;
import ar.utn.frsf.capitalhumano.dominio.TipoDocumento;
import ar.utn.frsf.capitalhumano.dto.AvanceImportacionDTO;
import ar.utn.frsf.capitalhumano.dto.ResultadoImportacionDTO;
import ar.utn.frsf.capitalhumano.excepcion.ImportacionCanceladaException;
import ar.utn.frsf.capitalhumano.excepcion.NegocioException;
import ar.utn.frsf.capitalhumano.excepcion.ValidacionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GestorImportacionCandidatosTest {

    private static final String ENCABEZADO = "Nro candidato;Apellido;Nombre;Nro documento;Tipo documento;"
            + "Fecha de nacimiento;Género;Nacionalidad;Email;Escolaridad;Eliminado";

    @Mock
    private CandidatoDAO candidatoDAO;
    @InjectMocks
    private GestorImportacionCandidatos gestor;

    private final List<Candidato> enLaBase = new ArrayList<>();

    @BeforeEach
    void base() {
        lenient().when(candidatoDAO.buscarTodos()).thenReturn(enLaBase);
        lenient().when(candidatoDAO.guardar(any())).thenReturn(true);
        lenient().when(candidatoDAO.actualizar(any())).thenReturn(true);
    }

    private Candidato existente(long id, long nro, String apellido, TipoDocumento tipo, String doc) {
        Candidato c = new Candidato();
        c.setId(id);
        c.setNroCandidato(nro);
        c.setApellido(apellido);
        c.setNombre("X");
        c.setTipoDocumento(tipo);
        c.setNroDocumento(doc);
        enLaBase.add(c);
        return c;
    }

    private static InputStream csv(String... filas) {
        return new ByteArrayInputStream((ENCABEZADO + "\n" + String.join("\n", filas)).getBytes(StandardCharsets.UTF_8));
    }

    private static String fila(long nro, String apellido, String doc, String eliminado) {
        return nro + ";" + apellido + ";ana;" + doc + ";DNI;1990-01-31;M;argentina;ana@correo.com;secundario completo;" + eliminado;
    }

    @Test
    void elCsvDeEjemploDelRepoDa12Creados3Actualizados1EliminadoY1ConError() throws IOException {
        // los cuatro del seed que aparecen en el archivo
        existente(18, 1008, "ACOSTA", TipoDocumento.DNI, "33444555");
        existente(19, 1009, "PEREYRA", TipoDocumento.DNI, "36777888");
        existente(20, 1010, "ROMERO", TipoDocumento.LC, "29111000");
        Candidato molina = existente(22, 1012, "MOLINA", TipoDocumento.DNI, "34222111");

        ResultadoImportacionDTO r;
        try (InputStream in = Files.newInputStream(Path.of("../db/candidatos.csv"))) {
            r = gestor.importar(in);
        }

        assertEquals(12, r.getCreados());
        assertEquals(3, r.getActualizados());
        assertEquals(1, r.getEliminados());
        assertEquals(List.of("Fila 9: fecha de nacimiento inválida (2001-13-40)"), r.getFilasConError());
        assertNotNull(molina.getFechaBaja());
        assertEquals("POSGRADO COMPLETO", enLaBase.getFirst().getEscolaridad());
        verify(candidatoDAO, times(12)).guardar(any());
        verify(candidatoDAO, times(4)).actualizar(any());
    }

    @Test
    void creaUnCandidatoNuevoEnMayusculas() {
        ResultadoImportacionDTO r = gestor.importar(csv(fila(2001, " pérez ", "30111222", "False")));

        assertEquals(1, r.getCreados());
        ArgumentCaptor<Candidato> captor = ArgumentCaptor.forClass(Candidato.class);
        verify(candidatoDAO).guardar(captor.capture());
        Candidato c = captor.getValue();
        assertEquals(2001L, c.getNroCandidato());
        assertEquals("PÉREZ", c.getApellido());
        assertEquals("ANA", c.getNombre());
        assertEquals(TipoDocumento.DNI, c.getTipoDocumento());
        assertEquals(LocalDate.of(1990, 1, 31), c.getFechaNacimiento());
        assertEquals(Genero.M, c.getGenero());
        assertEquals("ARGENTINA", c.getNacionalidad());
        assertEquals("ana@correo.com", c.getEmail());
        assertEquals("SECUNDARIO COMPLETO", c.getEscolaridad());
        assertNull(c.getFechaBaja());
    }

    @Test
    void losOpcionalesVaciosQuedanEnNull() {
        gestor.importar(csv("2002;LOPEZ;ANA;30111333;LE;;;;;;false"));
        ArgumentCaptor<Candidato> captor = ArgumentCaptor.forClass(Candidato.class);
        verify(candidatoDAO).guardar(captor.capture());
        Candidato c = captor.getValue();
        assertNull(c.getFechaNacimiento());
        assertNull(c.getGenero());
        assertNull(c.getNacionalidad());
        assertNull(c.getEmail());
        assertNull(c.getEscolaridad());
    }

    @Test
    void unArchivoQueNoEsCsvNoImportaNada() {
        InputStream xlsx = new ByteArrayInputStream(new byte[]{'P', 'K', 3, 4, 20, 0, 6, 0, '\n', 1, 2});
        ValidacionException e = assertThrows(ValidacionException.class, () -> gestor.importar(xlsx));
        assertEquals(GestorImportacionCandidatos.NO_SE_PUDO, e.getMessage());
        assertEquals(List.of(GestorImportacionCandidatos.NO_ES_CSV, GestorImportacionCandidatos.SIN_ENCABEZADO), e.getErrores());
        verifyNoInteractions(candidatoDAO);
    }

    @Test
    void sinElEncabezadoCompletoAvisaLas11Columnas() {
        InputStream in = new ByteArrayInputStream("1001;GOMEZ;MARIA\n".getBytes(StandardCharsets.UTF_8));
        ValidacionException e = assertThrows(ValidacionException.class, () -> gestor.importar(in));
        assertEquals(List.of(GestorImportacionCandidatos.SIN_ENCABEZADO), e.getErrores());
    }

    @Test
    void archivoVacio() {
        ValidacionException e = assertThrows(ValidacionException.class, () -> gestor.importar(InputStream.nullInputStream()));
        assertEquals(List.of(GestorImportacionCandidatos.VACIO), e.getErrores());
        ValidacionException e2 = assertThrows(ValidacionException.class,
                () -> gestor.importar(new ByteArrayInputStream("\n  \n".getBytes(StandardCharsets.UTF_8))));
        assertEquals(List.of(GestorImportacionCandidatos.VACIO), e2.getErrores());
    }

    @Test
    void aceptaEncabezadoConBomSinTildesYEnMayusculasYSalteaLineasEnBlanco() {
        String texto = "﻿NRO CANDIDATO;APELLIDO;NOMBRE;NRO DOCUMENTO;TIPO DOCUMENTO;FECHA DE NACIMIENTO;GENERO;"
                + "NACIONALIDAD;EMAIL;ESCOLARIDAD;ELIMINADO\r\n\r\n" + fila(2003, "RUIZ", "30111444", "FALSE") + "\r\n";
        ResultadoImportacionDTO r = gestor.importar(new ByteArrayInputStream(texto.getBytes(StandardCharsets.UTF_8)));
        assertEquals(1, r.getCreados());
        assertTrue(r.getFilasConError().isEmpty());
    }

    @Test
    void leeElCsvQueGuardaExcelEnWindows1252() {
        String texto = ENCABEZADO + "\n" + fila(2004, "MUÑOZ", "30111555", "False");
        ResultadoImportacionDTO r = gestor.importar(new ByteArrayInputStream(texto.getBytes(Charset.forName("windows-1252"))));
        assertEquals(1, r.getCreados());
        ArgumentCaptor<Candidato> captor = ArgumentCaptor.forClass(Candidato.class);
        verify(candidatoDAO).guardar(captor.capture());
        assertEquals("MUÑOZ", captor.getValue().getApellido());
    }

    @Test
    void filaConColumnasDeMenosSeSalteaYSigue() {
        ResultadoImportacionDTO r = gestor.importar(csv("2005;SOLO;TRES", fila(2006, "BIEN", "30111666", "False")));
        assertEquals(1, r.getCreados());
        assertEquals(List.of("Fila 1: tiene 3 columnas (se esperaban 11)"), r.getFilasConError());
    }

    @Test
    void juntaTodosLosProblemasDeUnaFila() {
        ResultadoImportacionDTO r = gestor.importar(csv(
                "abc;;NOMBRE;;XX;31/12/1990;Z;" + "N".repeat(101) + ";sin-arroba;;quizas",
                "-5;" + "A".repeat(101) + ";N;1;DNI;;;;;;true",
                ";A;N;1;;;;;;;true"));
        assertEquals(0, r.getCreados() + r.getActualizados() + r.getEliminados());
        assertEquals("Fila 1: nro de candidato inválido (abc); falta el apellido; falta el nro de documento; "
                + "tipo de documento inválido (XX); fecha de nacimiento inválida (31/12/1990); género inválido (Z); "
                + "la nacionalidad supera los 100 caracteres; email inválido (sin-arroba); "
                + "el campo Eliminado debe ser True o False (quizas)", r.getFilasConError().get(0));
        assertEquals("Fila 2: nro de candidato inválido (-5); el apellido supera los 100 caracteres", r.getFilasConError().get(1));
        assertEquals("Fila 3: falta el nro de candidato; falta el tipo de documento", r.getFilasConError().get(2));
        verify(candidatoDAO, never()).guardar(any());
    }

    @Test
    void actualizaElExistenteYLoReactivaSiEstabaDadoDeBaja() {
        Candidato c = existente(30, 2007, "VIEJO", TipoDocumento.DNI, "30111777");
        c.setFechaBaja(LocalDateTime.of(2026, 1, 1, 10, 0));

        ResultadoImportacionDTO r = gestor.importar(csv(fila(2007, "NUEVO", "30111777", "False")));

        assertEquals(1, r.getActualizados());
        assertEquals("NUEVO", c.getApellido());
        assertNull(c.getFechaBaja());
        verify(candidatoDAO).actualizar(c);
    }

    @Test
    void eliminadoTrueDaDeBajaYSiYaEstabaConservaLaFecha() {
        Candidato activo = existente(31, 2008, "ACTIVO", TipoDocumento.DNI, "30111888");
        Candidato deBaja = existente(32, 2009, "DE BAJA", TipoDocumento.DNI, "30111999");
        LocalDateTime antes = LocalDateTime.of(2026, 1, 1, 10, 0);
        deBaja.setFechaBaja(antes);

        ResultadoImportacionDTO r = gestor.importar(csv(
                fila(2008, "ACTIVO", "30111888", "True"),
                fila(2009, "DE BAJA", "30111999", "true")));

        assertEquals(2, r.getEliminados());
        assertEquals(0, r.getActualizados());
        assertNotNull(activo.getFechaBaja());
        assertEquals(antes, deBaja.getFechaBaja());
    }

    @Test
    void eliminadoDeUnoQueNoExistiaSeGuardaDadoDeBaja() {
        ResultadoImportacionDTO r = gestor.importar(csv(fila(2010, "NUNCA ESTUVO", "30112000", "True")));
        assertEquals(1, r.getEliminados());
        assertEquals(0, r.getCreados());
        ArgumentCaptor<Candidato> captor = ArgumentCaptor.forClass(Candidato.class);
        verify(candidatoDAO).guardar(captor.capture());
        assertNotNull(captor.getValue().getFechaBaja());
    }

    @Test
    void elDocumentoNoPuedeSerDeOtroCandidato() {
        existente(33, 2011, "DUENIO", TipoDocumento.DNI, "30112111");

        ResultadoImportacionDTO r = gestor.importar(csv(
                fila(2012, "OTRO", "30112111", "False"),
                fila(2013, "PRIMERO", "30112222", "False"),
                fila(2014, "SEGUNDO", "30112222", "False")));

        assertEquals(1, r.getCreados());
        assertEquals(List.of("Fila 1: el documento DNI 30112111 ya pertenece al candidato 2011",
                "Fila 3: el documento DNI 30112222 ya pertenece al candidato 2013"), r.getFilasConError());
    }

    @Test
    void elMismoNroDosVecesEnElArchivoActualizaElQueSeCreoAntes() {
        ResultadoImportacionDTO r = gestor.importar(csv(
                fila(2015, "PRIMERA VEZ", "30112333", "False"),
                fila(2015, "SEGUNDA VEZ", "30112444", "False")));
        assertEquals(1, r.getCreados());
        assertEquals(1, r.getActualizados());
        ArgumentCaptor<Candidato> captor = ArgumentCaptor.forClass(Candidato.class);
        verify(candidatoDAO).actualizar(captor.capture());
        assertEquals("SEGUNDA VEZ", captor.getValue().getApellido());
        assertEquals("30112444", captor.getValue().getNroDocumento());
    }

    @Test
    void siNoSePuedeLeerElArchivoTiraUncheckedIOException() {
        InputStream roto = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("disco");
            }
        };
        assertThrows(java.io.UncheckedIOException.class, () -> gestor.importar(roto));
    }

    // csv grande armado aca (no en db/): n filas validas con nros desde 5000
    private static InputStream csvGrande(int n) {
        return csv(IntStream.rangeClosed(1, n).mapToObj(i -> fila(5000 + i, "GRANDE", String.valueOf(40000000 + i), "False"))
                .toArray(String[]::new));
    }

    @Test
    void conIdVaDejandoElAvanceFilaPorFilaYAlTerminarYaNoEstaEnCurso() {
        List<AvanceImportacionDTO> vistos = new ArrayList<>();
        when(candidatoDAO.guardar(any())).thenAnswer(inv -> {
            vistos.add(gestor.obtenerAvance("imp-1").orElseThrow());
            return true;
        });

        ResultadoImportacionDTO r = gestor.importar(csvGrande(3000), "imp-1");

        assertEquals(3000, r.getCreados());
        assertEquals(3000, vistos.size());
        assertEquals(new AvanceImportacionDTO(0, 3000), vistos.getFirst());
        assertEquals(new AvanceImportacionDTO(2999, 3000), vistos.getLast());
        assertTrue(gestor.obtenerAvance("imp-1").isEmpty());
    }

    @Test
    void cancelarAMitadDeUnCsvGrandeCortaEnLaFilaSiguienteYTiraLaExcepcionParaElRollback() {
        int[] guardados = {0};
        when(candidatoDAO.guardar(any())).thenAnswer(inv -> {
            if (++guardados[0] == 1500) gestor.cancelar("imp-2");
            return true;
        });

        ImportacionCanceladaException e = assertThrows(ImportacionCanceladaException.class,
                () -> gestor.importar(csvGrande(3000), "imp-2"));

        assertEquals(GestorImportacionCandidatos.CANCELADA, e.getMessage());
        verify(candidatoDAO, times(1500)).guardar(any());
        assertTrue(gestor.obtenerAvance("imp-2").isEmpty());
    }

    @Test
    void cancelarDespuesDeLaUltimaFilaTambienCortaAntesDelCommit() {
        when(candidatoDAO.guardar(any())).thenAnswer(inv -> gestor.cancelar("imp-3"));

        assertThrows(ImportacionCanceladaException.class, () -> gestor.importar(csv(fila(2101, "UNA", "30113000", "False")), "imp-3"));
    }

    @Test
    void cancelarSinImportacionEnCursoDevuelveFalseYNoQuedaMarcado() {
        // no existe o el archivo todavia se esta subiendo: no se guarda nada (la pantalla reintenta)
        assertFalse(gestor.cancelar("imp-4"));

        ResultadoImportacionDTO r = gestor.importar(csvGrande(10), "imp-4");

        assertEquals(10, r.getCreados());
        assertTrue(gestor.obtenerAvance("imp-4").isEmpty());
    }

    @Test
    void cancelarUnaImportacionQueYaTerminoDevuelveFalse() {
        gestor.importar(csvGrande(5), "imp-5");

        assertFalse(gestor.cancelar("imp-5"));
        assertTrue(gestor.obtenerAvance("imp-5").isEmpty());
    }

    @Test
    void cancelarDuranteLaImportacionDevuelveTrue() {
        boolean[] cancelo = {false};
        when(candidatoDAO.guardar(any())).thenAnswer(inv -> {
            cancelo[0] = gestor.cancelar("imp-6");
            return true;
        });

        assertThrows(ImportacionCanceladaException.class, () -> gestor.importar(csvGrande(3), "imp-6"));
        assertTrue(cancelo[0]);
    }

    @Test
    void siOtroUsuarioGuardoElMismoCandidatoAlMismoTiempoCortaConUnMensajeClaro() {
        when(candidatoDAO.guardar(any())).thenReturn(true, false);

        NegocioException e = assertThrows(NegocioException.class, () -> gestor.importar(csvGrande(3)));

        assertEquals(GestorImportacionCandidatos.NO_SE_PUDO, e.getMessage());
        assertEquals(List.of(String.format(GestorImportacionCandidatos.SIMULTANEA, 5002)), e.getErrores());
        verify(candidatoDAO, times(2)).guardar(any());
    }

    @Test
    void siNoSePudoActualizarTambienCorta() {
        existente(1L, 2101, "VIEJO", TipoDocumento.DNI, "30113000");
        when(candidatoDAO.actualizar(any())).thenReturn(false);

        NegocioException e = assertThrows(NegocioException.class,
                () -> gestor.importar(csv(fila(2101, "NUEVO", "30113000", "False"))));

        assertEquals(List.of(String.format(GestorImportacionCandidatos.SIMULTANEA, 2101)), e.getErrores());
    }

    @Test
    void sinImportacionEnCursoNoHayAvance() {
        assertTrue(gestor.obtenerAvance("no-existe").isEmpty());
    }
}
