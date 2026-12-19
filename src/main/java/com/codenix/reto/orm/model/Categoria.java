package com.codenix.reto.orm.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

// Entidad JPA que representa la tabla 'categorias' (relación 1:N con Producto)
@Entity
@Table(name = "categorias")
public class Categoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Integer id;

    @Column(name = "nombre", nullable = false, unique = true, length = 100)
    private String nombre;

    @Column(name = "descripcion", length = 300)
    private String descripcion;

    @Column(name = "activa", nullable = false)
    private boolean activa = true;

    // Lista de productos de esta categoría (carga LAZY para no traerlos siempre si no hacen falta)
    @OneToMany(mappedBy = "categoria", fetch = FetchType.LAZY)
    @OrderBy("id ASC")
    private List<Producto> productos = new ArrayList<>();

    public Categoria() {
        // Constructor vacío obligatorio para Hibernate
    }

    public Categoria(String nombre, String descripcion, boolean activa) {
        this.nombre = nombre;
        this.descripcion = descripcion;
        this.activa = activa;
    }

    public Categoria(String nombre, String descripcion) {
        this(nombre, descripcion, true);
    }

    public Integer getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public boolean isActiva() {
        return activa;
    }

    public void setActiva(boolean activa) {
        this.activa = activa;
    }

    public List<Producto> getProductos() {
        return productos;
    }

    // Añade el producto a la lista y le asigna esta categoría a la vez
    public void agregarProducto(Producto producto) {
        if (producto != null && !productos.contains(producto)) {
            productos.add(producto);
            producto.setCategoria(this);
        }
    }

    public void quitarProducto(Producto producto) {
        if (producto != null && productos.remove(producto)) {
            producto.setCategoria(null);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Categoria other)) return false;
        return id != null && Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "Categoria{id=" + id
                + ", nombre='" + nombre + '\''
                + ", activa=" + activa + '}';
    }
}
