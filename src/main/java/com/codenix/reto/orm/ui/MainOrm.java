package com.codenix.reto.orm.ui;

import com.codenix.reto.orm.model.Categoria;
import com.codenix.reto.orm.model.Producto;
import com.codenix.reto.orm.repository.JpaUtil;
import com.codenix.reto.orm.service.CatalogoService;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

// Consola del Laboratorio 2 (ORM). Solo habla con CatalogoService para mantener las capas separadas.
// Sin argumentos ejecuta todas las pruebas; con --menu abre el menú interactivo.
public class MainOrm {

    public static void main(String[] args) {
        CatalogoService service = new CatalogoService();
        try {
            if (args.length > 0 && "--menu".equalsIgnoreCase(args[0])) {
                ejecutarMenuInteractivo(service);
            } else {
                ejecutarDemostracionCompleta(service);
            }
        } finally {
            JpaUtil.shutdown();
        }
    }

    public static void ejecutarDemostracionCompleta(CatalogoService service) {
        System.out.println("=====================================================================================");
        System.out.println("  UD4 · LABORATORIO 2: PERSISTENCIA, CRUD Y TRANSACCIONES ORM (Hibernate 6 / JPA)");
        System.out.println("=====================================================================================");

        // 1. Comprobamos cuántos registros hay al empezar
        System.out.println("\n[1] VERIFICACIÓN DE CONFIGURACIÓN ORM (validate) Y COUNT INICIAL:");
        System.out.println("    Categorías existentes en BD : " + service.contarCategorias());
        System.out.println("    Productos existentes en BD  : " + service.contarProductos());

        // 2. READ: listamos todos y buscamos por ID (existente e inexistente)
        System.out.println("\n[2] OPERACIÓN READ (todos los objetos y búsqueda por identificador):");
        System.out.println("  2.a) Listado completo mediante ORM (JOIN FETCH):");
        service.listarTodosProductos().forEach(p -> System.out.println("       " + p));

        System.out.println("  2.b) Búsqueda por ID existente (id = 1):");
        System.out.println("       " + service.buscarProductoPorId(1));

        System.out.println("  2.c) Búsqueda por ID inexistente (id = 999):");
        Producto noExiste = service.buscarProductoPorId(999);
        System.out.println("       Resultado para id = 999 -> " + (noExiste == null ? "null (gestionado sin error)" : noExiste));

        // 3. CREATE: damos de alta un producto nuevo y vemos el ID que le da MySQL
        System.out.println("\n[3] OPERACIÓN CREATE (alta de nuevo objeto con ID autogenerado por MySQL):");
        Producto creado = service.registrarProducto(
                "PROD-900",
                "Portátil Gaming CodeNix 16",
                "Portátil RTX 4070 con pantalla QHD 240 Hz y 32 GB DDR5.",
                "Negro",
                new BigDecimal("1499.90"),
                12,
                "pc_gaming",
                "Portátiles"
        );
        System.out.println("    Creado correctamente -> " + creado);
        System.out.println("    COUNT de productos tras CREATE: " + service.contarProductos());

        // 4. UPDATE: cambiamos precio y stock del producto que acabamos de crear
        System.out.println("\n[4] OPERACIÓN UPDATE (modificación de precio y stock sobre el objeto creado):");
        creado.setPrecio(new BigDecimal("1399.00"));
        creado.setStock(15);
        service.actualizarProducto(creado);
        Producto recargado = service.buscarProductoPorId(creado.getId());
        System.out.println("    Recargado desde MySQL tras UPDATE -> " + recargado);

        // 5. Probamos casos erróneos para ver que las reglas de negocio funcionan
        System.out.println("\n[5] COMPROBACIÓN DE REGLAS DE NEGOCIO (casos de error controlados):");
        verificarErrorEsperado("Precio negativo o cero", () -> service.registrarProducto(
                "PROD-ERR1", "Producto Precio Mal", "Desc", "Negro", new BigDecimal("-15.00"), 5, "img", "Periféricos"));
        verificarErrorEsperado("Stock negativo", () -> service.registrarProducto(
                "PROD-ERR2", "Producto Stock Mal", "Desc", "Negro", new BigDecimal("25.00"), -4, "img", "Periféricos"));
        verificarErrorEsperado("Referencia duplicada (PROD-001)", () -> service.registrarProducto(
                "PROD-001", "Duplicado", "Desc", "Negro", new BigDecimal("50.00"), 5, "img", "Periféricos"));
        verificarErrorEsperado("Categoría inexistente", () -> service.registrarProducto(
                "PROD-ERR3", "Sin Categoría", "Desc", "Negro", new BigDecimal("50.00"), 5, "img", "CategoriaInexistente"));

        service.cambiarEstadoCategoria("Portátiles", false);
        verificarErrorEsperado("Alta en categoría inactiva ('Portátiles')", () -> service.registrarProducto(
                "PROD-ERR4", "Portátil Bloqueado", "Desc", "Gris", new BigDecimal("999.00"), 3, "pc_gaming", "Portátiles"));
        service.cambiarEstadoCategoria("Portátiles", true);
        verificarErrorEsperado("Eliminar categoría con productos asociados ('Componentes')",
                () -> service.eliminarCategoriaVacia("Componentes"));

        // 6. Consultas JPQL y relaciones entre Categoria y Producto
        System.out.println("\n[6] CONSULTAS JPQL Y GESTIÓN DE RELACIONES ENTRE ENTIDADES (Tarea 4):");
        Categoria catComponentes = service.obtenerCategoriaConProductos("Componentes");
        System.out.println("  6.a) Navegación Categoria -> Productos ('" + catComponentes.getNombre()
                + "', " + catComponentes.getProductos().size() + " productos asociados):");
        catComponentes.getProductos().forEach(p ->
                System.out.println("       - " + p.getReferencia() + " | " + p.getNombre() + " (" + p.getPrecio() + " EUR)"));

        System.out.println("  6.b) Búsqueda JPQL por atributo significativo (nombre contiene 'gaming'):");
        service.buscarProductosPorNombre("gaming").forEach(p -> System.out.println("       - " + p));
        System.out.println("       Búsqueda JPQL con comodín literal '100%' (escapado): "
                + service.buscarProductosPorNombre("100%").size() + " coincidencias");

        System.out.println("  6.c) Búsqueda JPQL por rango de precios (50.00 EUR a 200.00 EUR):");
        service.buscarProductosPorRangoPrecio(new BigDecimal("50.00"), new BigDecimal("200.00"))
                .forEach(p -> System.out.println("       - " + p));

        System.out.println("  6.d) Modificación de relación respetando reglas (reasignar categoría a 'Sobremesas'):");
        Producto reasignado = service.reasignarCategoriaProducto(creado.getId(), "Sobremesas");
        System.out.println("       Reasignado -> " + reasignado);
        verificarErrorEsperado("Reasignar a la misma categoría actual ('Sobremesas')",
                () -> service.reasignarCategoriaProducto(creado.getId(), "Sobremesas"));

        // 7. Transacciones ORM: probamos COMMIT y ROLLBACK
        System.out.println("\n[7] GESTIÓN DE TRANSACCIONES ORM (Tarea 5 · COMMIT y ROLLBACK):");

        System.out.println("  7.a) Transacción 1 (FALLO Y ROLLBACK en pedido pack multi-producto):");
        int stockPlacaAntes = service.buscarProductoPorId(3).getStock();   // PROD-003 tiene 30
        int stockMonitorAntes = service.buscarProductoPorId(9).getStock(); // PROD-009 tiene 4
        System.out.println("       Stock ANTES -> Placa base MSI (id=3): " + stockPlacaAntes
                + " | Monitor 27\" (id=9): " + stockMonitorAntes);

        Map<Integer, Integer> packFallido = new LinkedHashMap<>();
        packFallido.put(3, 2);  // Este sí tiene stock (bajaría de 30 a 28)
        packFallido.put(9, 10); // Este falla porque solo quedan 4 -> hace rollback de todo
        try {
            service.procesarPedidoPack(packFallido);
        } catch (RuntimeException e) {
            System.out.println("       [ROLLBACK EJECUTADO] Motivo: " + e.getMessage());
        }
        int stockPlacaDespuesFallo = service.buscarProductoPorId(3).getStock();
        int stockMonitorDespuesFallo = service.buscarProductoPorId(9).getStock();
        System.out.println("       Stock DESPUÉS del ROLLBACK -> Placa base MSI (id=3): " + stockPlacaDespuesFallo
                + " (intacto=" + (stockPlacaAntes == stockPlacaDespuesFallo) + ")"
                + " | Monitor 27\" (id=9): " + stockMonitorDespuesFallo);

        System.out.println("  7.b) Transacción 1 (ÉXITO Y COMMIT en pedido pack válido + reposición posterior):");
        Map<Integer, Integer> packValido = new LinkedHashMap<>();
        packValido.put(creado.getId(), 3);
        packValido.put(3, 2);
        List<Producto> resultadoPack = service.procesarPedidoPack(packValido);
        resultadoPack.forEach(p -> System.out.println("       [COMMIT OK] Stock actualizado -> " + p));

        // Dejamos el stock de la placa base como estaba al principio
        Producto placaRestaurar = service.buscarProductoPorId(3);
        placaRestaurar.setStock(stockPlacaAntes);
        service.actualizarProducto(placaRestaurar);

        // Transacción creando una categoría nueva con varios productos a la vez
        System.out.println("  7.c) Transacción 2 (ÉXITO Y COMMIT en alta atómica de Categoría + 2 Productos):");
        Categoria catAccesorios = service.registrarCategoriaConLoteProductos(
                "Streaming y Creación",
                "Capturadoras, micrófonos e iluminación para creadores.",
                List.of(
                        new Producto("PROD-801", "Capturadora 4K60 USB-C", "Capturadora baja latencia", "Negro",
                                new BigDecimal("149.95"), 10, "grafica_rtx", null),
                        new Producto("PROD-802", "Panel LED Key Light", "Panel LED regulable Wi-Fi", "Blanco",
                                new BigDecimal("119.00"), 14, "monitor_gaming", null)
                )
        );
        System.out.println("       [COMMIT OK] Creada " + catAccesorios + " | Total categorías="
                + service.contarCategorias() + ", Total productos=" + service.contarProductos());

        System.out.println("  7.d) Transacción 2 (FALLO Y ROLLBACK en alta atómica por restricción UNIQUE en 2º producto):");
        long catsAntesRollback = service.contarCategorias();
        long prodsAntesRollback = service.contarProductos();
        try {
            service.registrarCategoriaConLoteProductos(
                    "Realidad Virtual",
                    "Visores y sensores VR",
                    List.of(
                            new Producto("PROD-850", "Visor VR Pro 4K", "Visor autónomo", "Blanco",
                                    new BigDecimal("549.00"), 6, "monitor_gaming", null),
                            new Producto("PROD-001", "Colisión Referencia Existente", "Falla por referencia repetida", "Negro",
                                    new BigDecimal("99.00"), 5, "tv_qled", null)
                    )
            );
        } catch (RuntimeException e) {
            System.out.println("       [ROLLBACK EJECUTADO] Excepción capturada: " + e.getClass().getSimpleName());
        }
        System.out.println("       Contadores ANTES=" + catsAntesRollback + "/" + prodsAntesRollback
                + " | DESPUÉS=" + service.contarCategorias() + "/" + service.contarProductos());
        System.out.println("       ¿Quedó guardada la categoría 'Realidad Virtual'? "
                + (service.obtenerCategoriaConProductos("Realidad Virtual") != null));
        System.out.println("       ¿Quedó guardado el primer producto 'PROD-850'?   "
                + (service.buscarProductoPorReferencia("PROD-850") != null));

        // 8. DELETE: borramos los datos de prueba para dejar el catálogo limpio como al principio
        System.out.println("\n[8] OPERACIÓN DELETE Y LIMPIEZA DE REGISTROS DE PRUEBA:");
        System.out.println("    Eliminar producto creado (id=" + creado.getId() + "): " + service.eliminarProducto(creado.getId()));
        System.out.println("    Eliminar producto inexistente (id=9999): " + service.eliminarProducto(9999));
        System.out.println("    Eliminar categoría de prueba '" + catAccesorios.getNombre() + "' y su lote: "
                + service.eliminarCategoriaConProductos(catAccesorios.getId()));
        System.out.println("    COUNT FINAL -> Categorías: " + service.contarCategorias()
                + " | Productos: " + service.contarProductos());

        System.out.println("\n=====================================================================================");
        System.out.println("  FIN DE LAS COMPROBACIONES DEL LABORATORIO 2 (UD4 · ORM)");
        System.out.println("=====================================================================================");
    }

    private static void verificarErrorEsperado(String caso, Runnable operacion) {
        try {
            operacion.run();
            System.out.println("       [FALLO] El caso '" + caso + "' debería haber lanzado excepción.");
        } catch (RuntimeException e) {
            System.out.println("       [OK - REGLA APLICADA] " + caso + " -> " + e.getMessage());
        }
    }

    // Menú por consola para usar el servicio ORM a mano
    private static void ejecutarMenuInteractivo(CatalogoService service) {
        try (Scanner sc = new Scanner(System.in)) {
            int opcion = -1;
            while (opcion != 0) {
                System.out.println("\n--- CONSOLA INTERACTIVA ORM · RETO CODENIX ---");
                System.out.println("1. Listar todos los productos (" + service.contarProductos() + ")");
                System.out.println("2. Buscar producto por ID");
                System.out.println("3. Buscar productos por nombre parcial");
                System.out.println("4. Ver categoría con sus productos asociados");
                System.out.println("5. Registrar nuevo producto (CREATE)");
                System.out.println("6. Vender unidades de un producto (UPDATE con regla de stock)");
                System.out.println("7. Reasignar categoría de un producto");
                System.out.println("8. Eliminar producto por ID (DELETE)");
                System.out.println("0. Salir");
                System.out.print("Opción: ");

                String entrada = sc.nextLine().trim();
                if (entrada.isEmpty()) {
                    continue;
                }
                try {
                    opcion = Integer.parseInt(entrada);
                    switch (opcion) {
                        case 1 -> service.listarTodosProductos().forEach(System.out::println);
                        case 2 -> {
                            System.out.print("ID: ");
                            Producto p = service.buscarProductoPorId(Integer.parseInt(sc.nextLine().trim()));
                            System.out.println(p != null ? p : "No existe producto con ese ID.");
                        }
                        case 3 -> {
                            System.out.print("Texto en nombre: ");
                            service.buscarProductosPorNombre(sc.nextLine()).forEach(System.out::println);
                        }
                        case 4 -> {
                            System.out.print("Nombre de categoría: ");
                            Categoria c = service.obtenerCategoriaConProductos(sc.nextLine());
                            if (c == null) {
                                System.out.println("Categoría no encontrada.");
                            } else {
                                System.out.println(c + " -> " + c.getProductos().size() + " productos:");
                                c.getProductos().forEach(p -> System.out.println("  - " + p));
                            }
                        }
                        case 5 -> {
                            System.out.print("Referencia: ");
                            String ref = sc.nextLine();
                            System.out.print("Nombre: ");
                            String nom = sc.nextLine();
                            System.out.print("Descripción: ");
                            String desc = sc.nextLine();
                            System.out.print("Color: ");
                            String col = sc.nextLine();
                            System.out.print("Precio (EUR): ");
                            BigDecimal precio = new BigDecimal(sc.nextLine().trim());
                            System.out.print("Stock: ");
                            int stock = Integer.parseInt(sc.nextLine().trim());
                            System.out.print("Imagen (drawable): ");
                            String img = sc.nextLine();
                            System.out.print("Categoría existente: ");
                            String cat = sc.nextLine();
                            System.out.println("Creado: " + service.registrarProducto(ref, nom, desc, col, precio, stock, img, cat));
                        }
                        case 6 -> {
                            System.out.print("ID producto: ");
                            int id = Integer.parseInt(sc.nextLine().trim());
                            System.out.print("Unidades a vender: ");
                            int uds = Integer.parseInt(sc.nextLine().trim());
                            System.out.println("Actualizado: " + service.venderUnidadesProducto(id, uds));
                        }
                        case 7 -> {
                            System.out.print("ID producto: ");
                            int id = Integer.parseInt(sc.nextLine().trim());
                            System.out.print("Nueva categoría: ");
                            String cat = sc.nextLine();
                            System.out.println("Reasignado: " + service.reasignarCategoriaProducto(id, cat));
                        }
                        case 8 -> {
                            System.out.print("ID producto a eliminar: ");
                            int id = Integer.parseInt(sc.nextLine().trim());
                            System.out.println("Eliminado: " + service.eliminarProducto(id));
                        }
                        case 0 -> System.out.println("Cerrando aplicación ORM...");
                        default -> System.out.println("Opción no válida.");
                    }
                } catch (RuntimeException e) {
                    System.out.println("[ERROR] " + e.getMessage());
                }
            }
        }
    }
}
