package com.codenix.reto;

import com.codenix.reto.jdbc.ConexionJDBC;
import com.codenix.reto.jdbc.ProductoJdbcDao;
import com.codenix.reto.orm.model.Categoria;
import com.codenix.reto.orm.model.Producto;
import com.codenix.reto.orm.repository.JpaUtil;
import com.codenix.reto.orm.service.CatalogoService;
import com.codenix.reto.orm.service.ReglaNegocioException;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Suite integral de pruebas automatizadas JUnit 5 para verificar tanto el Laboratorio 1 (UD3 · JDBC)
 * como el Laboratorio 2 (UD4 · ORM Hibernate/JPA) sobre el esquema SQL real del RETO CodeNix.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class PersistenciaRetoTest {

    private static ProductoJdbcDao jdbcDao;
    private static CatalogoService ormService;

    @BeforeAll
    static void setUpAll() throws SQLException, IOException {
        System.setProperty(ConexionJDBC.KEY_DRIVER, "org.h2.Driver");
        System.setProperty(ConexionJDBC.KEY_URL,
                "jdbc:h2:mem:codenix_reto;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        System.setProperty(ConexionJDBC.KEY_USER, "sa");
        System.setProperty(ConexionJDBC.KEY_PASSWORD, "");

        // Ejecutamos los mismos scripts DDL y DML del repositorio (adaptando únicamente sentencias CREATE/USE DATABASE)
        try (Connection conn = ConexionJDBC.getConnection();
             Statement st = conn.createStatement()) {
            ejecutarScriptSql(st, Path.of("sql", "01_esquema_codenix.sql"));
            ejecutarScriptSql(st, Path.of("sql", "02_datos_codenix.sql"));
        }

        // Validamos el esquema con hibernate.hbm2ddl.auto = validate y activamos estadísticas SQL
        JpaUtil.inicializarConPropiedades(Map.of(
                "hibernate.hbm2ddl.auto", "validate",
                "hibernate.generate_statistics", "true"
        ));

        jdbcDao = new ProductoJdbcDao();
        ormService = new CatalogoService();
    }

    private static void ejecutarScriptSql(Statement st, Path ruta) throws IOException, SQLException {
        String contenido = Files.readString(ruta, StandardCharsets.UTF_8);
        StringBuilder bloque = new StringBuilder();
        for (String linea : contenido.split("\\R")) {
            String limpia = linea.trim();
            if (limpia.isEmpty() || limpia.startsWith("--")) {
                continue;
            }
            String upper = limpia.toUpperCase();
            if (upper.startsWith("CREATE DATABASE") || upper.startsWith("USE ")
                    || upper.startsWith("CHARACTER SET") || upper.startsWith("COLLATE ")) {
                continue;
            }
            // Quitamos cláusulas específicas de tabla MySQL al final del CREATE TABLE para H2 en memoria
            limpia = limpia.replace("ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci", "");
            bloque.append(limpia).append(' ');
            if (limpia.endsWith(";")) {
                st.execute(bloque.toString());
                bloque.setLength(0);
            }
        }
    }

    @AfterAll
    static void tearDownAll() {
        JpaUtil.shutdown();
        System.clearProperty(ConexionJDBC.KEY_DRIVER);
        System.clearProperty(ConexionJDBC.KEY_URL);
        System.clearProperty(ConexionJDBC.KEY_USER);
        System.clearProperty(ConexionJDBC.KEY_PASSWORD);
    }

    // =========================================================================
    // PRUEBAS LABORATORIO 1 (UD3 · JDBC)
    // =========================================================================

    @Test
    @Order(1)
    @DisplayName("UD3 · Conexión, disponibilidad y metadatos JDBC")
    void ud3ComprobarDisponibilidadYConexion() throws SQLException {
        ConexionJDBC.EstadoConexion estado = ConexionJDBC.comprobarDisponibilidad();
        assertTrue(estado.disponible());
        assertNotNull(estado.sgbdNombre());
        try (Connection conn = ConexionJDBC.getConnection()) {
            assertFalse(conn.isClosed());
        }
    }

    @Test
    @Order(2)
    @DisplayName("UD3 · Consultas JDBC: todos, por ID, LIKE parametrizado y JOIN")
    void ud3ConsultasJdbcYRelacionesJoin() throws SQLException {
        assertEquals(12, jdbcDao.consultarTodos().size());

        String prod2 = jdbcDao.consultarPorId(2);
        assertNotNull(prod2);
        assertTrue(prod2.contains("PC Gaming Intel"));
        assertNull(jdbcDao.consultarPorId(999));

        List<String> gaming = jdbcDao.buscarPorNombreParcial("gaming");
        assertEquals(5, gaming.size());
        assertTrue(jdbcDao.buscarPorNombreParcial("termino_inexistente_xyz").isEmpty());

        List<String> baratosConStock = jdbcDao.buscarPorPrecioMaximoYStockMinimo(new BigDecimal("100.00"), 15);
        assertEquals(4, baratosConStock.size());

        assertEquals(12, jdbcDao.consultarProductosConCategoriaJoin().size());
        assertEquals(6, jdbcDao.consultarProductosPorCategoriaJoin("Componentes").size());

        List<String> resumenLeftJoin = jdbcDao.consultarResumenCategoriasLeftJoin();
        assertEquals(4, resumenLeftJoin.size());
        assertTrue(resumenLeftJoin.stream().anyMatch(fila -> fila.contains("Portátiles") && fila.contains("0 productos")));
    }

    @Test
    @Order(3)
    @DisplayName("UD3 · Captura controlada de error de conexión JDBC")
    void ud3ErrorConexionInvalida() {
        SQLException ex = assertThrows(SQLException.class, () ->
                ConexionJDBC.getConnection("jdbc:h2:tcp://127.0.0.1:9999/inexistente", "sa", "mal"));
        String detalle = ConexionJDBC.formatearErrorSql(ex);
        assertTrue(detalle.contains("SQLState="));
    }

    // =========================================================================
    // PRUEBAS LABORATORIO 2 (UD4 · ORM HIBERNATE / JPA)
    // =========================================================================

    @Test
    @Order(4)
    @DisplayName("UD4 · Prevención del problema N+1 con LAZY + JOIN FETCH (1 única consulta SQL)")
    void ud4ListarTodosEjecutaUnaUnicaConsultaSqlSinNMasUno() {
        Statistics stats = JpaUtil.getEntityManagerFactory()
                .unwrap(SessionFactory.class)
                .getStatistics();
        stats.clear();

        List<Producto> productos = ormService.listarTodosProductos();
        assertEquals(12, productos.size());
        // Accedemos al nombre de la categoría fuera del EntityManager: sin LazyInitializationException y con 1 sola query
        productos.forEach(p -> assertNotNull(p.getCategoria().getNombre()));
        assertEquals(1L, stats.getPrepareStatementCount(),
                "listarTodos() con JOIN FETCH debe emitir exactamente 1 sentencia SQL, evitando N+1.");
    }

    @Test
    @Order(5)
    @DisplayName("UD4 · CRUD completo sobre Producto + reglas de negocio")
    void ud4CrudCompletoYReglasNegocio() {
        assertEquals(4L, ormService.contarCategorias());
        assertEquals(12L, ormService.contarProductos());

        // CREATE
        Producto nuevo = ormService.registrarProducto(
                "PROD-TEST-01", "Portátil Ultrabook 14", "Chasis aluminio", "Plata",
                new BigDecimal("1099.50"), 10, "pc_gaming", "Portátiles");
        assertNotNull(nuevo.getId());
        assertEquals(13L, ormService.contarProductos());

        // READ + UPDATE
        nuevo.setPrecio(new BigDecimal("999.95"));
        nuevo.setStock(14);
        ormService.actualizarProducto(nuevo);

        Producto recargado = ormService.buscarProductoPorId(nuevo.getId());
        assertEquals(0, new BigDecimal("999.95").compareTo(recargado.getPrecio()));
        assertEquals(14, recargado.getStock());

        // Reglas de negocio de validación
        assertThrows(ReglaNegocioException.class, () -> ormService.registrarProducto(
                "PROD-ERR", "Precio Cero", "Desc", "Negro", BigDecimal.ZERO, 5, "img", "Periféricos"));
        assertThrows(ReglaNegocioException.class, () -> ormService.registrarProducto(
                "PROD-ERR", "Stock Negativo", "Desc", "Negro", new BigDecimal("10.00"), -1, "img", "Periféricos"));
        assertThrows(ReglaNegocioException.class, () -> ormService.registrarProducto(
                "PROD-001", "Duplicado", "Desc", "Negro", new BigDecimal("10.00"), 1, "img", "Periféricos"));

        // Categoría inactiva bloquea altas y reasignaciones
        ormService.cambiarEstadoCategoria("Portátiles", false);
        assertThrows(ReglaNegocioException.class, () -> ormService.registrarProducto(
                "PROD-INACT", "Bloqueado", "Desc", "Negro", new BigDecimal("500.00"), 2, "img", "Portátiles"));
        ormService.cambiarEstadoCategoria("Portátiles", true);

        // Reasignación de categoría y venta individual
        Producto reasignado = ormService.reasignarCategoriaProducto(nuevo.getId(), "Sobremesas");
        assertEquals("Sobremesas", reasignado.getCategoria().getNombre());

        Producto vendido = ormService.venderUnidadesProducto(nuevo.getId(), 4);
        assertEquals(10, vendido.getStock());
        assertThrows(ReglaNegocioException.class, () -> ormService.venderUnidadesProducto(nuevo.getId(), 50));

        // DELETE
        assertTrue(ormService.eliminarProducto(nuevo.getId()));
        assertFalse(ormService.eliminarProducto(99999));
        assertEquals(12L, ormService.contarProductos());
    }

    @Test
    @Order(6)
    @DisplayName("UD4 · Consultas JPQL y navegación bidireccional Categoria <-> Producto")
    void ud4ConsultasRelacionadasBidireccionales() {
        Categoria componentes = ormService.obtenerCategoriaConProductos("Componentes");
        assertNotNull(componentes);
        assertEquals(6, componentes.getProductos().size());

        Categoria portatiles = ormService.obtenerCategoriaConProductos("Portátiles");
        assertNotNull(portatiles);
        assertTrue(portatiles.getProductos().isEmpty());

        assertEquals(5, ormService.buscarProductosPorNombre("gaming").size());
        assertEquals(5, ormService.buscarProductosPorRangoPrecio(
                new BigDecimal("50.00"), new BigDecimal("200.00")).size());
    }

    @Test
    @Order(7)
    @DisplayName("UD4 · Transacciones ORM: COMMIT y ROLLBACK sin modificaciones parciales")
    void ud4TransaccionesCommitYRollback() {
        // 1) ROLLBACK en actualización multi-producto (procesarPedidoPack)
        int stockPlacaInicial = ormService.buscarProductoPorId(3).getStock();
        int stockMonitorInicial = ormService.buscarProductoPorId(9).getStock();

        Map<Integer, Integer> pedidoInvalido = new LinkedHashMap<>();
        pedidoInvalido.put(3, 5);   // Válido (30 -> 25 en memoria/flush)
        pedidoInvalido.put(9, 99);  // Falla por stock insuficiente (solo hay 4)

        assertThrows(ReglaNegocioException.class, () -> ormService.procesarPedidoPack(pedidoInvalido));
        assertEquals(stockPlacaInicial, ormService.buscarProductoPorId(3).getStock(),
                "Tras el rollback del pedido pack, el stock del primer producto no debe quedar descontado.");
        assertEquals(stockMonitorInicial, ormService.buscarProductoPorId(9).getStock());

        // 2) COMMIT + ROLLBACK en alta multi-entidad (Categoria + Lote de Productos)
        long catsBase = ormService.contarCategorias();
        long prodsBase = ormService.contarProductos();

        Categoria creada = ormService.registrarCategoriaConLoteProductos(
                "Redes y Conectividad",
                "Routers Wi-Fi 7 y switches 2.5G",
                List.of(
                        new Producto("PROD-NET-1", "Router Wi-Fi 7 Gaming", "Tribanda", "Negro",
                                new BigDecimal("249.00"), 8, "placa_base", null),
                        new Producto("PROD-NET-2", "Switch 8 Puertos 2.5GbE", "No gestionable", "Gris",
                                new BigDecimal("89.90"), 15, "fuente_750w", null)
                )
        );
        assertNotNull(creada.getId());
        assertEquals(catsBase + 1, ormService.contarCategorias());
        assertEquals(prodsBase + 2, ormService.contarProductos());

        // Ahora forzamos fallo en el 2º producto por referencia duplicada (PROD-001)
        assertThrows(RuntimeException.class, () -> ormService.registrarCategoriaConLoteProductos(
                "Domótica Fallida",
                "No debe persistirse",
                List.of(
                        new Producto("PROD-DOM-1", "Sensor Inteligente", "Zigbee", "Blanco",
                                new BigDecimal("29.90"), 20, "raton_gaming", null),
                        new Producto("PROD-001", "Referencia Duplicada", "Fuerza violación UNIQUE", "Negro",
                                new BigDecimal("19.90"), 5, "tv_qled", null)
                )
        ));

        assertNull(ormService.obtenerCategoriaConProductos("Domótica Fallida"),
                "La categoría no debe persistirse si falló un producto del lote.");
        assertNull(ormService.buscarProductoPorReferencia("PROD-DOM-1"),
                "El primer producto del lote debe revertirse cuando falla el segundo.");
        assertEquals(catsBase + 1, ormService.contarCategorias());
        assertEquals(prodsBase + 2, ormService.contarProductos());

        // Limpieza
        assertTrue(ormService.eliminarCategoriaConProductos(creada.getId()));
        assertEquals(catsBase, ormService.contarCategorias());
        assertEquals(prodsBase, ormService.contarProductos());
    }

    @Test
    @Order(8)
    @DisplayName("UD3 y UD4 · Comodines literales en LIKE y borrado protegido de Categoría")
    void ud3YUd4ComodinesLikeYBorradoCategoria() throws SQLException {
        // 1) Caracteres comodín literales '%' y '_' NO deben hacer match universal en JDBC ni en ORM
        assertTrue(jdbcDao.buscarPorNombreParcial("%").isEmpty(),
                "Buscar '%' literal en JDBC no debe devolver todos los productos.");
        assertTrue(jdbcDao.buscarPorNombreParcial("100%").isEmpty());
        assertTrue(ormService.buscarProductosPorNombre("%").isEmpty(),
                "Buscar '%' literal en JPQL no debe devolver todos los productos.");
        assertTrue(ormService.buscarProductosPorNombre("_").isEmpty(),
                "Buscar '_' literal en JPQL no debe devolver todos los productos.");

        // 2) No se puede eliminar una categoría con productos asociados (ON DELETE RESTRICT)
        assertThrows(ReglaNegocioException.class, () -> ormService.eliminarCategoriaVacia("Componentes"));

        // 3) Sí se puede crear y eliminar una categoría vacía
        Categoria temporal = ormService.crearCategoria("Temporal Vacía", "Categoría sin productos");
        assertNotNull(temporal.getId());
        assertTrue(ormService.eliminarCategoriaVacia("Temporal Vacía"));
        assertFalse(ormService.eliminarCategoriaVacia("Temporal Vacía"));
    }
}
