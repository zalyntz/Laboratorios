-- ============================================================================
-- Script unificado de inicialización de la BD del RETO CodeNix (MySQL 8.0+)
-- Uso desde MySQL CLI / MySQL Workbench:
--   SOURCE sql/codenix_reto_completo.sql;
-- ============================================================================

CREATE DATABASE IF NOT EXISTS codenix_reto
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE codenix_reto;

DROP TABLE IF EXISTS productos;
DROP TABLE IF EXISTS categorias;

CREATE TABLE categorias (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL,
    descripcion VARCHAR(300),
    activa BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_categoria_nombre UNIQUE (nombre)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE productos (
    id INT AUTO_INCREMENT PRIMARY KEY,
    referencia VARCHAR(50) NOT NULL,
    nombre VARCHAR(150) NOT NULL,
    descripcion VARCHAR(500),
    color VARCHAR(50),
    precio DECIMAL(10, 2) NOT NULL,
    stock INT NOT NULL DEFAULT 0,
    imagen VARCHAR(100) NOT NULL,
    categoria_id INT NOT NULL,
    CONSTRAINT uq_producto_referencia UNIQUE (referencia),
    CONSTRAINT chk_producto_precio CHECK (precio > 0),
    CONSTRAINT chk_producto_stock CHECK (stock >= 0),
    CONSTRAINT fk_producto_categoria
        FOREIGN KEY (categoria_id) REFERENCES categorias(id)
        ON UPDATE CASCADE
        ON DELETE RESTRICT,
    INDEX idx_producto_nombre (nombre),
    INDEX idx_producto_categoria (categoria_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO categorias (nombre, descripcion, activa) VALUES
    ('Periféricos', 'Monitores, televisores, teclados, ratones y auriculares gaming.', TRUE),
    ('Sobremesas', 'Equipos completos ensamblados para gaming y alto rendimiento.', TRUE),
    ('Componentes', 'Placas base, procesadores, tarjetas gráficas, RAM, SSD y fuentes.', TRUE),
    ('Portátiles', 'Ordenadores portátiles gaming y profesionales (próximo lanzamiento).', TRUE);

INSERT INTO productos (referencia, nombre, descripcion, color, precio, stock, imagen, categoria_id) VALUES
    ('PROD-001', 'Televisor QLED 4k 55 pulgadas', 'Televisor QLED 4K de 55 pulgadas con HDR.', 'Marrón', 499.88, 8, 'tv_qled',
        (SELECT id FROM categorias WHERE nombre = 'Periféricos')),
    ('PROD-002', 'PC Gaming Intel', 'PC gaming con procesador Intel y refrigeración líquida.', 'Marrón', 2188.88, 20, 'pc_gaming',
        (SELECT id FROM categorias WHERE nombre = 'Sobremesas')),
    ('PROD-003', 'Placa base MSI', 'Placa base compatible con procesadores Intel.', 'Negro', 189.90, 30, 'placa_base',
        (SELECT id FROM categorias WHERE nombre = 'Componentes')),
    ('PROD-004', 'Teclado gaming RGB', 'Teclado mecánico con iluminación RGB.', 'Blanco', 59.95, 35, 'teclado_rgb',
        (SELECT id FROM categorias WHERE nombre = 'Periféricos')),
    ('PROD-005', 'Procesador Intel Core i7', 'Procesador de 12 núcleos para gaming y trabajo exigente.', 'Plata', 329.00, 16, 'procesador_i7',
        (SELECT id FROM categorias WHERE nombre = 'Componentes')),
    ('PROD-006', 'Tarjeta gráfica RTX 4060', 'Tarjeta gráfica con 8 GB de memoria y trazado de rayos.', 'Negro', 319.90, 52, 'grafica_rtx',
        (SELECT id FROM categorias WHERE nombre = 'Componentes')),
    ('PROD-007', 'Memoria RAM DDR5 16 GB', 'Módulo de memoria DDR5 a 5600 MHz.', 'Negro', 74.50, 12, 'memoria_ram',
        (SELECT id FROM categorias WHERE nombre = 'Componentes')),
    ('PROD-008', 'SSD NVMe 1 TB', 'Unidad de estado sólido con lectura de hasta 3500 MB/s.', 'Negro', 69.99, 21, 'ssd_nvme',
        (SELECT id FROM categorias WHERE nombre = 'Componentes')),
    ('PROD-009', 'Monitor gaming 27 pulgadas 165 Hz', 'Monitor QHD de 27 pulgadas con 165 Hz de frecuencia.', 'Negro', 229.00, 4, 'monitor_gaming',
        (SELECT id FROM categorias WHERE nombre = 'Periféricos')),
    ('PROD-010', 'Ratón gaming inalámbrico', 'Ratón inalámbrico de 16000 DPI con batería de larga duración.', 'Blanco', 39.90, 15, 'raton_gaming',
        (SELECT id FROM categorias WHERE nombre = 'Periféricos')),
    ('PROD-011', 'Fuente de alimentación 750 W', 'Fuente modular certificada 80 Plus Gold.', 'Negro', 99.95, 65, 'fuente_750w',
        (SELECT id FROM categorias WHERE nombre = 'Componentes')),
    ('PROD-012', 'Auriculares gaming con micrófono', 'Auriculares con sonido envolvente y micrófono desmontable.', 'Negro', 49.90, 5, 'auriculares_gaming',
        (SELECT id FROM categorias WHERE nombre = 'Periféricos'));
