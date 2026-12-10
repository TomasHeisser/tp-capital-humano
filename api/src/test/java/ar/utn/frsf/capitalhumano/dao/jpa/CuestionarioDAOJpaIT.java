package ar.utn.frsf.capitalhumano.dao.jpa;

import ar.utn.frsf.capitalhumano.dominio.Cuestionario;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// las consultas por estado son SQL nativo: aca se prueba que el texto de la base vuelva como el estado correcto
@Import(CuestionarioDAOJpa.class)
class CuestionarioDAOJpaIT extends BaseDAOIT {

    @Autowired
    private CuestionarioDAOJpa dao;

    @Test
    void activoOEnProcesoDeUnCandidato() {
        assertThat(dao.buscarActivoOEnProceso(15L)).get().extracting(Cuestionario::getId).isEqualTo(5L);
        assertThat(dao.buscarActivoOEnProceso(14L)).get().extracting(c -> c.getEstado().getNombre()).isEqualTo("EN_PROCESO");
        // GOMEZ tiene uno completo y BENITEZ uno sin contestar: ninguno cuenta
        assertThat(dao.buscarActivoOEnProceso(11L)).isEmpty();
        assertThat(dao.buscarActivoOEnProceso(21L)).isEmpty();
    }

    @Test
    void pendientesSonLosActivosYEnProceso() {
        assertThat(dao.buscarPendientes()).extracting(Cuestionario::getId).containsExactly(5L, 6L, 7L);
    }

    @Test
    void completosDelPuestoPorFechaDeFin() {
        // SANCHEZ termino el 14/11, FERNANDEZ el 18/11 y GOMEZ el 20/11
        var lista = dao.buscarCompletosPorPuesto(1L);
        assertThat(lista).extracting(Cuestionario::getId).containsExactly(2L, 3L, 1L);
        assertThat(lista).allMatch(c -> c.getEstado().getNombre().equals("COMPLETO"));
        assertThat(dao.buscarCompletosPorPuesto(4L)).isEmpty();
    }

    @Test
    void estadisticasDelPuesto() {
        assertThat(dao.contarCandidatosPorPuesto(1L)).isEqualTo(6);
        assertThat(dao.contarCompletosPorPuesto(1L)).isEqualTo(3);
        assertThat(dao.contarCandidatosPorPuesto(4L)).isZero();
    }

    @Test
    void porEvaluacionesConElCandidato() {
        var lista = dao.buscarPorEvaluaciones(List.of(3L));
        assertThat(lista).extracting(Cuestionario::getId).containsExactly(7L, 8L);
        assertThat(lista.get(1).getCandidato().getApellido()).isEqualTo("BENÍTEZ");
        assertThat(lista.get(1).getEstado().getNombre()).isEqualTo("SIN_CONTESTAR");
        assertThat(dao.buscarPorEvaluaciones(List.of())).isEmpty();
    }
}
