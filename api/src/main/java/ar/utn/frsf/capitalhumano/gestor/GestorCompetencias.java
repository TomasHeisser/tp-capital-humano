package ar.utn.frsf.capitalhumano.gestor;

import ar.utn.frsf.capitalhumano.dao.CompetenciaDAO;
import ar.utn.frsf.capitalhumano.dao.FactorDAO;
import ar.utn.frsf.capitalhumano.dominio.Competencia;
import ar.utn.frsf.capitalhumano.dominio.Factor;
import ar.utn.frsf.capitalhumano.dto.CompetenciaDTO;
import ar.utn.frsf.capitalhumano.dto.FactorDTO;
import ar.utn.frsf.capitalhumano.excepcion.ValidacionException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Logica de competencias y factores: busquedas (CU012 y CU016), altas (CU013 y CU017),
 * los numeros de orden libres y los listados que cargan los combos de preguntas.
 */
@Service
public class GestorCompetencias {

    static final String NO_SE_PUDO_COMPETENCIA = "No se pudo registrar la competencia:";
    static final String CORREGIR_COMPETENCIA = "No se pudo registrar la competencia. Corrija lo siguiente:";
    static final String NO_SE_PUDO_FACTOR = "No se pudo registrar el factor:";
    static final String CORREGIR_FACTOR = "No se pudo registrar el factor. Corrija lo siguiente:";

    // el combo de orden ofrece del 1 al 10 los que estan libres, y siempre el siguiente al mayor usado
    static final int ORDENES_SUGERIDOS = 10;

    private static final Locale ES = Locale.forLanguageTag("es-AR");
    // los errores de omision o de largo piden "Corrija lo siguiente"
    private static final Predicate<String> ES_OMISION = e -> e.startsWith("Debe") || e.contains("excede");

    private final CompetenciaDAO competenciaDAO;
    private final FactorDAO factorDAO;

    public GestorCompetencias(CompetenciaDAO competenciaDAO, FactorDAO factorDAO) {
        this.competenciaDAO = competenciaDAO;
        this.factorDAO = factorDAO;
    }

    /** CU012: competencias activas cuyo nombre contiene el texto; sin texto devuelve todas. */
    @Transactional(readOnly = true)
    public List<CompetenciaDTO> buscarCompetencias(String nombre) {
        return competenciaDAO.buscarPorNombre(nombre).stream().map(GestorCompetencias::aDTO).toList();
    }

    /** Todas las competencias activas, por nombre. */
    @Transactional(readOnly = true)
    public List<CompetenciaDTO> listarCompetencias() {
        return competenciaDAO.buscarTodos().stream().map(GestorCompetencias::aDTO).toList();
    }

    /**
     * CU013: valida todo junto (omisiones, largos y codigo y nombre unicos aunque la
     * competencia este dada de baja) y guarda la competencia.
     */
    @Transactional
    public boolean registrarCompetencia(CompetenciaDTO datos) {
        datos.setCodigo(mayusculas(datos.getCodigo()));
        datos.setNombre(mayusculas(datos.getNombre()));
        datos.setDescripcion(mayusculas(datos.getDescripcion()));
        List<String> errores = new ArrayList<>();
        texto(errores, datos.getCodigo(), "el", "Código", 20);
        texto(errores, datos.getNombre(), "el", "Nombre", 100);
        texto(errores, datos.getDescripcion(), "la", "Descripción", 500);
        if (valido(datos.getCodigo(), 20) && competenciaDAO.existeCodigo(datos.getCodigo())) {
            errores.add("Ya existe una competencia con el código " + datos.getCodigo() + ".");
        }
        if (valido(datos.getNombre(), 100) && competenciaDAO.existeNombre(datos.getNombre())) {
            errores.add("Ya existe una competencia con el nombre " + datos.getNombre() + ".");
        }
        if (!errores.isEmpty()) {
            throw new ValidacionException(errores.stream().anyMatch(ES_OMISION) ? CORREGIR_COMPETENCIA : NO_SE_PUDO_COMPETENCIA, errores);
        }
        // guardar da false si salta el codigo o el nombre unico de la base: otro consultor
        // dio de alta la misma competencia entre la validacion y este momento
        if (!competenciaDAO.guardar(new Competencia(datos.getCodigo(), datos.getNombre(), datos.getDescripcion()))) {
            throw new ValidacionException(NO_SE_PUDO_COMPETENCIA, List.of("Otro usuario registró una competencia con el código "
                    + datos.getCodigo() + " o con el nombre " + datos.getNombre() + " mientras se cargaba este formulario."));
        }
        return true;
    }

    /** CU016: factores activos por nombre de competencia y/o de factor ("contiene"), ordenados por nombre de factor. */
    @Transactional(readOnly = true)
    public List<FactorDTO> buscarFactores(String nombreComp, String nombreFactor) {
        return factorDAO.buscarPorFiltros(nombreComp, nombreFactor).stream().map(GestorCompetencias::aDTO).toList();
    }

    /** Factores activos de una competencia, por nro de orden. */
    @Transactional(readOnly = true)
    public List<FactorDTO> listarFactores(Long idCompetencia) {
        return factorDAO.buscarPorCompetencia(idCompetencia).stream().map(GestorCompetencias::aDTO).toList();
    }

    /**
     * CU017: numeros de orden libres de la competencia (el mecanismo para gestionar el orden).
     * Cuentan como ocupados tambien los de factores dados de baja, porque la base no deja repetirlos.
     */
    @Transactional(readOnly = true)
    public List<Integer> obtenerOrdenesDisponibles(Long idCompetencia) {
        return ordenesLibres(ordenesUsados(competenciaActiva(idCompetencia)));
    }

    /**
     * CU017: valida todo junto (omisiones, largos, codigo unico en el sistema, nombre unico en la
     * competencia y nro de orden libre) y guarda el factor.
     */
    @Transactional
    public boolean registrarFactor(FactorDTO datos) {
        datos.setCodigo(mayusculas(datos.getCodigo()));
        datos.setNombre(mayusculas(datos.getNombre()));
        datos.setDescripcion(mayusculas(datos.getDescripcion()));
        List<String> errores = new ArrayList<>();
        texto(errores, datos.getCodigo(), "el", "Código", 20);
        texto(errores, datos.getNombre(), "el", "Nombre", 100);
        texto(errores, datos.getDescripcion(), "la", "Descripción", 500);
        Optional<Competencia> competencia = Optional.ofNullable(datos.getIdCompetencia())
                .flatMap(competenciaDAO::buscarPorId)
                .filter(c -> c.getFechaBaja() == null);
        if (datos.getIdCompetencia() == null) {
            errores.add("Debe seleccionar la Competencia.");
        } else if (competencia.isEmpty()) {
            errores.add("La competencia elegida no existe o fue dada de baja.");
        }
        if (datos.getNroOrden() == null) {
            errores.add("Debe seleccionar el Nro de orden.");
        } else if (datos.getNroOrden() < 1) {
            errores.add("El Nro de orden debe ser mayor que cero.");
        }
        if (valido(datos.getCodigo(), 20) && factorDAO.existeCodigo(datos.getCodigo())) {
            errores.add("Ya existe un factor con el código " + datos.getCodigo() + ".");
        }
        if (competencia.isPresent()) {
            Competencia c = competencia.get();
            if (valido(datos.getNombre(), 100) && factorDAO.existeNombreEnCompetencia(datos.getNombre(), c.getId())) {
                errores.add("Ya existe un factor con el nombre " + datos.getNombre() + " en la competencia " + c.getNombre() + ".");
            }
            // 2.C: otro factor pudo tomar el numero mientras se cargaba el formulario
            if (datos.getNroOrden() != null && ordenesUsados(c).contains(datos.getNroOrden())) {
                errores.add("El nro de orden " + datos.getNroOrden() + " ya existe para la competencia " + c.getNombre()
                        + ": fue asignado a otro factor mientras se cargaba este formulario. Elija otro número libre.");
            }
        }
        if (!errores.isEmpty()) {
            throw new ValidacionException(errores.stream().anyMatch(ES_OMISION) ? CORREGIR_FACTOR : NO_SE_PUDO_FACTOR, errores);
        }
        Factor f = new Factor(datos.getCodigo(), datos.getNombre(), datos.getDescripcion(), datos.getNroOrden(), competencia.get());
        // lo mismo con el codigo, el nombre en la competencia o el nro de orden (2.C) que toma otro consultor a la vez
        if (!factorDAO.guardar(f)) {
            throw new ValidacionException(NO_SE_PUDO_FACTOR, List.of("Otro usuario registró un factor con el código "
                    + datos.getCodigo() + ", con el nombre " + datos.getNombre() + " o con el nro de orden " + datos.getNroOrden()
                    + " en la competencia " + f.getCompetencia().getNombre() + " mientras se cargaba este formulario."));
        }
        return true;
    }

    private Competencia competenciaActiva(Long id) {
        return competenciaDAO.buscarPorId(id)
                .filter(c -> c.getFechaBaja() == null)
                .orElseThrow(() -> new NoSuchElementException("La competencia no existe"));
    }

    // todos los factores de la competencia, tambien los dados de baja
    private static Set<Integer> ordenesUsados(Competencia c) {
        return c.getFactores().stream().map(Factor::getNroOrden).collect(Collectors.toSet());
    }

    static List<Integer> ordenesLibres(Set<Integer> usados) {
        int siguiente = usados.stream().mapToInt(Integer::intValue).max().orElse(0) + 1;
        return IntStream.rangeClosed(1, Math.max(ORDENES_SUGERIDOS, siguiente))
                .filter(n -> !usados.contains(n) && (n <= ORDENES_SUGERIDOS || n == siguiente))
                .boxed()
                .toList();
    }

    private static boolean valido(String valor, int largo) {
        return valor != null && !valor.isEmpty() && valor.length() <= largo;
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

    private static String mayusculas(String s) {
        return s == null ? null : s.trim().toUpperCase(ES);
    }

    static CompetenciaDTO aDTO(Competencia c) {
        return new CompetenciaDTO(c.getId(), c.getCodigo(), c.getNombre(), c.getDescripcion());
    }

    static FactorDTO aDTO(Factor f) {
        return new FactorDTO(f.getId(), f.getCodigo(), f.getNombre(), f.getDescripcion(), f.getNroOrden(),
                f.getCompetencia().getId(), f.getCompetencia().getNombre());
    }
}
