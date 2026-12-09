package ar.utn.frsf.capitalhumano.dao.jpa;

import ar.utn.frsf.capitalhumano.dominio.Consultor;
import ar.utn.frsf.capitalhumano.dominio.Empresa;
import ar.utn.frsf.capitalhumano.dominio.Evaluacion;
import ar.utn.frsf.capitalhumano.dominio.RegistroAuditoria;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

// los DAO chicos: evaluaciones, empresas, consultores y auditoria
@Import({EvaluacionDAOJpa.class, EmpresaDAOJpa.class, ConsultorDAOJpa.class, RegistroAuditoriaDAOJpa.class})
class OtrosDAOJpaIT extends BaseDAOIT {

    @Autowired
    private EvaluacionDAOJpa evaluaciones;
    @Autowired
    private EmpresaDAOJpa empresas;
    @Autowired
    private ConsultorDAOJpa consultores;
    @Autowired
    private RegistroAuditoriaDAOJpa auditoria;

    @Test
    void evaluacionesDelPuestoPorFechaDeCreacion() {
        assertThat(evaluaciones.buscarPorPuesto(1L)).extracting(Evaluacion::getId).containsExactly(1L, 2L);
        assertThat(evaluaciones.buscarPorPuesto(4L)).isEmpty();
    }

    @Test
    void empresasPorNombre() {
        assertThat(empresas.buscarTodos()).extracting(Empresa::getNombre)
                .containsExactly("ANDES SOFTWARE S.R.L.", "LITORAL DATA S.A.", "TECNOSUR S.A.");
    }

    @Test
    void consultorPorUsuarioSinImportarMayusculas() {
        assertThat(consultores.buscarPorUsername(" jperez ")).get().extracting(Consultor::getId).isEqualTo(1L);
        assertThat(consultores.buscarPorUsername("NADIE")).isEmpty();
    }

    @Test
    void guardaElRegistroDeAuditoria() {
        Consultor jperez = consultores.buscarPorId(1L).orElseThrow();
        RegistroAuditoria r = new RegistroAuditoria(LocalDateTime.now(), "BAJA", "PREGUNTA", 3L, jperez);
        assertThat(auditoria.guardar(r)).isTrue();
        assertThat(r.getId()).isNotNull();
        em.clear();
        assertThat(auditoria.buscarPorId(r.getId())).get().extracting(RegistroAuditoria::getEntidadAfectada).isEqualTo("PREGUNTA");
    }
}
