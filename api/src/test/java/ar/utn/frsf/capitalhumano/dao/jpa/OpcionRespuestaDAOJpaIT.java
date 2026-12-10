package ar.utn.frsf.capitalhumano.dao.jpa;

import ar.utn.frsf.capitalhumano.dominio.OpcionRespuesta;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

@Import(OpcionRespuestaDAOJpa.class)
class OpcionRespuestaDAOJpaIT extends BaseDAOIT {

    @Autowired
    private OpcionRespuestaDAOJpa dao;

    @Test
    void todasConSusItemsSinRepetir() {
        var lista = dao.buscarTodos();
        // el join fetch de los items no tiene que repetir el conjunto
        assertThat(lista).extracting(OpcionRespuesta::getNombre)
                .containsExactly("ESCALA DE 5 NIVELES", "GRADO DE ACUERDO", "VERDADERO / FALSO");
        assertThat(lista.get(2).getItems()).hasSize(2);
        assertThat(lista.get(0).getItems()).hasSize(5);
    }

    @Test
    void buscaPorNombreYExisteNombre() {
        assertThat(dao.buscarPorNombre("escala")).extracting(OpcionRespuesta::getId).containsExactly(2L);
        assertThat(dao.buscarPorNombre(null)).hasSize(3);
        assertThat(dao.existeNombre("grado de acuerdo")).isTrue();
        assertThat(dao.existeNombre("GRADO")).isFalse();
    }
    @Test
    void sinDistinguirTildesEnBusquedaYRepetidos() {
        // ninguna del seed tiene tilde: se busca con una tilde de mas
        assertThat(dao.buscarPorNombre("escála")).extracting(OpcionRespuesta::getId).containsExactly(2L);
        assertThat(dao.existeNombre("VERDADÉRO / FALSO")).isTrue();
    }
}
