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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Importa candidatos desde el csv del sistema de gestion de candidatos y CV (CU006).
 * La clave es el nro de candidato: si no existe se crea, si existe se actualiza y con
 * Eliminado = True se da de baja (baja logica). Las filas con problemas se saltean y se informan.
 */
@Service
public class GestorImportacionCandidatos {

    static final String NO_SE_PUDO = "No se pudo importar el archivo:";
    static final String NO_ES_CSV = "El archivo debe ser .csv separado por punto y coma (;).";
    static final String SIN_ENCABEZADO = "La primera fila debe contener los nombres de las 11 columnas.";
    static final String VACIO = "El archivo está vacío.";
    static final String CANCELADA = "Se canceló la importación: no se importó ningún candidato.";
    static final String SIMULTANEA = "Otro usuario importó o modificó el candidato %d mientras se importaba este archivo. "
            + "No se importó ningún candidato: vuelva a intentarlo.";

    // columnas en el orden del enunciado (se comparan sin tildes ni mayusculas)
    static final List<String> COLUMNAS = List.of("nro candidato", "apellido", "nombre", "nro documento",
            "tipo documento", "fecha de nacimiento", "genero", "nacionalidad", "email", "escolaridad", "eliminado");

    private static final Locale ES = Locale.forLanguageTag("es-AR");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

    private final CandidatoDAO candidatoDAO;

    // importaciones en curso por id (lo elige la pantalla), para la barra de avance y para cancelar
    private final Map<String, Importacion> enCurso = new ConcurrentHashMap<>();

    public GestorImportacionCandidatos(CandidatoDAO candidatoDAO) {
        this.candidatoDAO = candidatoDAO;
    }

    /**
     * Lee el csv (con encabezado y columnas separadas por ";") y crea, actualiza o da de baja
     * cada candidato. Si el archivo no tiene el formato esperado no importa nada (M04).
     */
    @Transactional
    public ResultadoImportacionDTO importar(InputStream csv) {
        return importar(csv, null);
    }

    /**
     * Igual que importar(csv), pero va dejando cuantas filas lleva para obtenerAvance(id) y se
     * puede cancelar con cancelar(id). Al cancelar tira ImportacionCanceladaException y la
     * transaccion deshace todo, asi no queda nada importado a medias.
     */
    @Transactional
    public ResultadoImportacionDTO importar(InputStream csv, String idImportacion) {
        Importacion importacion = empezar(idImportacion);
        try {
            return procesarArchivo(csv, importacion);
        } finally {
            if (idImportacion != null) enCurso.remove(idImportacion);
        }
    }

    /** Filas procesadas y total de una importacion en curso (vacio si no hay ninguna con ese id). */
    public Optional<AvanceImportacionDTO> obtenerAvance(String idImportacion) {
        return Optional.ofNullable(enCurso.get(idImportacion))
                .filter(i -> !i.cancelada)
                .map(i -> new AvanceImportacionDTO(i.procesadas, i.total));
    }

    /**
     * Marca la importacion para que se corte en la fila siguiente. Devuelve false si no hay
     * ninguna en curso con ese id (no existe, ya termino o el archivo todavia se esta subiendo:
     * en ese caso la pantalla vuelve a pedir el cancelar hasta que arranque o termine).
     */
    public boolean cancelar(String idImportacion) {
        Importacion importacion = enCurso.get(idImportacion);
        if (importacion == null) {
            return false;
        }
        importacion.cancelada = true;
        return true;
    }

    private ResultadoImportacionDTO procesarArchivo(InputStream csv, Importacion importacion) {
        List<String> lineas = leerLineas(csv);
        controlarFormato(lineas);
        importacion.total = (int) lineas.stream().skip(1).filter(l -> !l.isBlank()).count();

        // se cargan todos una vez y se buscan en memoria, tambien los dados de baja: el nro de
        // candidato y el documento son unicos en la base aunque el candidato este dado de baja
        List<Candidato> existentes = candidatoDAO.buscarTodos();
        Map<Long, Candidato> porNro = existentes.stream()
                .collect(Collectors.toMap(Candidato::getNroCandidato, Function.identity(), (a, b) -> a, HashMap::new));
        Map<String, Candidato> porDocumento = existentes.stream()
                .collect(Collectors.toMap(GestorImportacionCandidatos::documento, Function.identity(), (a, b) -> a, HashMap::new));

        int creados = 0;
        int actualizados = 0;
        int eliminados = 0;
        List<String> errores = new ArrayList<>();
        // la fila 1 es la primera despues del encabezado
        for (int i = 1; i < lineas.size(); i++) {
            if (lineas.get(i).isBlank()) {
                continue;
            }
            controlarCancelacion(importacion);
            try {
                Candidato leido = procesarFila(lineas.get(i).split(";", -1));
                Candidato existente = porNro.get(leido.getNroCandidato());
                Candidato delDocumento = porDocumento.get(documento(leido));
                if (delDocumento != null && delDocumento != existente) {
                    throw new FilaInvalida("el documento " + leido.getTipoDocumento() + " " + leido.getNroDocumento()
                            + " ya pertenece al candidato " + delDocumento.getNroCandidato());
                }
                Candidato c;
                if (existente == null) {
                    c = leido;
                    controlarGuardado(candidatoDAO.guardar(c), c);
                    if (c.getFechaBaja() == null) creados++;
                } else {
                    porDocumento.remove(documento(existente));
                    c = copiarDatos(leido, existente);
                    controlarGuardado(candidatoDAO.actualizar(c), c);
                    if (c.getFechaBaja() == null) actualizados++;
                }
                if (c.getFechaBaja() != null) eliminados++;
                porNro.put(c.getNroCandidato(), c);
                porDocumento.put(documento(c), c);
            } catch (FilaInvalida e) {
                errores.add("Fila " + i + ": " + e.getMessage());
            }
            importacion.procesadas++;
        }
        // por si cancelaron justo despues de la ultima fila (todavia no se hizo el commit)
        controlarCancelacion(importacion);
        return new ResultadoImportacionDTO(creados, actualizados, eliminados, errores);
    }

    /**
     * Valida una fila y arma el candidato leido (todavia sin guardar). Con Eliminado = True
     * viene con la fecha de baja puesta. Si la fila tiene problemas los junta en un solo mensaje.
     */
    private Candidato procesarFila(String[] col) {
        if (col.length != COLUMNAS.size()) {
            throw new FilaInvalida("tiene " + col.length + " columnas (se esperaban " + COLUMNAS.size() + ")");
        }
        List<String> problemas = new ArrayList<>();
        Candidato c = new Candidato();
        String textoNro = col[0].trim();
        try {
            c.setNroCandidato(Long.valueOf(textoNro));
            if (c.getNroCandidato() <= 0) problemas.add("nro de candidato inválido (" + textoNro + ")");
        } catch (NumberFormatException e) {
            problemas.add(textoNro.isEmpty() ? "falta el nro de candidato" : "nro de candidato inválido (" + textoNro + ")");
        }
        c.setApellido(obligatorio(col[1], "el apellido", 100, problemas));
        c.setNombre(obligatorio(col[2], "el nombre", 100, problemas));
        c.setNroDocumento(obligatorio(col[3], "el nro de documento", 20, problemas));
        c.setTipoDocumento(enumerado(col[4], TipoDocumento.class, "tipo de documento", problemas));
        c.setFechaNacimiento(fecha(col[5], problemas));
        c.setGenero(col[6].isBlank() ? null : enumerado(col[6], Genero.class, "género", problemas));
        c.setNacionalidad(opcional(col[7], "la nacionalidad", 100, problemas));
        String email = col[8].trim();
        if (!email.isEmpty() && (email.length() > 100 || !email.contains("@"))) {
            problemas.add("email inválido (" + email + ")");
        }
        c.setEmail(email.isEmpty() ? null : email);
        c.setEscolaridad(opcional(col[9], "la escolaridad", 100, problemas));
        String eliminado = col[10].trim();
        if (eliminado.equalsIgnoreCase("true")) {
            c.setFechaBaja(LocalDateTime.now());
        } else if (!eliminado.equalsIgnoreCase("false")) {
            problemas.add("el campo Eliminado debe ser True o False (" + eliminado + ")");
        }
        if (!problemas.isEmpty()) {
            throw new FilaInvalida(String.join("; ", problemas));
        }
        return c;
    }

    // pasa lo leido al candidato que ya estaba; si ya estaba dado de baja conserva esa fecha
    // y si vuelve a venir con Eliminado = False se reactiva. La baja no toca sus cuestionarios:
    // ya no puede ingresar y si tenia uno activo o en proceso lo vence la tarea de vencimientos (CU032)
    private static Candidato copiarDatos(Candidato leido, Candidato existente) {
        existente.setApellido(leido.getApellido());
        existente.setNombre(leido.getNombre());
        existente.setTipoDocumento(leido.getTipoDocumento());
        existente.setNroDocumento(leido.getNroDocumento());
        existente.setFechaNacimiento(leido.getFechaNacimiento());
        existente.setGenero(leido.getGenero());
        existente.setNacionalidad(leido.getNacionalidad());
        existente.setEmail(leido.getEmail());
        existente.setEscolaridad(leido.getEscolaridad());
        if (leido.getFechaBaja() == null) {
            existente.setFechaBaja(null);
        } else if (existente.getFechaBaja() == null) {
            existente.setFechaBaja(leido.getFechaBaja());
        }
        return existente;
    }

    private static String obligatorio(String valor, String campo, int largo, List<String> problemas) {
        String v = valor.trim().toUpperCase(ES);
        if (v.isEmpty()) problemas.add("falta " + campo);
        else if (v.length() > largo) problemas.add(campo + " supera los " + largo + " caracteres");
        return v;
    }

    private static String opcional(String valor, String campo, int largo, List<String> problemas) {
        String v = valor.trim().toUpperCase(ES);
        if (v.length() > largo) problemas.add(campo + " supera los " + largo + " caracteres");
        return v.isEmpty() ? null : v;
    }

    private static <E extends Enum<E>> E enumerado(String valor, Class<E> tipo, String campo, List<String> problemas) {
        String v = valor.trim().toUpperCase(ES);
        try {
            return Enum.valueOf(tipo, v);
        } catch (IllegalArgumentException e) {
            problemas.add(v.isEmpty() ? "falta el " + campo : campo + " inválido (" + v + ")");
            return null;
        }
    }

    private static LocalDate fecha(String valor, List<String> problemas) {
        String v = valor.trim();
        if (v.isEmpty()) return null;
        try {
            return LocalDate.parse(v, FECHA);
        } catch (DateTimeParseException e) {
            problemas.add("fecha de nacimiento inválida (" + v + ")");
            return null;
        }
    }

    // clave para buscar por tipo y nro de documento
    private static String documento(Candidato c) {
        return c.getTipoDocumento() + "|" + (c.getNroDocumento() == null ? "" : c.getNroDocumento().trim().toUpperCase(ES));
    }

    // registra la importacion para el avance y el cancelar (sin id no se registra)
    private Importacion empezar(String idImportacion) {
        Importacion importacion = new Importacion();
        if (idImportacion != null) {
            enCurso.put(idImportacion, importacion);
        }
        return importacion;
    }

    // si el DAO no pudo guardar (otro usuario guardo el mismo nro o documento al mismo tiempo)
    // se corta todo: la transaccion ya quedo marcada para deshacerse
    private static void controlarGuardado(boolean guardado, Candidato c) {
        if (!guardado) {
            throw new NegocioException(NO_SE_PUDO, List.of(String.format(SIMULTANEA, c.getNroCandidato())));
        }
    }

    private static void controlarCancelacion(Importacion importacion) {
        if (importacion.cancelada) {
            throw new ImportacionCanceladaException(CANCELADA);
        }
    }

    // controla que sea un csv con ";" y que la primera fila tenga las 11 columnas
    private static void controlarFormato(List<String> lineas) {
        if (lineas.isEmpty() || lineas.stream().allMatch(String::isBlank)) {
            throw new ValidacionException(NO_SE_PUDO, List.of(VACIO));
        }
        String encabezado = lineas.getFirst();
        List<String> problemas = new ArrayList<>();
        if (!encabezado.contains(";")) {
            problemas.add(NO_ES_CSV);
        }
        List<String> nombres = Arrays.stream(encabezado.split(";", -1)).map(GestorImportacionCandidatos::simplificar).toList();
        if (!nombres.equals(COLUMNAS)) {
            problemas.add(SIN_ENCABEZADO);
        }
        if (!problemas.isEmpty()) {
            throw new ValidacionException(NO_SE_PUDO, problemas);
        }
    }

    // "Género " -> "genero" para comparar los nombres de las columnas
    private static String simplificar(String s) {
        String sinTildes = Normalizer.normalize(s.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sinTildes.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    // UTF-8 (con o sin BOM); si no es UTF-8 valido se lee como Windows-1252 (el csv que guarda Excel)
    private static List<String> leerLineas(InputStream csv) {
        byte[] bytes;
        try {
            bytes = csv.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer el archivo", e);
        }
        String texto;
        try {
            texto = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            texto = new String(bytes, Charset.forName("windows-1252"));
        }
        if (texto.startsWith("﻿")) {
            texto = texto.substring(1);
        }
        return texto.lines().toList();
    }

    // problema de una sola fila: se informa y se sigue con la proxima
    private static class FilaInvalida extends RuntimeException {
        FilaInvalida(String mensaje) {
            super(mensaje);
        }
    }

    // estado de una importacion en curso; la lee otro hilo (el pedido del avance o del cancelar)
    private static final class Importacion {
        private volatile int procesadas;
        private volatile int total;
        private volatile boolean cancelada;
    }
}
