package com.codenix.reto.jdbc;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Scanner;

// Clase principal para probar el Laboratorio 1 (JDBC).
// Sin argumentos lanza todas las pruebas seguidas; con --menu abre un menú por consola.
public class MainJdbc {

    public static void main(String[] args) {
        if (args.length > 0 && "--menu".equalsIgnoreCase(args[0])) {
            ejecutarConsolaInteractiva();
        } else {
            ejecutarBateriaComprobaciones();
        }
    }

    public static void ejecutarBateriaComprobaciones() {
        System.out.println("=====================================================================================");
        System.out.println("  UD3 · LABORATORIO 1: CONEXIÓN Y CONSULTAS JDBC EN EL RETO CODENIX (MySQL 8.0)");
        System.out.println("=====================================================================================");

        ProductoJdbcDao dao = new ProductoJdbcDao();

        try {
            // 1. Comprobamos que MySQL responde bien
            System.out.println("\n[1] COMPROBACIÓN DE CONEXIÓN Y DISPONIBILIDAD DE LA BASE DE DATOS:");
            ConexionJDBC.EstadoConexion estado = ConexionJDBC.comprobarDisponibilidad();
            System.out.println("    Conexión activa y verificada (SELECT 1): " + estado.disponible());
            System.out.println("    SGBD   : " + estado.sgbdNombre() + " " + estado.sgbdVersion());
            System.out.println("    Driver : " + estado.driverNombre() + " (" + estado.driverVersion() + ")");
            System.out.println("    URL    : " + estado.url());
            System.out.println("    Usuario: " + estado.usuario());

            // 2. Listamos todos los productos de la tabla
            System.out.println("\n[2] CONSULTA DE TODOS LOS REGISTROS DE LA TABLA 'productos':");
            List<String> todos = dao.consultarTodos();
            imprimirResultados(todos, "La tabla 'productos' no contiene registros.");
            System.out.println("    -> Total de productos recuperados: " + todos.size());

            // 3. Buscamos por ID (uno que existe y otro que no)
            System.out.println("\n[3] BÚSQUEDA POR IDENTIFICADOR (PreparedStatement WHERE id = ?):");
            System.out.println("  3.a) Identificador existente (id = 2):");
            String prodExistente = dao.consultarPorId(2);
            System.out.println("       " + (prodExistente != null ? prodExistente : "Sin resultados."));

            System.out.println("  3.b) Identificador inexistente (id = 999):");
            String prodInexistente = dao.consultarPorId(999);
            System.out.println("       " + (prodInexistente != null
                    ? prodInexistente
                    : "[SIN RESULTADOS] No existe ningún producto con id = 999 en la base de datos."));

            // 4. Buscamos por texto parcial con LIKE
            System.out.println("\n[4] BÚSQUEDA PARAMETRIZADA POR ATRIBUTO SIGNIFICATIVO (LIKE sobre 'nombre'):");
            System.out.println("  4.a) Término con coincidencias ('gaming'):");
            imprimirResultados(dao.buscarPorNombreParcial("gaming"),
                    "[SIN RESULTADOS] No se encontraron productos con el término 'gaming'.");

            System.out.println("  4.b) Término sin coincidencias ('cuántico'):");
            imprimirResultados(dao.buscarPorNombreParcial("cuántico"),
                    "[SIN RESULTADOS] La búsqueda parcial '%cuántico%' devolvió 0 filas (gestionado sin errores).");

            System.out.println("  4.c) Término con comodín SQL literal ('100%'):");
            imprimirResultados(dao.buscarPorNombreParcial("100%"),
                    "[SIN RESULTADOS] Comodín '%' escapado correctamente (0 falsos positivos).");

            // 5. Filtro por precio máximo y stock mínimo
            System.out.println("\n[5] BÚSQUEDA PARAMETRIZADA MULTICRITERIO (precio <= 100.00 EUR AND stock >= 15):");
            imprimirResultados(dao.buscarPorPrecioMaximoYStockMinimo(new BigDecimal("100.00"), 15),
                    "[SIN RESULTADOS] Ningún producto cumple el filtro de precio y stock.");

            // 6. Consultas uniendo productos y categorias con JOIN
            System.out.println("\n[6] CONSULTAS DE RELACIONES MEDIANTE JOIN ('productos' <-> 'categorias'):");
            System.out.println("  6.a) INNER JOIN completo (cada producto junto con el nombre de su categoría):");
            List<String> joinCompleto = dao.consultarProductosConCategoriaJoin();
            imprimirResultados(joinCompleto, "[SIN RESULTADOS] No hay productos asociados a categorías.");

            System.out.println("  6.b) INNER JOIN parametrizado filtrando por categoría ('Componentes'):");
            imprimirResultados(dao.consultarProductosPorCategoriaJoin("Componentes"),
                    "[SIN RESULTADOS] No hay productos en la categoría 'Componentes'.");

            System.out.println("  6.c) LEFT JOIN + GROUP BY (incluye categorías con 0 productos como 'Portátiles'):");
            imprimirResultados(dao.consultarResumenCategoriasLeftJoin(),
                    "[SIN RESULTADOS] No existen categorías registradas.");

        } catch (SQLException e) {
            System.err.println("\n[ERROR SQL INESPERADO] " + ConexionJDBC.formatearErrorSql(e));
        }

        // 7. Forzamos dos errores de conexión para comprobar que se capturan bien
        System.out.println("\n[7] COMPROBACIÓN DE GESTIÓN DE ERRORES DE CONEXIÓN:");
        System.out.println("  7.a) Intento de conexión a puerto inalcanzable (127.0.0.1:3399, timeout 2s):");
        try (Connection ignored = ConexionJDBC.getConnection(
                "jdbc:mysql://127.0.0.1:3399/codenix_reto?connectTimeout=2000&useSSL=false",
                "root", "incorrecta")) {
            System.out.println("       [ERROR] La conexión inválida no debería haberse establecido.");
        } catch (SQLException e) {
            System.out.println("       [OK - ERROR CAPTURADO] " + ConexionJDBC.formatearErrorSql(e));
        }

        System.out.println("  7.b) Intento de conexión con usuario inválido en el servidor activo:");
        try {
            String urlBaseInexistente = ConexionJDBC.getUrl().replace("codenix_reto", "bd_inexistente_reto");
            try (Connection ignored = ConexionJDBC.getConnection(urlBaseInexistente, "usuario_invalido", "clave_erronea")) {
                System.out.println("       [ERROR] La conexión con credenciales inválidas no debería abrirse.");
            }
        } catch (SQLException e) {
            System.out.println("       [OK - ERROR CAPTURADO] " + ConexionJDBC.formatearErrorSql(e));
        }

        System.out.println("\n=====================================================================================");
        System.out.println("  FIN DE LAS COMPROBACIONES DEL LABORATORIO 1 (UD3 · JDBC)");
        System.out.println("=====================================================================================");
    }

    // Menú sencillo por consola para probar las consultas a mano
    private static void ejecutarConsolaInteractiva() {
        ProductoJdbcDao dao = new ProductoJdbcDao();
        try (Scanner scanner = new Scanner(System.in)) {
            int opcion = -1;
            while (opcion != 0) {
                System.out.println("\n--- CONSOLA INTERACTIVA JDBC · RETO CODENIX ---");
                System.out.println("1. Verificar disponibilidad de la base de datos");
                System.out.println("2. Listar todos los productos");
                System.out.println("3. Buscar producto por ID");
                System.out.println("4. Buscar productos por nombre parcial (LIKE)");
                System.out.println("5. Consultar productos con su categoría (INNER JOIN)");
                System.out.println("6. Consultar resumen de todas las categorías (LEFT JOIN)");
                System.out.println("0. Salir");
                System.out.print("Seleccione una opción: ");

                String entrada = scanner.nextLine().trim();
                if (entrada.isEmpty()) {
                    continue;
                }
                try {
                    opcion = Integer.parseInt(entrada);
                    switch (opcion) {
                        case 1 -> {
                            ConexionJDBC.EstadoConexion st = ConexionJDBC.comprobarDisponibilidad();
                            System.out.println("Disponible: " + st.disponible() + " | " + st.sgbdNombre() + " " + st.sgbdVersion());
                        }
                        case 2 -> imprimirResultados(dao.consultarTodos(), "Sin productos.");
                        case 3 -> {
                            System.out.print("ID del producto: ");
                            int id = Integer.parseInt(scanner.nextLine().trim());
                            String fila = dao.consultarPorId(id);
                            System.out.println(fila != null ? fila : "No existe producto con id=" + id);
                        }
                        case 4 -> {
                            System.out.print("Texto a buscar en el nombre: ");
                            imprimirResultados(dao.buscarPorNombreParcial(scanner.nextLine()), "Sin coincidencias.");
                        }
                        case 5 -> imprimirResultados(dao.consultarProductosConCategoriaJoin(), "Sin resultados.");
                        case 6 -> imprimirResultados(dao.consultarResumenCategoriasLeftJoin(), "Sin categorías.");
                        case 0 -> System.out.println("Cerrando consola JDBC...");
                        default -> System.out.println("Opción no válida.");
                    }
                } catch (NumberFormatException e) {
                    System.out.println("Introduce un número válido.");
                } catch (SQLException e) {
                    System.out.println("Error JDBC: " + ConexionJDBC.formatearErrorSql(e));
                }
            }
        }
    }

    private static void imprimirResultados(List<String> filas, String mensajeSiVacio) {
        if (filas == null || filas.isEmpty()) {
            System.out.println("       " + mensajeSiVacio);
            return;
        }
        for (String fila : filas) {
            System.out.println("       " + fila);
        }
    }
}
