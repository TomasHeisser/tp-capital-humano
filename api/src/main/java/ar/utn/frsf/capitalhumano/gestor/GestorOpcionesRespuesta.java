package ar.utn.frsf.capitalhumano.gestor;

import ar.utn.frsf.capitalhumano.dao.OpcionRespuestaDAO;
import ar.utn.frsf.capitalhumano.dominio.OpcionRespuesta;
import ar.utn.frsf.capitalhumano.dto.ItemOpcionDTO;
import ar.utn.frsf.capitalhumano.dto.OpcionRespuestaDTO;
import ar.utn.frsf.capitalhumano.excepcion.ValidacionException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Logica de los conjuntos de opciones de respuesta: busqueda (CU024), alta (CU029)
 * y el listado y la consulta que usan el alta y la modificacion de preguntas.
 */
@Service
public class GestorOpcionesRespuesta {

    static final String NO_SE_PUDO = "No se pudo registrar la opción de respuesta:";
    static final String CORREGIR = "No se pudo registrar la opción de respuesta. Corrija lo siguiente:";
    static final String MINIMO_OPCIONES = "Debe cargar al menos 2 opciones en la lista.";

    private static final Locale ES = Locale.forLanguageTag("es-AR");
    private static final int MAX_ORDEN = 999;

    private final OpcionRespuestaDAO opcionRespuestaDAO;

    public GestorOpcionesRespuesta(OpcionRespuestaDAO opcionRespuestaDAO) {
        this.opcionRespuestaDAO = opcionRespuestaDAO;
    }

    /** CU024: conjuntos activos cuyo nombre contiene el texto; sin texto devuelve todos. */
    @Transactional(readOnly = true)
    public List<OpcionRespuestaDTO> buscarOpciones(String nombre) {
        return opcionRespuestaDAO.buscarPorNombre(nombre).stream().map(GestorOpcionesRespuesta::aDTO).toList();
    }

    /** Todos los conjuntos activos con sus opciones ordenadas. */
    @Transactional(readOnly = true)
    public List<OpcionRespuestaDTO> listarOpciones() {
        return opcionRespuestaDAO.buscarTodos().stream().map(GestorOpcionesRespuesta::aDTO).toList();
    }

    /** Un conjunto con sus opciones; si no existe tira NoSuchElementException (404). */
    @Transactional(readOnly = true)
    public OpcionRespuestaDTO obtenerOpcion(Long id) {
        return opcionRespuestaDAO.buscarPorId(id)
                .map(GestorOpcionesRespuesta::aDTO)
                .orElseThrow(() -> new NoSuchElementException("La opción de respuesta no existe"));
    }

    /**
     * CU029: valida todo junto (omisiones, largos, minimo 2 opciones, orden consecutivo,
     * descripciones repetidas y nombre existente) y guarda el conjunto con sus opciones.
     */
    @Transactional
    public boolean registrarOpcion(OpcionRespuestaDTO datos) {
        normalizar(datos);
        List<String> errores = validar(datos);
        if (!errores.isEmpty()) {
            throw new ValidacionException(titulo(errores), errores);
        }
        OpcionRespuesta o = new OpcionRespuesta(datos.getNombre(), datos.getDescripcion());
        datos.getItems().stream()
                .sorted(Comparator.comparing(ItemOpcionDTO::getOrden))
                .forEach(i -> o.agregarItem(i.getOrden(), i.getDescripcion()));
        // guardar da false si salta el nombre unico de la base: otro consultor dio de alta
        // la misma opcion de respuesta entre la validacion y este momento
        if (!opcionRespuestaDAO.guardar(o)) {
            throw new ValidacionException(NO_SE_PUDO, List.of("Otro usuario registró una opción de respuesta con el nombre "
                    + datos.getNombre() + " mientras se cargaba este formulario."));
        }
        return true;
    }

    private List<String> validar(OpcionRespuestaDTO datos) {
        List<String> errores = new ArrayList<>();
        texto(errores, datos.getNombre(), "el", "Nombre", 100);
        texto(errores, datos.getDescripcion(), "la", "Descripción", 500);
        List<ItemOpcionDTO> items = datos.getItems();
        if (items.size() < 2) {
            errores.add(MINIMO_OPCIONES);
        }
        boolean ordenesValidos = true;
        for (ItemOpcionDTO i : items) {
            if (i.getOrden() == null || i.getOrden() < 1 || i.getOrden() > MAX_ORDEN) {
                errores.add("El Orden de visualización de la opción " + nombreItem(i) + " debe ser un número entero entre 1 y " + MAX_ORDEN + ".");
                ordenesValidos = false;
            }
            String campo = i.getOrden() == null ? "Descripción de una opción" : "Descripción de la opción de orden " + i.getOrden();
            texto(errores, i.getDescripcion(), "la", campo, 100);
        }
        if (ordenesValidos && !items.isEmpty()) {
            ordenFaltante(items).ifPresent(errores::add);
        }
        // 2.D: cada descripcion una sola vez en el conjunto
        items.stream()
                .map(ItemOpcionDTO::getDescripcion)
                .filter(d -> d != null && !d.isEmpty())
                .collect(Collectors.groupingBy(Function.identity(), LinkedHashMap::new, Collectors.counting()))
                .forEach((d, veces) -> {
                    if (veces > 1) errores.add("La descripción " + d + " está más de una vez en la opción de respuesta.");
                });
        // 2.B: el nombre no se reutiliza aunque el conjunto este dado de baja
        if (datos.getNombre() != null && !datos.getNombre().isEmpty() && datos.getNombre().length() <= 100
                && opcionRespuestaDAO.existeNombre(datos.getNombre())) {
            errores.add("Ya existe una opción de respuesta con el nombre " + datos.getNombre() + ".");
        }
        return errores;
    }

    // 2.C: los ordenes tienen que ser 1, 2, ..., n (n = cantidad de opciones)
    private static Optional<String> ordenFaltante(List<ItemOpcionDTO> items) {
        Set<Integer> usados = items.stream().map(ItemOpcionDTO::getOrden).collect(Collectors.toSet());
        List<Integer> faltan = IntStream.rangeClosed(1, items.size()).filter(n -> !usados.contains(n)).boxed().toList();
        if (faltan.isEmpty()) {
            return Optional.empty();
        }
        String lista = faltan.stream().map(String::valueOf).collect(Collectors.joining(", "));
        return Optional.of("El orden de visualización no es consecutivo: "
                + (faltan.size() == 1 ? "falta el orden " : "faltan los órdenes ") + lista + ".");
    }

    // si hay omisiones o textos largos el titulo pide corregir; si no, va el corto (como en los wireframes)
    private static String titulo(List<String> errores) {
        boolean hayOmisiones = errores.stream()
                .anyMatch(e -> e.startsWith("Debe") || e.contains("excede") || e.contains("número entero"));
        return hayOmisiones ? CORREGIR : NO_SE_PUDO;
    }

    private static void texto(List<String> errores, String valor, String articulo, String campo, int largo) {
        if (valor == null || valor.isEmpty()) {
            errores.add("Debe ingresar " + articulo + " " + campo + ".");
        } else if (valor.length() > largo) {
            String articuloMayuscula = Character.toUpperCase(articulo.charAt(0)) + articulo.substring(1);
            errores.add(articuloMayuscula + " " + campo + " excede la longitud máxima de " + largo
                    + " caracteres (tiene " + valor.length() + ").");
        }
    }

    private static String nombreItem(ItemOpcionDTO i) {
        return i.getDescripcion() == null || i.getDescripcion().isEmpty() ? "sin descripción" : i.getDescripcion();
    }

    // literales en mayusculas y sin espacios de mas; la lista nunca queda en null
    private static void normalizar(OpcionRespuestaDTO d) {
        d.setNombre(mayusculas(d.getNombre()));
        d.setDescripcion(mayusculas(d.getDescripcion()));
        List<ItemOpcionDTO> items = d.getItems() == null ? List.of()
                : d.getItems().stream().filter(Objects::nonNull).toList();
        items.forEach(i -> i.setDescripcion(mayusculas(i.getDescripcion())));
        d.setItems(items);
    }

    private static String mayusculas(String s) {
        return s == null ? null : s.trim().toUpperCase(ES);
    }

    static OpcionRespuestaDTO aDTO(OpcionRespuesta o) {
        List<ItemOpcionDTO> items = o.getItems().stream()
                .map(i -> new ItemOpcionDTO(i.getId(), i.getOrden(), i.getDescripcion()))
                .toList();
        return new OpcionRespuestaDTO(o.getId(), o.getNombre(), o.getDescripcion(), items);
    }
}
