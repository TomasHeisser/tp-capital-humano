package ar.utn.frsf.capitalhumano.dao.jpa;

import ar.utn.frsf.capitalhumano.dominio.Pregunta;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@Import(PreguntaDAOJpa.class)
class PreguntaDAOJpaIT extends BaseDAOIT {

    @Autowired
    private PreguntaDAOJpa dao;

    @Test
    void filtrosPorCompetenciaFactorYNombre() {
        // GESTION DE PROYECTOS tiene las preguntas 1 a 8, ordenadas por nro de orden del factor y nombre
        var gp = dao.buscarPorFiltros(1L, null, null);
        assertThat(gp).extracting(Pregunta::getId).containsExactlyInAnyOrder(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L);
        assertThat(gp.get(0).getFactor().getNroOrden()).isEqualTo(1);
        assertThat(dao.buscarPorFiltros(null, 1L, "wbs")).extracting(Pregunta::getNombre).containsExactly("WBS EN EL ALCANCE");
        assertThat(dao.buscarPorFiltros(null, 2L, "wbs")).isEmpty();
    }

    @Test
    void coincidenciasPorNombreOEnunciadoEnElMismoFactor() {
        assertThat(dao.buscarCoincidencias(1L, "wbs en el alcance", "OTRO", null)).hasSize(1);
        // al modificar se excluye la propia pregunta
        assertThat(dao.buscarCoincidencias(1L, "wbs en el alcance", "OTRO", 1L)).isEmpty();
        assertThat(dao.buscarCoincidencias(2L, "wbs en el alcance", "OTRO", null)).isEmpty();
    }

    @Test
    void lasDadasDeBajaNoCuentan() {
        Pregunta p = dao.buscarPorId(1L).orElseThrow();
        p.setFechaBaja(LocalDateTime.now());
        em.flush();
        assertThat(dao.buscarPorFiltros(null, 1L, "wbs")).isEmpty();
        assertThat(dao.buscarCoincidencias(1L, "WBS EN EL ALCANCE", "OTRO", null)).isEmpty();
    }
    @Test
    void sinDistinguirTildesEnBusquedaYCoincidencias() {
        assertThat(dao.buscarPorFiltros(null, 1L, "linea base")).extracting(Pregunta::getId).containsExactly(2L);
        assertThat(dao.buscarCoincidencias(1L, "linea base de requerimientos", "OTRO", null)).hasSize(1);
        assertThat(dao.buscarCoincidencias(6L, "OTRO", "¿EL POLIMORFISMO PERMITE QUE OBJETOS DE DISTINTAS CLASES RESPONDAN AL MISMO MENSAJE?", null))
                .isNotEmpty();
    }
}
