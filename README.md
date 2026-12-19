# Estructura del repositorio

```text
Laboratorios/
├── sql/
│   ├── 01_esquema_codenix.sql          # Creación de la BD codenix_reto y tablas categorias y productos
│   ├── 02_datos_codenix.sql            # Inserción de las categorías y los 12 productos del catálogo
│   └── codenix_reto_completo.sql       # Script completo para importar en MySQL
├── src/
│   ├── main/java/com/codenix/reto/
│   │   ├── jdbc/                       # UD3: ConexionJDBC, ProductoJdbcDao y MainJdbc
│   │   └── orm/                        # UD4: capas model, repository, service y ui
│   ├── main/resources/
│   │   ├── db.properties.example       # Plantilla de conexión JDBC
│   │   └── META-INF/persistence.xml    # Configuración de Hibernate / JPA (CodeNixPU)
│   └── test/java/com/codenix/reto/
│       └── PersistenciaRetoTest.java   # Pruebas JUnit 5 de los dos laboratorios
├── evidencias/
│   ├── ud3_jdbc_evidencia.txt          # Evidencia de ejecución del Laboratorio 1 (JDBC)
│   ├── ud4_orm_evidencia.txt           # Evidencia de ejecución del Laboratorio 2 (ORM)
│   └── junit_tests_evidencia.txt       # Evidencia de los tests JUnit 5
├── UD3-JDBC-RETO.md                    # Memoria del Laboratorio 1 (UD3 · JDBC)
└── UD4-ORM-RETO.md                     # Memoria del Laboratorio 2 (UD4 · ORM)
```
