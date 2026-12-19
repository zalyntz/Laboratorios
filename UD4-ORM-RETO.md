# UD4 · Laboratorio 2: Persistencia y operaciones CRUD mediante ORM en el RETO (CodeNix)

## 1. Configuración del ORM

- **Tecnología ORM:** Hibernate ORM `6.6.4.Final` y Jakarta Persistence (`JPA 3.1`) en [build.gradle.kts](./build.gradle.kts).
- **Unidad de persistencia:** `CodeNixPU` definida en [persistence.xml](./src/main/resources/META-INF/persistence.xml) con `hibernate.hbm2ddl.auto = validate`.
- **Conexión reutilizada:** [JpaUtil.java](./src/main/java/com/codenix/reto/orm/repository/JpaUtil.java) obtiene las propiedades de conexión desde [ConexionJDBC.java](./src/main/java/com/codenix/reto/jdbc/ConexionJDBC.java) para no fijar usuario ni contraseña dentro de `persistence.xml`.

### Ejecución
- Demostración completa: `./gradlew runOrm --console=plain`
- Menú interactivo por consola: `./gradlew runOrm --args="--menu" --console=plain`
- Pruebas JUnit 5: `./gradlew test --console=plain`

---

## 2. Entidades seleccionadas y mapeo

Se han mapeado las dos entidades relacionadas del catálogo de **CodeNix**:

### [Categoria.java](./src/main/java/com/codenix/reto/orm/model/Categoria.java) → tabla `categorias`
- `@Id` y `@GeneratedValue(strategy = GenerationType.IDENTITY)` sobre `id`.
- `@Column` para `nombre` (`unique = true`, `nullable = false`), `descripcion` y `activa`.
- Relación `1:N`: `@OneToMany(mappedBy = "categoria", fetch = FetchType.LAZY)` hacia `List<Producto> productos`.

### [Producto.java](./src/main/java/com/codenix/reto/orm/model/Producto.java) → tabla `productos`
- `@Id` y `@GeneratedValue(strategy = GenerationType.IDENTITY)` sobre `id`.
- `@Column` para `referencia` (`unique = true`), `nombre`, `descripcion`, `color`, `precio` (`BigDecimal` con `precision = 10, scale = 2`), `stock` e `imagen`.
- Relación `N:1`: `@ManyToOne(fetch = FetchType.LAZY, optional = false)` con `@JoinColumn(name = "categoria_id", nullable = false)` hacia `Categoria`.

---

## 3. Funcionalidades desarrolladas e integración por capas

La aplicación separa responsabilidades en cuatro paquetes:

1. **Interfaz / Consola:** [MainOrm.java](./src/main/java/com/codenix/reto/orm/ui/MainOrm.java) — interacción con el usuario y presentación de resultados.
2. **Servicio:** [CatalogoService.java](./src/main/java/com/codenix/reto/orm/service/CatalogoService.java) y [ReglaNegocioException.java](./src/main/java/com/codenix/reto/orm/service/ReglaNegocioException.java) — validaciones, reglas de negocio y transacciones.
3. **Repositorios ORM:** [ProductoRepository.java](./src/main/java/com/codenix/reto/orm/repository/ProductoRepository.java), [CategoriaRepository.java](./src/main/java/com/codenix/reto/orm/repository/CategoriaRepository.java) y [JpaUtil.java](./src/main/java/com/codenix/reto/orm/repository/JpaUtil.java).
4. **Entidades:** [Producto.java](./src/main/java/com/codenix/reto/orm/model/Producto.java) y [Categoria.java](./src/main/java/com/codenix/reto/orm/model/Categoria.java).

### Operaciones CRUD sobre `Producto`
- **CREATE:** alta de un nuevo `Producto` con `em.persist(...)` obteniendo el `id` autogenerado por MySQL.
- **READ:** `listarTodos()` mediante JPQL y `buscarPorId(id)` con `em.find(...)`.
- **UPDATE:** modificación de atributos existentes con `em.merge(...)`.
- **DELETE:** borrado por identificador con `em.remove(...)`.
- **COUNT:** recuento total de productos con `SELECT COUNT(p) FROM Producto p`.

### Consultas y relaciones entre entidades
- Recuperar una categoría junto con su lista de productos asociados (`LEFT JOIN FETCH c.productos`).
- Búsquedas JPQL por nombre parcial (`LIKE`), por referencia y por rango de precios (`BETWEEN`).
- Operaciones con reglas de negocio: reasignar un producto a otra categoría activa, descontar stock comprobando disponibilidad e impedir borrar categorías que aún tienen productos asociados.

---

## 4. Operación transaccional

En [CatalogoService.java](./src/main/java/com/codenix/reto/orm/service/CatalogoService.java) se gestionan transacciones explícitas con `EntityTransaction` (`tx.begin()`, `tx.commit()`, `tx.rollback()` en caso de error y `em.close()` en `finally`):

1. **`procesarPedidoPack`:** actualiza el stock de varios productos de un pedido dentro de una única transacción. Si uno de los productos no tiene stock suficiente, se ejecuta `tx.rollback()` y los productos anteriores recuperan su stock inicial sin cambios parciales.
2. **`registrarCategoriaConLoteProductos`:** inserta una nueva `Categoria` y varios `Producto`s asociados en la misma transacción. Si falla un producto del lote (por ejemplo, por referencia duplicada `PROD-001`), el `rollback()` revierte tanto la nueva categoría como los productos previos del lote.

Las evidencias de las pruebas correctas y fallidas están registradas en [evidencias/ud4_orm_evidencia.txt](./evidencias/ud4_orm_evidencia.txt) y [evidencias/junit_tests_evidencia.txt](./evidencias/junit_tests_evidencia.txt).

---

## 5. Problemas encontrados

- **Carga diferida (`FetchType.LAZY`) fuera de sesión:** al cerrar el `EntityManager`, acceder a relaciones no inicializadas lanzaba `LazyInitializationException`. Se resolvió utilizando `JOIN FETCH` en las consultas JPQL de los repositorios.
- **Soporte transaccional en las tablas:** se definieron las tablas con `ENGINE=InnoDB` en MySQL para garantizar que `tx.rollback()` revierta todas las operaciones de la transacción ante un fallo.
