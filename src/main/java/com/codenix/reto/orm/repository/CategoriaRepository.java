package com.codenix.reto.orm.repository;

import com.codenix.reto.orm.model.Categoria;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;

import java.util.List;

// Repositorio ORM para consultar y gestionar las categorías del catálogo
public class CategoriaRepository {

    public Categoria crear(Categoria categoria) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.persist(categoria);
            tx.commit();
            return categoria;
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    public Categoria buscarPorId(int id) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            return em.find(Categoria.class, id);
        }
    }

    public Categoria buscarPorNombre(String nombre) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            List<Categoria> lista = em.createQuery(
                            "SELECT c FROM Categoria c WHERE LOWER(c.nombre) = LOWER(:nombre)",
                            Categoria.class)
                    .setParameter("nombre", nombre == null ? "" : nombre.trim())
                    .getResultList();
            return lista.isEmpty() ? null : lista.get(0);
        }
    }

    // Trae la categoría junto con todos sus productos asociados usando LEFT JOIN FETCH
    public Categoria buscarConProductosPorNombre(String nombre) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            List<Categoria> lista = em.createQuery(
                            "SELECT DISTINCT c FROM Categoria c LEFT JOIN FETCH c.productos p "
                                    + "WHERE LOWER(c.nombre) = LOWER(:nombre)",
                            Categoria.class)
                    .setParameter("nombre", nombre == null ? "" : nombre.trim())
                    .getResultList();
            return lista.isEmpty() ? null : lista.get(0);
        }
    }

    public Categoria actualizar(Categoria categoria) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            Categoria actualizada = em.merge(categoria);
            tx.commit();
            return actualizada;
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    public List<Categoria> listarTodas() {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            return em.createQuery("SELECT c FROM Categoria c ORDER BY c.id ASC", Categoria.class)
                    .getResultList();
        }
    }

    // Cuenta cuántos productos tiene asociados una categoría antes de intentar borrarla
    public long contarProductosAsociados(int categoriaId) {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            return em.createQuery(
                            "SELECT COUNT(p) FROM Producto p WHERE p.categoria.id = :catId",
                            Long.class)
                    .setParameter("catId", categoriaId)
                    .getSingleResult();
        }
    }

    public boolean eliminarPorId(int id) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            Categoria existente = em.find(Categoria.class, id);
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

    public long contar() {
        try (EntityManager em = JpaUtil.getEntityManager()) {
            return em.createQuery("SELECT COUNT(c) FROM Categoria c", Long.class)
                    .getSingleResult();
        }
    }
}
