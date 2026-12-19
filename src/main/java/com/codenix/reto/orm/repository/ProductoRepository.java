package com.codenix.reto.orm.repository;

import com.codenix.reto.jdbc.ProductoJdbcDao;
import com.codenix.reto.orm.model.Producto;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import org.hibernate.Hibernate;

import java.math.BigDecimal;
import java.util.List;

// Repositorio ORM para hacer el CRUD y las consultas JPQL de Producto sin escribir SQL a mano
public class ProductoRepository {

    // CREATE: guarda un producto nuevo y MySQL le asigna su ID autoincremental
    public Producto crear(Producto producto) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.persist(producto);
            tx.commit();
            Hibernate.initialize(producto.getCategoria());
            return producto;
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    // READ por ID: busca con em.find y deja cargada su categoría antes de cerrar sesión
    public Producto buscarPorId(int id) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            Producto encontrado = em.find(Producto.class, id);
            if (encontrado != null) {
                Hibernate.initialize(encontrado.getCategoria());
            }
            return encontrado;
        }
    }

    // READ todos: usamos JOIN FETCH para traer productos y categorías en una sola consulta
    public List<Producto> listarTodos() {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            return em.createQuery(
                            "SELECT p FROM Producto p JOIN FETCH p.categoria ORDER BY p.id ASC",
                            Producto.class)
                    .getResultList();
        }
    }

    // UPDATE: actualiza los datos de un producto existente con merge
    public Producto actualizar(Producto producto) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            Producto actualizado = em.merge(producto);
            Hibernate.initialize(actualizado.getCategoria());
            tx.commit();
            return actualizado;
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    // DELETE: busca el producto por ID y si existe lo borra con remove
    public boolean eliminarPorId(int id) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            Producto existente = em.find(Producto.class, id);
            if (existente == null) {
                tx.rollback();
                return false;
            }
            em.remove(existente);
            tx.commit();
            return true;
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    // COUNT: devuelve cuántos productos hay en total en la tabla
    public long contar() {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            return em.createQuery("SELECT COUNT(p) FROM Producto p", Long.class)
                    .getSingleResult();
        }
    }

    // Busca un producto por su código de referencia (ej. PROD-001)
    public Producto buscarPorReferencia(String referencia) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            List<Producto> lista = em.createQuery(
                            "SELECT p FROM Producto p JOIN FETCH p.categoria "
                                    + "WHERE LOWER(p.referencia) = LOWER(:ref)",
                            Producto.class)
                    .setParameter("ref", referencia == null ? "" : referencia.trim())
                    .getResultList();
            return lista.isEmpty() ? null : lista.get(0);
        }
    }

    // Busca productos cuyo nombre contenga el texto indicado (usando LIKE en JPQL)
    public List<Producto> buscarPorNombreParcial(String texto) {
        String limpio = ProductoJdbcDao.escaparComodinesLike(texto == null ? "" : texto.trim());
        String patron = "%" + limpio + "%";
        try (EntityManager em = JpaUtil.getEntityManager()) {
            return em.createQuery(
                            "SELECT p FROM Producto p JOIN FETCH p.categoria "
                                    + "WHERE LOWER(p.nombre) LIKE LOWER(:patron) ESCAPE '!' ORDER BY p.id ASC",
                            Producto.class)
                    .setParameter("patron", patron)
                    .getResultList();
        }
    }

    // Saca todos los productos que pertenecen a una categoría por nombre
    public List<Producto> buscarPorNombreCategoria(String nombreCategoria) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            return em.createQuery(
                            "SELECT p FROM Producto p JOIN FETCH p.categoria c "
                                    + "WHERE LOWER(c.nombre) = LOWER(:nombreCat) ORDER BY p.id ASC",
                            Producto.class)
                    .setParameter("nombreCat", nombreCategoria == null ? "" : nombreCategoria.trim())
                    .getResultList();
        }
    }

    // Filtra productos entre un precio mínimo y máximo
    public List<Producto> buscarPorRangoPrecio(BigDecimal precioMin, BigDecimal precioMax) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            return em.createQuery(
                            "SELECT p FROM Producto p JOIN FETCH p.categoria "
                                    + "WHERE p.precio BETWEEN :min AND :max ORDER BY p.precio ASC, p.id ASC",
                            Producto.class)
                    .setParameter("min", precioMin)
                    .setParameter("max", precioMax)
                    .getResultList();
        }
    }
}
