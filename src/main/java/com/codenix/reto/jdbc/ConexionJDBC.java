package com.codenix.reto.jdbc;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

// Clase para abrir conexiones JDBC con MySQL, leer la configuración y cerrar recursos.
public final class ConexionJDBC {

    public static final String KEY_DRIVER = "CODENIX_DB_DRIVER";
    public static final String KEY_URL = "CODENIX_DB_URL";
    public static final String KEY_USER = "CODENIX_DB_USER";
    public static final String KEY_PASSWORD = "CODENIX_DB_PASSWORD";

    private static final String DEFAULT_MYSQL_DRIVER = "com.mysql.cj.jdbc.Driver";
    private static final String RECURSO_LOCAL = "db.properties";
    private static final String RECURSO_PLANTILLA = "db.properties.example";

    // Guardamos aquí los datos básicos al comprobar si la BD está activa
    public record EstadoConexion(
            boolean disponible,
            String sgbdNombre,
            String sgbdVersion,
            String driverNombre,
            String driverVersion,
            String url,
            String usuario
    ) {
    }

    private ConexionJDBC() {
    }

    // Lee los datos de conexión: primero mira variables de entorno y si no usa db.properties
    public static Properties cargarConfiguracion() throws SQLException {
        Properties base = new Properties();
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        if (cl == null) {
            cl = ConexionJDBC.class.getClassLoader();
        }

        // db.properties es el archivo local (está en .gitignore para no subir contraseñas)
        String[] recursos = {RECURSO_LOCAL, RECURSO_PLANTILLA};
        for (String nombreRecurso : recursos) {
            try (InputStream in = cl.getResourceAsStream(nombreRecurso)) {
                if (in != null) {
                    try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                        base.load(reader);
                    }
                    break;
                }
            } catch (IOException e) {
                throw new SQLException("Error al leer el archivo '" + nombreRecurso + "': " + e.getMessage(), e);
            }
        }

        Properties efectiva = new Properties();
        efectiva.setProperty("db.driver", resolverValor(KEY_DRIVER, base.getProperty("db.driver", DEFAULT_MYSQL_DRIVER)));
        efectiva.setProperty("db.url", resolverValor(KEY_URL, base.getProperty("db.url", "")));
        efectiva.setProperty("db.user", resolverValor(KEY_USER, base.getProperty("db.user", "")));
        efectiva.setProperty("db.password", resolverValor(KEY_PASSWORD, base.getProperty("db.password", "")));
        return efectiva;
    }

    private static String resolverValor(String claveEntorno, String valorPorDefecto) {
        String propSistema = System.getProperty(claveEntorno);
        if (propSistema != null) {
            return propSistema;
        }
        String varEntorno = System.getenv(claveEntorno);
        if (varEntorno != null) {
            return varEntorno;
        }
        return valorPorDefecto != null ? valorPorDefecto : "";
    }

    // Abre y devuelve una conexión con la base de datos del reto
    public static Connection getConnection() throws SQLException {
        Properties cfg = cargarConfiguracion();
        String driver = cfg.getProperty("db.driver");
        String url = cfg.getProperty("db.url");
        String user = cfg.getProperty("db.user");
        String password = cfg.getProperty("db.password");

        if (url == null || url.isBlank()) {
            throw new SQLException("Falta configurar db.url en db.properties.", "08001");
        }
        // Si sigue puesto el texto de ejemplo avisamos para que creen su db.properties
        if (user.startsWith("<TU_")) {
            throw new SQLException(
                    "Faltan tus credenciales locales: copia db.properties.example a db.properties.",
                    "28000");
        }

        cargarDriver(driver);
        return DriverManager.getConnection(url, user, password);
    }

    // Método sobrecargado para poder probar fallos pasando una URL o usuario erróneos
    public static Connection getConnection(String url, String user, String password) throws SQLException {
        if (url == null || url.isBlank()) {
            throw new SQLException("La URL JDBC no puede estar vacía.", "08001");
        }
        return DriverManager.getConnection(url, user, password);
    }

    private static void cargarDriver(String driverClassName) throws SQLException {
        if (driverClassName == null || driverClassName.isBlank()) {
            return;
        }
        try {
            Class.forName(driverClassName);
        } catch (ClassNotFoundException e) {
            throw new SQLException("No se encontró el driver JDBC: " + driverClassName, "08001", e);
        }
    }

    // Lanza un SELECT 1 sencillo para comprobar que MySQL está encendido y responde
    public static EstadoConexion comprobarDisponibilidad() throws SQLException {
        try (Connection conn = getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT 1")) {

            boolean valida = conn.isValid(3) && rs.next() && rs.getInt(1) == 1;
            DatabaseMetaData meta = conn.getMetaData();
            return new EstadoConexion(
                    valida,
                    meta.getDatabaseProductName(),
                    meta.getDatabaseProductVersion(),
                    meta.getDriverName(),
                    meta.getDriverVersion(),
                    meta.getURL(),
                    meta.getUserName()
            );
        }
    }

    public static String getUrl() throws SQLException {
        return cargarConfiguracion().getProperty("db.url");
    }

    public static String getDriver() throws SQLException {
        return cargarConfiguracion().getProperty("db.driver");
    }

    // Reutilizamos esta misma configuración en el Laboratorio 2 (Hibernate/JPA)
    public static Map<String, Object> obtenerPropiedadesJpa() throws SQLException {
        Properties cfg = cargarConfiguracion();
        String user = cfg.getProperty("db.user");
        if (user.startsWith("<TU_")) {
            throw new SQLException("Configura db.properties antes de iniciar JPA.");
        }
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("jakarta.persistence.jdbc.driver", cfg.getProperty("db.driver"));
        props.put("jakarta.persistence.jdbc.url", cfg.getProperty("db.url"));
        props.put("jakarta.persistence.jdbc.user", user);
        props.put("jakarta.persistence.jdbc.password", cfg.getProperty("db.password"));
        return props;
    }

    // Cierra ResultSet, Statement o Connection sin dejar conexiones abiertas
    public static void cerrarRecursos(AutoCloseable... recursos) {
        if (recursos == null) {
            return;
        }
        for (AutoCloseable recurso : recursos) {
            if (recurso != null) {
                try {
                    recurso.close();
                } catch (Exception e) {
                    System.err.println("[AVISO JDBC] Error cerrando recurso: " + e.getMessage());
                }
            }
        }
    }

    public static void cerrar(ResultSet rs) {
        cerrarRecursos(rs);
    }

    public static void cerrar(Statement st) {
        cerrarRecursos(st);
    }

    public static void cerrar(Connection conn) {
        cerrarRecursos(conn);
    }

    // Saca un texto claro con el código SQLState y el código de error de MySQL
    public static String formatearErrorSql(SQLException e) {
        StringBuilder sb = new StringBuilder();
        SQLException actual = e;
        int indice = 1;
        while (actual != null) {
            if (indice > 1) {
                sb.append(" | Causa #").append(indice).append(": ");
            }
            sb.append(actual.getClass().getSimpleName())
              .append(" [SQLState=").append(actual.getSQLState())
              .append(", ErrorCode=").append(actual.getErrorCode())
              .append("]: ").append(actual.getMessage());
            actual = actual.getNextException();
            indice++;
        }
        return sb.toString();
    }
}
