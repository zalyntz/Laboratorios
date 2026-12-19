package com.codenix.reto.jdbc;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// Consultas JDBC sobre la tabla productos y sus relaciones con categorias (UD3)
public class ProductoJdbcDao {

    // Recupera todos los productos ordenados por ID (cerrando recursos en el finally)
    public List<String> consultarTodos() throws SQLException {
        String sql = """
                SELECT id, referencia, nombre, color, precio, stock, categoria_id
                FROM productos
                ORDER BY id ASC
                """;
        List<String> resultados = new ArrayList<>();
        Connection conn = null;
        Statement st = null;
        ResultSet rs = null;
        try {
            conn = ConexionJDBC.getConnection();
            st = conn.createStatement();
            rs = st.executeQuery(sql);
            while (rs.next()) {
                resultados.add(formatearFilaProducto(rs));
            }
        } finally {
            ConexionJDBC.cerrarRecursos(rs, st, conn);
        }
        return resultados;
    }

    // Busca un producto concreto por su ID usando PreparedStatement (?)
    public String consultarPorId(int id) throws SQLException {
        String sql = """
                SELECT id, referencia, nombre, descripcion, color, precio, stock, imagen, categoria_id
                FROM productos
                WHERE id = ?
                """;
        try (Connection conn = ConexionJDBC.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return String.format(Locale.US,
                            "[#%02d] %-8s | %-34s | Color: %-7s | %8.2f EUR | Stock: %2d | cat_id=%d | \"%s\"",
                            rs.getInt("id"),
                            rs.getString("referencia"),
                            rs.getString("nombre"),
                            rs.getString("color"),
                            rs.getBigDecimal("precio"),
                            rs.getInt("stock"),
                            rs.getInt("categoria_id"),
                            rs.getString("descripcion"));
                }
                return null;
            }
        }
    }

    // Búsqueda parcial por nombre con LIKE (p. ej. "gaming")
    public List<String> buscarPorNombreParcial(String terminoBusqueda) throws SQLException {
        String sql = """
                SELECT id, referencia, nombre, color, precio, stock, categoria_id
                FROM productos
                WHERE LOWER(nombre) LIKE LOWER(?) ESCAPE '!'
                ORDER BY id ASC
                """;
        List<String> resultados = new ArrayList<>();
        String limpio = escaparComodinesLike(terminoBusqueda == null ? "" : terminoBusqueda.trim());
        String patron = "%" + limpio + "%";

        try (Connection conn = ConexionJDBC.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, patron);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultados.add(formatearFilaProducto(rs));
                }
            }
        }
        return resultados;
    }

    // Escapamos % y _ por si alguien busca un texto con esos símbolos literales
    public static String escaparComodinesLike(String texto) {
        return texto
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
    }

    // Filtro con dos parámetros: precio máximo y stock mínimo
    public List<String> buscarPorPrecioMaximoYStockMinimo(BigDecimal precioMaximo, int stockMinimo) throws SQLException {
        String sql = """
                SELECT id, referencia, nombre, color, precio, stock, categoria_id
                FROM productos
                WHERE precio <= ? AND stock >= ?
                ORDER BY precio ASC, id ASC
                """;
        List<String> resultados = new ArrayList<>();
        try (Connection conn = ConexionJDBC.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, precioMaximo);
            ps.setInt(2, stockMinimo);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultados.add(formatearFilaProducto(rs));
                }
            }
        }
        return resultados;
    }

    // INNER JOIN para sacar cada producto junto con el nombre de su categoría
    public List<String> consultarProductosConCategoriaJoin() throws SQLException {
        String sql = """
                SELECT p.id,
                       p.referencia,
                       p.nombre AS producto_nombre,
                       p.precio,
                       p.stock,
                       c.id AS categoria_id,
                       c.nombre AS categoria_nombre
                FROM productos p
                INNER JOIN categorias c ON p.categoria_id = c.id
                ORDER BY c.nombre ASC, p.id ASC
                """;
        List<String> resultados = new ArrayList<>();
        try (Connection conn = ConexionJDBC.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                resultados.add(String.format(Locale.US,
                        "[#%02d] %-8s | %-34s | Categoría: [id=%d] %-12s | %8.2f EUR | Stock: %2d",
                        rs.getInt("id"),
                        rs.getString("referencia"),
                        rs.getString("producto_nombre"),
                        rs.getInt("categoria_id"),
                        rs.getString("categoria_nombre"),
                        rs.getBigDecimal("precio"),
                        rs.getInt("stock")));
            }
        }
        return resultados;
    }

    // INNER JOIN filtrando por el nombre de una categoría concreta
    public List<String> consultarProductosPorCategoriaJoin(String nombreCategoria) throws SQLException {
        String sql = """
                SELECT p.id,
                       p.referencia,
                       p.nombre AS producto_nombre,
                       p.precio,
                       p.stock,
                       c.nombre AS categoria_nombre
                FROM productos p
                INNER JOIN categorias c ON p.categoria_id = c.id
                WHERE LOWER(c.nombre) = LOWER(?)
                ORDER BY p.precio DESC
                """;
        List<String> resultados = new ArrayList<>();
        try (Connection conn = ConexionJDBC.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nombreCategoria == null ? "" : nombreCategoria.trim());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultados.add(String.format(Locale.US,
                            "[#%02d] %-8s | %-34s | Categoría: %-12s | %8.2f EUR | Stock: %2d",
                            rs.getInt("id"),
                            rs.getString("referencia"),
                            rs.getString("producto_nombre"),
                            rs.getString("categoria_nombre"),
                            rs.getBigDecimal("precio"),
                            rs.getInt("stock")));
                }
            }
        }
        return resultados;
    }

    // LEFT JOIN + GROUP BY para ver todas las categorías aunque tengan 0 productos (como 'Portátiles')
    public List<String> consultarResumenCategoriasLeftJoin() throws SQLException {
        String sql = """
                SELECT c.id,
                       c.nombre AS categoria_nombre,
                       COUNT(p.id) AS total_productos,
                       COALESCE(SUM(p.stock), 0) AS unidades_stock,
                       COALESCE(AVG(p.precio), 0.00) AS precio_medio
                FROM categorias c
                LEFT JOIN productos p ON p.categoria_id = c.id
                GROUP BY c.id, c.nombre
                ORDER BY c.id ASC
                """;
        List<String> resultados = new ArrayList<>();
        try (Connection conn = ConexionJDBC.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                resultados.add(String.format(Locale.US,
                        "Categoría [#%d] %-13s -> %2d productos | Stock total: %3d uds | Precio medio: %8.2f EUR",
                        rs.getInt("id"),
                        rs.getString("categoria_nombre"),
                        rs.getInt("total_productos"),
                        rs.getInt("unidades_stock"),
                        rs.getBigDecimal("precio_medio")));
            }
        }
        return resultados;
    }

    private String formatearFilaProducto(ResultSet rs) throws SQLException {
        return String.format(Locale.US,
                "[#%02d] %-8s | %-34s | Color: %-7s | %8.2f EUR | Stock: %2d | cat_id=%d",
                rs.getInt("id"),
                rs.getString("referencia"),
                rs.getString("nombre"),
                rs.getString("color"),
                rs.getBigDecimal("precio"),
                rs.getInt("stock"),
                rs.getInt("categoria_id"));
    }
}
