package ar.utn.frsf.capitalhumano.dao.jpa;

import ar.utn.frsf.capitalhumano.dominio.Factor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

@Import(FactorDAOJpa.class)
class FactorDAOJpaIT extends BaseDAOIT {

    @Autowired
    private FactorDAOJpa dao;

    @Test
    void filtroPorCompetenciaOrdenadoPorNombreDeFactor() {
        assertThat(dao.buscarPorFiltros("proyectos", null)).extracting(Factor::getNombre)
                .containsExactly("GESTIÓN DE COSTOS", "GESTIÓN DEL ALCANCE", "GESTIÓN DEL TIEMPO");
        assertThat(dao.buscarPorFiltros("proyectos", "tiempo")).extracting(Factor::getCodigo).containsExactly("FAC-GP-TIE");
        assertThat(dao.buscarPorFiltros(null, null)).hasSize(8);
    }

    @Test
    void deUnaCompetenciaPorNroDeOrden() {
        assertThat(dao.buscarPorCompetencia(1L)).extracting(Factor::getNroOrden).containsExactly(1, 2, 3);
        assertThat(dao.buscarPorCompetencia(1L).get(0).getCompetencia().getNombre()).isEqualTo("GESTIÓN DE PROYECTOS");
    }

    @Test
    void elNombreSeRepiteSoloDentroDeLaMismaCompetencia() {
        assertThat(dao.existeNombreEnCompetencia("credibilidad", 2L)).isTrue();
        assertThat(dao.existeNombreEnCompetencia("credibilidad", 1L)).isFalse();
        assertThat(dao.existeCodigo("fac-lea-cre")).isTrue();
    }
    @Test
    void sinDistinguirTildesEnBusquedaYRepetidos() {
        assertThat(dao.buscarPorFiltros("programacion", "orientacion")).extracting(Factor::getCodigo).containsExactly("FAC-JAVA-POO");
        assertThat(dao.existeNombreEnCompetencia("gestion del alcance", 1L)).isTrue();
    }
}
