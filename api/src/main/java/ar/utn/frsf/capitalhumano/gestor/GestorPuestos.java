package ar.utn.frsf.capitalhumano.gestor;

import ar.utn.frsf.capitalhumano.dao.CompetenciaDAO;
import ar.utn.frsf.capitalhumano.dao.EmpresaDAO;
import ar.utn.frsf.capitalhumano.dao.PuestoDAO;
import ar.utn.frsf.capitalhumano.dominio.Competencia;
import ar.utn.frsf.capitalhumano.dominio.Empresa;
import ar.utn.frsf.capitalhumano.dominio.Puesto;
import ar.utn.frsf.capitalhumano.dto.CompetenciaRequeridaDTO;
import ar.utn.frsf.capitalhumano.dto.EmpresaDTO;
import ar.utn.frsf.capitalhumano.dto.FiltroPuestoDTO;
import ar.utn.frsf.capitalhumano.dto.PuestoAltaDTO;
import ar.utn.frsf.capitalhumano.dto.PuestoDTO;
import ar.utn.frsf.capitalhumano.excepcion.ValidacionException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Logica de los puestos: busqueda (CU008, la usa tambien Evaluar candidatos) y alta con
 * sus caracteristicas (CU009).
 */
@Service
public class GestorPuestos {

    static final String SIN_CRITERIO = "Debe ingresar al menos un criterio de búsqueda";
    static final String NO_SE_PUDO = "No se pudo registrar el puesto:";
    static final String CORREGIR = "No se pudo registrar el puesto. Corrija lo siguiente:";
    static final String SIN_COMPETENCIAS = "Debe agregar al menos una competencia a las características del puesto.";
    static final String FUERA_DE_RANGO = "La ponderación debe ser un valor entre 0 y 10.";

    private static final Locale ES = Locale.forLanguageTag("es-AR");
    private static final BigDecimal DIEZ = BigDecimal.TEN;

    private final PuestoDAO puestoDAO;
    private final EmpresaDAO empresaDAO;
    private final CompetenciaDAO competenciaDAO;

    public GestorPuestos(PuestoDAO puestoDAO, EmpresaDAO empresaDAO, CompetenciaDAO competenciaDAO) {
        this.puestoDAO = puestoDAO;
        this.empresaDAO = empresaDAO;
        this.competenciaDAO = competenciaDAO;
    }

    /**
     * Busca puestos activos por codigo, nombre y/o empresa ("contiene"). Pide al menos un criterio.
     */
    @Transactional(readOnly = true)
    public List<PuestoDTO> buscarPuestos(FiltroPuestoDTO filtro) {
        boolean hayCriterio = filtro != null && Stream.of(filtro.getCodigo(), filtro.getNombre(), filtro.getEmpresa())
                .anyMatch(s -> s != null && !s.isBlank());
        if (!hayCriterio) {
            throw new ValidacionException(SIN_CRITERIO);
        }
        return puestoDAO.buscarPorFiltros(filtro.getCodigo(), filtro.getNombre(), filtro.getEmpresa()).stream()
                .map(GestorPuestos::aDTO)
                .toList();
    }

    /** Empresas precargadas, por nombre (combo del alta). */
    @Transactional(readOnly = true)
    public List<EmpresaDTO> listarEmpresas() {
        return empresaDAO.buscarTodos().stream().map(e -> new EmpresaDTO(e.getId(), e.getNombre())).toList();
    }

    /**
     * CU009: valida todo junto (omisiones, largos, codigo y nombre unicos aunque el puesto este
     * dado de baja, competencias repetidas y ponderaciones de 0 a 10) y guarda el puesto con sus competencias.
     */
    @Transactional
    public boolean registrarPuesto(PuestoAltaDTO datos) {
        normalizar(datos);
        // la empresa se busca una sola vez: la usa la validacion y despues el puesto
        Optional<Empresa> empresa = datos.getIdEmpresa() == null ? Optional.empty() : empresaDAO.buscarPorId(datos.getIdEmpresa());
        List<String> errores = validar(datos, empresa);
        if (!errores.isEmpty()) {
            boolean hayOmisiones = errores.stream().anyMatch(e -> e.startsWith("Debe") || e.contains("excede"));
            throw new ValidacionException(hayOmisiones ? CORREGIR : NO_SE_PUDO, errores);
        }
        Puesto p = new Puesto(datos.getCodigo(), datos.getNombre(), datos.getDescripcion(), empresa.orElseThrow());
        for (CompetenciaRequeridaDTO cr : datos.getCompetencias()) {
            p.agregarCompetencia(competenciaActiva(cr.getIdCompetencia()).orElseThrow(), cr.getPonderacion());
        }
        // guardar da false si salta el codigo o el nombre unico de la base: otro consultor
        // dio de alta el mismo puesto entre la validacion y este momento
        if (!puestoDAO.guardar(p)) {
            throw new ValidacionException(NO_SE_PUDO, List.of("Otro usuario registró un puesto con el código " + datos.getCodigo()
                    + " o con el nombre " + datos.getNombre() + " mientras se cargaba este formulario."));
        }
        return true;
    }

    /** Junta todos los errores del alta para mostrarlos juntos en el panel. */
    private List<String> validar(PuestoAltaDTO datos, Optional<Empresa> empresa) {
        List<String> errores = new ArrayList<>();
        texto(errores, datos.getCodigo(), "el", "Código", 20);
        texto(errores, datos.getNombre(), "el", "Nombre del puesto", 100);
        texto(errores, datos.getDescripcion(), "la", "Descripción", 500);
        if (datos.getIdEmpresa() == null) {
            errores.add("Debe seleccionar la Empresa.");
        } else if (empresa.isEmpty()) {
            // por pantalla no pasa (es un combo), pero por la API si
            errores.add("La empresa elegida no existe.");
        }
        if (datos.getCompetencias().isEmpty()) {
            errores.add(SIN_COMPETENCIAS);
        }
        // nombres de las competencias elegidas (las que no existen o estan dadas de baja se avisan)
        Map<Long, String> nombres = new LinkedHashMap<>();
        for (CompetenciaRequeridaDTO cr : datos.getCompetencias()) {
            if (cr.getIdCompetencia() == null) {
                errores.add("Debe seleccionar la Competencia de cada característica.");
            } else if (!nombres.containsKey(cr.getIdCompetencia())) {
                Optional<Competencia> c = competenciaActiva(cr.getIdCompetencia());
                nombres.put(cr.getIdCompetencia(), c.map(Competencia::getNombre).orElse(null));
                if (c.isEmpty()) errores.add("La competencia elegida no existe o fue dada de baja.");
            }
        }
        // M08: cada competencia una sola vez y ponderaciones entre 0 y 10 (con hasta 2 decimales)
        Set<Long> vistas = new HashSet<>();
        Set<Long> repetidas = new HashSet<>();
        boolean fueraDeRango = false;
        for (CompetenciaRequeridaDTO cr : datos.getCompetencias()) {
            String nombre = Objects.requireNonNullElse(nombres.get(cr.getIdCompetencia()), "elegida");
            if (cr.getIdCompetencia() != null && !vistas.add(cr.getIdCompetencia()) && repetidas.add(cr.getIdCompetencia())) {
                errores.add("La competencia " + nombre + " ya fue agregada: cada competencia puede existir una sola vez por puesto.");
            }
            BigDecimal pond = cr.getPonderacion();
            if (pond == null) {
                errores.add("Debe ingresar la Ponderación de la competencia " + nombre + ".");
            } else if (pond.signum() < 0 || pond.compareTo(DIEZ) > 0) {
                fueraDeRango = true;
            } else if (pond.stripTrailingZeros().scale() > 2) {
                errores.add("La ponderación de la competencia " + nombre + " admite hasta 2 decimales.");
            }
        }
        if (fueraDeRango) {
            errores.add(FUERA_DE_RANGO);
        }
        // 2.B: codigo y nombre no se reutilizan aunque el puesto este dado de baja
        if (valido(datos.getCodigo(), 20) && puestoDAO.existeCodigo(datos.getCodigo())) {
            errores.add("Ya existe un puesto con el código " + datos.getCodigo() + ".");
        }
        if (valido(datos.getNombre(), 100) && puestoDAO.existeNombre(datos.getNombre())) {
            errores.add("Ya existe un puesto con el nombre " + datos.getNombre() + ".");
        }
        return errores;
    }

    private Optional<Competencia> competenciaActiva(Long id) {
        return competenciaDAO.buscarPorId(id).filter(c -> c.getFechaBaja() == null);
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

    // literales en mayusculas y sin espacios de mas; la lista nunca queda en null
    private static void normalizar(PuestoAltaDTO d) {
        d.setCodigo(mayusculas(d.getCodigo()));
        d.setNombre(mayusculas(d.getNombre()));
        d.setDescripcion(mayusculas(d.getDescripcion()));
        d.setCompetencias(d.getCompetencias() == null ? List.of()
                : d.getCompetencias().stream().filter(Objects::nonNull).toList());
    }

    private static String mayusculas(String s) {
        return s == null ? null : s.trim().toUpperCase(ES);
    }

    private static PuestoDTO aDTO(Puesto p) {
        return new PuestoDTO(p.getId(), p.getCodigo(), p.getNombre(), p.getEmpresa().getNombre());
    }
}
