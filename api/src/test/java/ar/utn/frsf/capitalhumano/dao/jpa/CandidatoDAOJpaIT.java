package ar.utn.frsf.capitalhumano.dao.jpa;

import ar.utn.frsf.capitalhumano.dominio.Candidato;
import ar.utn.frsf.capitalhumano.dominio.TipoDocumento;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@Import(CandidatoDAOJpa.class)
class CandidatoDAOJpaIT extends BaseDAOIT {

    @Autowired
    private CandidatoDAOJpa dao;

    @Test
    void buscaPorNroCandidato() {
        assertThat(dao.buscarPorNroCandidato(1008L)).get().extracting(Candidato::getApellido).isEqualTo("ACOSTA");
        assertThat(dao.buscarPorNroCandidato(9999L)).isEmpty();
    }

    @Test
    void buscaPorDocumentoSinImportarMayusculas() {
        assertThat(dao.buscarPorDocumento(TipoDocumento.DNI, "40111222")).get().extracting(Candidato::getApellido).isEqualTo("LÓPEZ");
        assertThat(dao.buscarPorDocumento(TipoDocumento.PP, " ab123456 ")).get().extracting(Candidato::getApellido).isEqualTo("SÁNCHEZ");
        // mismo numero con otro tipo no es el mismo candidato
        assertThat(dao.buscarPorDocumento(TipoDocumento.LC, "40111222")).isEmpty();
    }

    @Test
    void filtrosOrdenadosPorApellidoYNombre() {
        var lista = dao.buscarPorFiltros("ez", null, null);
        assertThat(lista).extracting(Candidato::getApellido)
                .containsExactly("BENÍTEZ", "FERNÁNDEZ", "GÓMEZ", "LÓPEZ", "MARTÍNEZ", "RODRÍGUEZ", "SÁNCHEZ");
        assertThat(dao.buscarPorFiltros(null, "lu", null)).extracting(Candidato::getNombre).containsExactly("LUCAS", "LUCÍA");
        assertThat(dao.buscarPorFiltros("ez", null, 1004L)).extracting(Candidato::getApellido).containsExactly("MARTÍNEZ");
    }

    @Test
    void losComodinesDelUsuarioNoTraenTodo() {
        assertThat(dao.buscarPorFiltros("%", null, null)).isEmpty();
        assertThat(dao.buscarPorFiltros("_", null, null)).isEmpty();
    }

    @Test
    void losDadosDeBajaNoAparecen() {
        Candidato molina = dao.buscarPorNroCandidato(1012L).orElseThrow();
        molina.setFechaBaja(LocalDateTime.now());
        em.flush();
        assertThat(dao.buscarPorFiltros("molina", null, null)).isEmpty();
        assertThat(dao.buscarPorDocumento(TipoDocumento.DNI, "34222111")).isEmpty();
        // por numero si aparece: la importacion lo usa para reactivarlo
        assertThat(dao.buscarPorNroCandidato(1012L)).isPresent();
    }
    @Test
    void buscaSinDistinguirTildes() {
        assertThat(dao.buscarPorFiltros("lopez", null, null)).extracting(Candidato::getApellido).containsExactly("LÓPEZ");
        assertThat(dao.buscarPorFiltros(null, "martín", null)).extracting(Candidato::getApellido).containsExactly("ACOSTA");
        assertThat(dao.buscarPorFiltros("LÓPEZ", null, null)).hasSize(1);
    }
}
