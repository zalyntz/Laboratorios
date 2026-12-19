package com.codenix.reto.orm.repository;

import com.codenix.reto.jdbc.ConexionJDBC;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import jakarta.persistence.PersistenceException;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

// Clase auxiliar para crear el EntityManagerFactory reutilizando los datos de ConexionJDBC
public final class JpaUtil {

    public static final String PERSISTENCE_UNIT = "CodeNixPU";
    private static volatile EntityManagerFactory emf;

    static {
        // Ocultamos los avisos internos de arranque de Hibernate para ver limpia la consola
        String nivel = System.getProperty("codenix.hibernate.log", "OFF");
        Logger.getLogger("org.hibernate").setLevel(Level.parse(nivel));
    }

    private JpaUtil() {
    }

    public static synchronized EntityManagerFactory getEntityManagerFactory() {
        if (emf == null || !emf.isOpen()) {
            emf = construirFactory(Map.of());
        }
        return emf;
    }

    // Usado en los tests para pasar propiedades extra (por ejemplo estadísticas de consultas)
    public static synchronized void inicializarConPropiedades(Map<String, Object> propiedadesExtra) {
        shutdown();
        emf = construirFactory(propiedadesExtra);
    }

    private static EntityManagerFactory construirFactory(Map<String, Object> propiedadesExtra) {
        try {
            // Pasamos aquí usuario, contraseña y URL para no ponerlos fijos en persistence.xml
            Map<String, Object> props = new LinkedHashMap<>(ConexionJDBC.obtenerPropiedadesJpa());
            if (propiedadesExtra != null) {
                props.putAll(propiedadesExtra);
            }
            return Persistence.createEntityManagerFactory(PERSISTENCE_UNIT, props);
        } catch (SQLException e) {
            throw new PersistenceException("Error leyendo configuración desde ConexionJDBC: " + e.getMessage(), e);
        }
    }

    public static EntityManager getEntityManager() {
        return getEntityManagerFactory().createEntityManager();
    }

    public static synchronized void shutdown() {
        if (emf != null && emf.isOpen()) {
            emf.close();
        }
        emf = null;
    }
}
