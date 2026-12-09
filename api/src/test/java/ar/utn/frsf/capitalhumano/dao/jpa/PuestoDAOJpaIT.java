package ar.utn.frsf.capitalhumano.dao.jpa;

import ar.utn.frsf.capitalhumano.dominio.Puesto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

@Import(PuestoDAOJpa.class)
class PuestoDAOJpaIT extends BaseDAOIT {

    @Autowired
    private PuestoDAOJpa dao;

    @Test
    void todosOrdenadosPorNombreConSuEmpresa() {
        var lista = dao.buscarTodos();
        assertThat(lista).extracting(Puesto::getNombre)
                .containsExactly("ANALISTA FUNCIONAL", "DESARROLLADOR JAVA JUNIOR", "LÍDER DE PROYECTO", "TESTER QA");
        assertThat(lista.get(0).getEmpresa().getNombre()).isEqualTo("LITORAL DATA S.A.");
    }

    @Test
    void filtrosPorCodigoNombreYEmpresa() {
        assertThat(dao.buscarPorFiltros("dev", null, null)).extracting(Puesto::getCodigo).containsExactly("DEV-JR-01");
        assertThat(dao.buscarPorFiltros(null, null, "litoral")).extracting(Puesto::getCodigo).containsExactly("AF-03", "QA-04");
        assertThat(dao.buscarPorFiltros("qa", "tester", "litoral")).hasSize(1);
        assertThat(dao.buscarPorFiltros("qa", null, "tecnosur")).isEmpty();
    }

    @Test
    void existeCodigoYNombreSinImportarMayusculasNiEspacios() {
        assertThat(dao.existeCodigo(" dev-jr-01 ")).isTrue();
        assertThat(dao.existeCodigo("DEV-JR-99")).isFalse();
        assertThat(dao.existeNombre("tester qa")).isTrue();
        assertThat(dao.existeNombre("TESTER")).isFalse();
    }
    @Test
    void sinDistinguirTildesEnBusquedaYRepetidos() {
        assertThat(dao.buscarPorFiltros(null, "lider", null)).extracting(Puesto::getCodigo).containsExactly("LP-02");
        assertThat(dao.existeNombre("LIDER DE PROYECTO")).isTrue();
    }
}
