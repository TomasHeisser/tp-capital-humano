package ar.utn.frsf.capitalhumano.dao.jpa;

import ar.utn.frsf.capitalhumano.dao.DAO;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import org.hibernate.exception.ConstraintViolationException;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Base de todos los DAO con JPA: resuelve lo comun usando el EntityManager.
 * T es la entidad e ID el tipo de su clave. Las transacciones las abren los gestores.
 */
public abstract class DAOJpa<T, ID> implements DAO<T, ID> {

    @PersistenceContext
    protected EntityManager em;

    private final Class<T> clase;

    protected DAOJpa(Class<T> clase) {
        this.clase = clase;
    }

    @Override
    public Optional<T> buscarPorId(ID id) {
        return id == null ? Optional.empty() : Optional.ofNullable(em.find(clase, id));
    }

    @Override
    public List<T> buscarTodos() {
        return em.createQuery("select e from " + clase.getSimpleName() + " e", clase).getResultList();
    }

    /**
     * El flush hace que si falla una restriccion de la base salte aca y no al final. Si lo que
     * falla es un unico (otro usuario guardo lo mismo al mismo tiempo) devuelve false, y el
     * gestor arma el mensaje; la transaccion queda marcada para deshacerse.
     */
    @Override
    public boolean guardar(T e) {
        try {
            em.persist(e);
            em.flush();
            return true;
        } catch (ConstraintViolationException ex) {
            return false;
        }
    }

    @Override
    public boolean actualizar(T e) {
        try {
            em.merge(e);
            em.flush();
            return true;
        } catch (ConstraintViolationException ex) {
            return false;
        }
    }

    // ayudas para armar las busquedas con filtros opcionales

    /**
     * Patron para el criterio "contiene" sin distinguir mayusculas. Los % y _ que escriba el usuario
     * se escapan (PostgreSQL usa \ como escape en LIKE), asi buscar "%" no trae todo.
     */
    protected static String contiene(String texto) {
        String escapado = texto.trim().toUpperCase()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escapado + "%";
    }

    protected static boolean hayTexto(String texto) {
        return texto != null && !texto.isBlank();
    }

    protected List<T> consultar(String jpql, Map<String, Object> parametros) {
        TypedQuery<T> q = em.createQuery(jpql, clase);
        parametros.forEach(q::setParameter);
        return q.getResultList();
    }

    protected boolean existe(String jpqlCount, Map<String, Object> parametros) {
        var q = em.createQuery(jpqlCount, Long.class);
        parametros.forEach(q::setParameter);
        return q.getSingleResult() > 0;
    }
}
