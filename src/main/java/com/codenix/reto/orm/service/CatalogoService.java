package com.codenix.reto.orm.service;

import com.codenix.reto.orm.model.Categoria;
import com.codenix.reto.orm.model.Producto;
import com.codenix.reto.orm.repository.CategoriaRepository;
import com.codenix.reto.orm.repository.JpaUtil;
import com.codenix.reto.orm.repository.ProductoRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;
import org.hibernate.Hibernate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Capa de servicio: aquí van las validaciones, reglas de negocio y transacciones (fuera de la consola)
public class CatalogoService {

    private final ProductoRepository productoRepo;
    private final CategoriaRepository categoriaRepo;

    public CatalogoService() {
        this(new ProductoRepository(), new CategoriaRepository());
    }

    public CatalogoService(ProductoRepository productoRepo, CategoriaRepository categoriaRepo) {
        this.productoRepo = productoRepo;
        this.categoriaRepo = categoriaRepo;
    }

    // --- Operaciones CRUD con validación de datos ---

    public Producto registrarProducto(String referencia, String nombre, String descripcion,
                                      String color, BigDecimal precio, int stock,
                                      String imagen, String nombreCategoria) {
        validarAtributosProducto(referencia, nombre, precio, stock, imagen);

        // Comprobamos que la referencia no esté repetida
        if (productoRepo.buscarPorReferencia(referencia) != null) {
            throw new ReglaNegocioException("Ya existe un producto registrado con la referencia '" + referencia + "'.");
        }

        Categoria categoria = obtenerCategoriaActivaObligatoria(nombreCategoria);
        Producto nuevo = new Producto(
                referencia.trim(),
                nombre.trim(),
                descripcion,
                color,
                precio,
                stock,
                imagen.trim(),
                categoria
        );
        return productoRepo.crear(nuevo);
    }

    public List<Producto> listarTodosProductos() {
        return productoRepo.listarTodos();
    }

    public Producto buscarProductoPorId(int id) {
        return productoRepo.buscarPorId(id);
    }

    public Producto buscarProductoPorReferencia(String referencia) {
        return productoRepo.buscarPorReferencia(referencia);
    }

    public Producto actualizarProducto(Producto producto) {
        if (producto == null || producto.getId() == null) {
            throw new ReglaNegocioException("El producto a modificar debe existir y tener un ID válido.");
        }
        validarAtributosProducto(
                producto.getReferencia(),
                producto.getNombre(),
                producto.getPrecio(),
                producto.getStock(),
                producto.getImagen()
        );

        // Si cambió la referencia, revisamos que no choque con otro producto distinto
        Producto colisionRef = productoRepo.buscarPorReferencia(producto.getReferencia());
        if (colisionRef != null && !colisionRef.getId().equals(producto.getId())) {
            throw new ReglaNegocioException("La referencia '" + producto.getReferencia()
                    + "' ya pertenece a otro producto (id=" + colisionRef.getId() + ").");
        }

        if (producto.getCategoria() == null) {
            throw new ReglaNegocioException("Todo producto debe tener una categoría asignada.");
        }
        if (!producto.getCategoria().isActiva()) {
            throw new ReglaNegocioException("No se puede asignar un producto a una categoría inactiva ('"
                    + producto.getCategoria().getNombre() + "').");
        }

        return productoRepo.actualizar(producto);
    }

    public boolean eliminarProducto(int id) {
        return productoRepo.eliminarPorId(id);
    }

    public long contarProductos() {
        return productoRepo.contar();
    }

    public long contarCategorias() {
        return categoriaRepo.contar();
    }

    public List<Categoria> listarCategorias() {
        return categoriaRepo.listarTodas();
    }

    // --- Consultas y reglas de negocio entre Categoria y Producto ---

    public Categoria obtenerCategoriaConProductos(String nombreCategoria) {
        return categoriaRepo.buscarConProductosPorNombre(nombreCategoria);
    }

    public List<Producto> listarProductosPorCategoria(String nombreCategoria) {
        return productoRepo.buscarPorNombreCategoria(nombreCategoria);
    }

    public List<Producto> buscarProductosPorNombre(String texto) {
        return productoRepo.buscarPorNombreParcial(texto);
    }

    public List<Producto> buscarProductosPorRangoPrecio(BigDecimal min, BigDecimal max) {
        if (min == null || max == null || min.compareTo(BigDecimal.ZERO) < 0 || min.compareTo(max) > 0) {
            throw new ReglaNegocioException("El rango de precios indicado no es válido.");
        }
        return productoRepo.buscarPorRangoPrecio(min, max);
    }

    public Categoria crearCategoria(String nombre, String descripcion) {
        if (nombre == null || nombre.isBlank()) {
            throw new ReglaNegocioException("El nombre de la categoría es obligatorio.");
        }
        if (categoriaRepo.buscarPorNombre(nombre) != null) {
            throw new ReglaNegocioException("Ya existe una categoría con el nombre '" + nombre.trim() + "'.");
        }
        return categoriaRepo.crear(new Categoria(nombre.trim(), descripcion, true));
    }

    // Solo dejamos borrar una categoría si no tiene productos asociados (ON DELETE RESTRICT)
    public boolean eliminarCategoriaVacia(String nombreCategoria) {
        Categoria cat = categoriaRepo.buscarPorNombre(nombreCategoria);
        if (cat == null) {
            return false;
        }
        long asociados = categoriaRepo.contarProductosAsociados(cat.getId());
        if (asociados > 0) {
            throw new ReglaNegocioException("No se puede eliminar la categoría '" + cat.getNombre()
                    + "' porque mantiene " + asociados + " productos asociados (ON DELETE RESTRICT).");
        }
        return categoriaRepo.eliminarPorId(cat.getId());
    }

    public Categoria cambiarEstadoCategoria(String nombreCategoria, boolean activa) {
        Categoria cat = categoriaRepo.buscarPorNombre(nombreCategoria);
        if (cat == null) {
            throw new ReglaNegocioException("La categoría '" + nombreCategoria + "' no existe.");
        }
        cat.setActiva(activa);
        return categoriaRepo.actualizar(cat);
    }

    // Cambia un producto de categoría comprobando antes que la nueva categoría exista y esté activa
    public Producto reasignarCategoriaProducto(int productoId, String nuevaCategoriaNombre) {
        Producto producto = productoRepo.buscarPorId(productoId);
        if (producto == null) {
            throw new ReglaNegocioException("No existe ningún producto con id=" + productoId + ".");
        }

        Categoria destino = obtenerCategoriaActivaObligatoria(nuevaCategoriaNombre);
        if (producto.getCategoria() != null
                && producto.getCategoria().getId().equals(destino.getId())) {
            throw new ReglaNegocioException("El producto '" + producto.getReferencia()
                    + "' ya pertenece a la categoría '" + destino.getNombre() + "'.");
        }

        producto.setCategoria(destino);
        return productoRepo.actualizar(producto);
    }

    // Resta unidades de stock si hay cantidad suficiente disponible
    public Producto venderUnidadesProducto(int productoId, int unidades) {
        if (unidades <= 0) {
            throw new ReglaNegocioException("Las unidades a vender deben ser mayores que 0 (recibido: " + unidades + ").");
        }
        Producto producto = productoRepo.buscarPorId(productoId);
        if (producto == null) {
            throw new ReglaNegocioException("No existe ningún producto con id=" + productoId + ".");
        }
        if (producto.getStock() < unidades) {
            throw new ReglaNegocioException(String.format(
                    "Stock insuficiente para '%s' (%s): disponible=%d, solicitado=%d.",
                    producto.getNombre(), producto.getReferencia(), producto.getStock(), unidades));
        }
        producto.setStock(producto.getStock() - unidades);
        return productoRepo.actualizar(producto);
    }

    // --- Transacciones ORM (si algo falla se hace rollback para no dejar datos a medias) ---

    // Transacción 1: descuenta stock de varios productos de un pedido a la vez
    public List<Producto> procesarPedidoPack(Map<Integer, Integer> lineasPedido) {
        if (lineasPedido == null || lineasPedido.isEmpty()) {
            throw new ReglaNegocioException("El pedido debe incluir al menos una línea de producto.");
        }

        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            List<Producto> actualizados = new ArrayList<>();

            for (Map.Entry<Integer, Integer> linea : lineasPedido.entrySet()) {
                Integer productoId = linea.getKey();
                Integer unidades = linea.getValue();

                if (unidades == null || unidades <= 0) {
                    throw new ReglaNegocioException("Cantidad inválida (" + unidades + ") para producto id=" + productoId + ".");
                }

                // Bloqueamos la fila mientras dura la transacción para que no cambie el stock a medias
                Producto producto = em.find(Producto.class, productoId, LockModeType.PESSIMISTIC_WRITE);
                if (producto == null) {
                    throw new ReglaNegocioException("El producto con id=" + productoId + " no existe en el catálogo.");
                }
                if (producto.getStock() < unidades) {
                    throw new ReglaNegocioException(String.format(
                            "Fallo en línea del pack '%s' (%s): stock disponible=%d, solicitado=%d. Se revierte todo el pedido.",
                            producto.getNombre(), producto.getReferencia(), producto.getStock(), unidades));
                }

                producto.setStock(producto.getStock() - unidades);
                em.flush(); // Mandamos el cambio a la transacción antes de pasar al siguiente producto
                Hibernate.initialize(producto.getCategoria());
                actualizados.add(producto);
            }

            tx.commit();
            return actualizados;
        } catch (RuntimeException e) {
            // Si falla cualquier producto deshacemos todos los cambios anteriores
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            // Cerramos siempre el EntityManager al terminar
            em.close();
        }
    }

    // Transacción 2: crea una categoría nueva y mete varios productos de golpe en la misma transacción
    public Categoria registrarCategoriaConLoteProductos(String nombreCategoria,
                                                        String descripcionCategoria,
                                                        List<Producto> loteProductos) {
        if (nombreCategoria == null || nombreCategoria.isBlank()) {
            throw new ReglaNegocioException("El nombre de la nueva categoría es obligatorio.");
        }
        if (loteProductos == null || loteProductos.isEmpty()) {
            throw new ReglaNegocioException("Hay que indicar al menos un producto para el lote.");
        }

        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();

            Categoria nuevaCategoria = new Categoria(nombreCategoria.trim(), descripcionCategoria, true);
            em.persist(nuevaCategoria);
            em.flush();

            for (Producto prod : loteProductos) {
                validarAtributosProducto(
                        prod.getReferencia(),
                        prod.getNombre(),
                        prod.getPrecio(),
                        prod.getStock(),
                        prod.getImagen()
                );
                nuevaCategoria.agregarProducto(prod);
                em.persist(prod);
                em.flush(); // Si hay referencia duplicada fallará aquí y saltará al rollback
            }

            tx.commit();
            return nuevaCategoria;
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    // Borra una categoría de prueba junto con sus productos en una sola transacción
    public boolean eliminarCategoriaConProductos(int categoriaId) {
        EntityManager em = JpaUtil.getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            Categoria categoria = em.find(Categoria.class, categoriaId);
            if (categoria == null) {
                tx.rollback();
                return false;
            }
            List<Producto> asociados = em.createQuery(
                            "SELECT p FROM Producto p WHERE p.categoria.id = :catId", Producto.class)
                    .setParameter("catId", categoriaId)
                    .getResultList();
            for (Producto p : asociados) {
                em.remove(p);
            }
            em.remove(categoria);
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

    // --- Métodos privados de validación ---

    private Categoria obtenerCategoriaActivaObligatoria(String nombreCategoria) {
        if (nombreCategoria == null || nombreCategoria.isBlank()) {
            throw new ReglaNegocioException("Debe especificar el nombre de la categoría.");
        }
        Categoria categoria = categoriaRepo.buscarPorNombre(nombreCategoria);
        if (categoria == null) {
            throw new ReglaNegocioException("La categoría '" + nombreCategoria + "' no existe en la base de datos.");
        }
        if (!categoria.isActiva()) {
            throw new ReglaNegocioException("La categoría '" + categoria.getNombre() + "' está inactiva y no admite productos.");
        }
        return categoria;
    }

    private void validarAtributosProducto(String referencia, String nombre,
                                          BigDecimal precio, int stock, String imagen) {
        if (referencia == null || referencia.isBlank()) {
            throw new ReglaNegocioException("La referencia del producto es obligatoria.");
        }
        if (nombre == null || nombre.isBlank()) {
            throw new ReglaNegocioException("El nombre del producto es obligatorio.");
        }
        if (precio == null || precio.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReglaNegocioException("El precio del producto debe ser mayor que 0 EUR (valor recibido: " + precio + ").");
        }
        if (stock < 0) {
            throw new ReglaNegocioException("El stock del producto no puede ser negativo (valor recibido: " + stock + ").");
        }
        if (imagen == null || imagen.isBlank()) {
            throw new ReglaNegocioException("El identificador de imagen del producto es obligatorio.");
        }
    }
}
