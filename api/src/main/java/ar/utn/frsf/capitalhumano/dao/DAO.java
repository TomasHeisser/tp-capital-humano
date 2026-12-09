package ar.utn.frsf.capitalhumano.dao;

import java.util.List;
import java.util.Optional;

/**
 * DAO generico: las operaciones que tienen todas las entidades (T es la entidad e ID el tipo de su clave).
 */
public interface DAO<T, ID> {

    Optional<T> buscarPorId(ID id);

    List<T> buscarTodos();

    boolean guardar(T e);

    boolean actualizar(T e);
}
