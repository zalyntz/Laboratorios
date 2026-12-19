# UD3 · Laboratorio 1: Conexión JDBC con la base de datos del RETO (CodeNix)

## 1. Configuración de JDBC

- **Sistema gestor de bases de datos:** MySQL 8.0 (base de datos `codenix_reto`, motor `InnoDB`).
- **Controlador JDBC:** `com.mysql:mysql-connector-j:9.1.0` declarado en [build.gradle.kts](./build.gradle.kts).
- **Script de base de datos:** [sql/codenix_reto_completo.sql](./sql/codenix_reto_completo.sql).
- **Configuración de conexión:**
  - En el repositorio se incluye únicamente la plantilla [db.properties.example](./src/main/resources/db.properties.example) sin credenciales reales.
  - El archivo local `db.properties` está excluido en [.gitignore](./.gitignore).
  - La clase [ConexionJDBC.java](./src/main/java/com/codenix/reto/jdbc/ConexionJDBC.java) carga los parámetros desde variables de entorno (`CODENIX_DB_*`) o desde `db.properties`.

### Ejecución
1. Importar la base de datos en MySQL: `SOURCE sql/codenix_reto_completo.sql;`
2. Copiar `src/main/resources/db.properties.example` a `src/main/resources/db.properties` con el usuario y contraseña de MySQL.
3. Ejecutar `./gradlew runJdbc --console=plain` (o `./gradlew runJdbc --args="--menu" --console=plain` para abrir el menú por consola).

---

## 2. Tablas seleccionadas

Se han utilizado las dos tablas del catálogo del reto **CodeNix**:

| Tabla | Rol | Columnas principales | Claves y relaciones |
| :--- | :--- | :--- | :--- |
| `productos` | Tabla principal | `id`, `referencia`, `nombre`, `descripcion`, `color`, `precio`, `stock`, `imagen`, `categoria_id` | `PK (id)` autoincremental, `UNIQUE (referencia)`, `FK (categoria_id) -> categorias(id)` |
| `categorias` | Tabla relacionada | `id`, `nombre`, `descripcion`, `activa` | `PK (id)` autoincremental, `UNIQUE (nombre)` |

Datos iniciales del catálogo: 12 productos (`PROD-001` a `PROD-012`) repartidos en `Periféricos`, `Sobremesas`, `Componentes` y `Portátiles`.

---

## 3. Clase de conexión y consultas realizadas

### Clase de conexión: [ConexionJDBC.java](./src/main/java/com/codenix/reto/jdbc/ConexionJDBC.java)
- `getConnection()`: devuelve un objeto `Connection` hacia MySQL.
- `comprobarDisponibilidad()`: verifica con `conn.isValid(3)` y `SELECT 1` que la base de datos está disponible.
- `obtenerPropiedadesJpa()`: permite reutilizar la configuración de conexión desde otras clases.
- `cerrarRecursos(...)` y `formatearErrorSql(...)`: cierre ordenado de `ResultSet`, `Statement` y `Connection` y formato de errores `SQLException`.

### Consultas SQL: [ProductoJdbcDao.java](./src/main/java/com/codenix/reto/jdbc/ProductoJdbcDao.java)

1. **Recuperar todos los registros (`consultarTodos`):**
   ```sql
   SELECT id, referencia, nombre, color, precio, stock, categoria_id
   FROM productos ORDER BY id ASC
   ```
2. **Recuperar un registro por su identificador (`consultarPorId`, `PreparedStatement`):**
   ```sql
   SELECT id, referencia, nombre, descripcion, color, precio, stock, imagen, categoria_id
   FROM productos WHERE id = ?
   ```
3. **Búsqueda parcial parametrizada por nombre (`buscarPorNombreParcial`, `PreparedStatement` + `LIKE`):**
   ```sql
   SELECT id, referencia, nombre, color, precio, stock, categoria_id
   FROM productos WHERE LOWER(nombre) LIKE LOWER(?) ESCAPE '!' ORDER BY id ASC
   ```
4. **Búsqueda parametrizada por precio y stock (`buscarPorPrecioMaximoYStockMinimo`, `PreparedStatement`):**
   ```sql
   SELECT id, referencia, nombre, color, precio, stock, categoria_id
   FROM productos WHERE precio <= ? AND stock >= ? ORDER BY precio ASC, id ASC
   ```
5. **Consulta de relaciones con `INNER JOIN` (`consultarProductosConCategoriaJoin` y `consultarProductosPorCategoriaJoin`):**
   ```sql
   SELECT p.id, p.referencia, p.nombre AS producto_nombre, p.precio, p.stock,
          c.id AS categoria_id, c.nombre AS categoria_nombre
   FROM productos p
   INNER JOIN categorias c ON p.categoria_id = c.id
   ORDER BY c.nombre ASC, p.id ASC
   ```
6. **Consulta agregada con `LEFT JOIN` (`consultarResumenCategoriasLeftJoin`):**
   ```sql
   SELECT c.id, c.nombre AS categoria_nombre, COUNT(p.id) AS total_productos,
          COALESCE(SUM(p.stock), 0) AS unidades_stock, COALESCE(AVG(p.precio), 0.00) AS precio_medio
   FROM categorias c
   LEFT JOIN productos p ON p.categoria_id = c.id
   GROUP BY c.id, c.nombre ORDER BY c.id ASC
   ```

---

## 4. Comprobaciones y evidencias

La clase [MainJdbc.java](./src/main/java/com/codenix/reto/jdbc/MainJdbc.java) comprueba todos los apartados y su salida completa se encuentra en [evidencias/ud3_jdbc_evidencia.txt](./evidencias/ud3_jdbc_evidencia.txt):

- Conexión activa y metadatos de MySQL 8.0 y `MySQL Connector/J`.
- Listado completo de los 12 productos de `productos`.
- Búsqueda por identificador existente (`id = 2`) e inexistente (`id = 999`).
- Búsqueda parametrizada con `LIKE` con resultados (`'gaming'`) y sin resultados (`'cuántico'`).
- Consultas combinadas entre `productos` y `categorias` mediante `INNER JOIN` y `LEFT JOIN`.
- Control de errores de conexión ante servidor no disponible (`SQLState=08S01`) y credenciales inválidas (`SQLState=28000`).

---

## 5. Problemas encontrados

- **Parámetros de conexión en MySQL 8:** para establecer la conexión local con `caching_sha2_password` sin certificado SSL fue necesario indicar `useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` en la URL JDBC.
- **Consultas sin coincidencias:** en las búsquedas por ID inexistente o `LIKE` sin resultados se comprobó el retorno vacío del `ResultSet` para mostrar un aviso claro por consola sin provocar errores.
