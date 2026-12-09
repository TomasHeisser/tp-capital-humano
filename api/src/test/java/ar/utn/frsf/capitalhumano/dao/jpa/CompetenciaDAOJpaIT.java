package ar.utn.frsf.capitalhumano.dao.jpa;

import ar.utn.frsf.capitalhumano.dominio.Competencia;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

// tambien prueba lo comun de DAOJpa (guardar y actualizar) contra la base de verdad
@Import(CompetenciaDAOJpa.class)
class CompetenciaDAOJpaIT extends BaseDAOIT {

    @Autowired
    private CompetenciaDAOJpa dao;

    @Test
    void sinNombreListaTodasOrdenadas() {
        assertThat(dao.buscarPorNombre(null)).extracting(Competencia::getNombre)
                .containsExactly("COMUNICACIÓN", "GESTIÓN DE PROYECTOS", "LEALTAD", "PROGRAMACIÓN JAVA");
        assertThat(dao.buscarPorNombre("  ")).hasSize(4);
    }

    @Test
    void buscaPorNombreQueContiene() {
        assertThat(dao.buscarPorNombre("java")).extracting(Competencia::getCodigo).containsExactly("COMP-JAVA");
        assertThat(dao.buscarPorNombre("xyz")).isEmpty();
    }

    @Test
    void existeCodigoYNombre() {
        assertThat(dao.existeCodigo("comp-gp")).isTrue();
        assertThat(dao.existeNombre(" lealtad ")).isTrue();
        assertThat(dao.existeNombre("LEAL")).isFalse();
    }

    @Test
    void guardarDaIdNuevoDespuesDeLosDelSeed() {
        Competencia c = new Competencia("COMP-NEG", "NEGOCIACIÓN", "ACUERDOS");
        assertThat(dao.guardar(c)).isTrue();
        // el seed carga ids fijos: la secuencia tiene que seguir despues de ellos
        assertThat(c.getId()).isGreaterThan(4L);
        assertThat(dao.buscarPorNombre("negoc")).hasSize(1);
    }

    @Test
    void guardarConCodigoRepetidoDevuelveFalse() {
        assertThat(dao.guardar(new Competencia("COMP-GP", "OTRA", "D"))).isFalse();
    }

    @Test
    void actualizarConNombreRepetidoDevuelveFalse() {
        Competencia lealtad = dao.buscarPorId(2L).orElseThrow();
        em.detach(lealtad);
        lealtad.setNombre("COMUNICACIÓN");
        assertThat(dao.actualizar(lealtad)).isFalse();
    }
    @Test
    void sinDistinguirTildesEnBusquedaYRepetidos() {
        assertThat(dao.buscarPorNombre("gestion")).extracting(Competencia::getCodigo).containsExactly("COMP-GP");
        assertThat(dao.buscarPorNombre("COMUNICACIÓN")).hasSize(1);
        assertThat(dao.existeNombre("comunicacion")).isTrue();
        assertThat(dao.existeNombre("programacion java")).isTrue();
    }
}
