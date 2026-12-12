-- SIGPID – Modelo físico (MySQL 8.0, InnoDB, utf8mb4). Spring lo ejecuta en cada arranque; IF NOT EXISTS conserva los datos.
CREATE TABLE IF NOT EXISTS usuario (
  id_usuario         INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  nombre             VARCHAR(100) NOT NULL,
  correo             VARCHAR(120) NOT NULL,
  clave_hash         VARCHAR(100) NOT NULL COMMENT 'BCrypt (RNF01)',
  rol                ENUM('ADMIN','VENDEDOR','ALMACEN','LOGISTICA','DISTRIBUCION','GERENCIA','CLIENTE') NOT NULL,
  estado             ENUM('ACTIVO','INACTIVO','BLOQUEADO') NOT NULL DEFAULT 'ACTIVO',
  intentos_fallidos  TINYINT UNSIGNED NOT NULL DEFAULT 0,
  ultimo_acceso      DATETIME NULL,
  fecha_creacion     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uk_usuario_correo UNIQUE (correo)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS cliente (
  id_cliente      INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  ruc             CHAR(11) NOT NULL,
  razon_social    VARCHAR(150) NOT NULL,
  contacto        VARCHAR(100) NULL,
  telefono        VARCHAR(20) NULL,
  correo          VARCHAR(120) NULL,
  direccion       VARCHAR(200) NULL,
  estado          ENUM('ACTIVO','INACTIVO') NOT NULL DEFAULT 'ACTIVO',
  fecha_registro  DATE NOT NULL,
  CONSTRAINT uk_cliente_ruc UNIQUE (ruc),
  CONSTRAINT ck_cliente_ruc CHECK (REGEXP_LIKE(ruc, '^(10|15|17|20)[0-9]{9}$')),
  INDEX ix_cliente_razon (razon_social)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS producto (
  id_producto      INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  codigo           CHAR(6) NOT NULL COMMENT 'Formato AA-000',
  descripcion      VARCHAR(150) NOT NULL,
  categoria        VARCHAR(50) NOT NULL,
  unidad_medida    VARCHAR(20) NOT NULL,
  precio_unitario  DECIMAL(12,2) NOT NULL,
  estado           ENUM('ACTIVO','INACTIVO') NOT NULL DEFAULT 'ACTIVO',
  CONSTRAINT uk_producto_codigo UNIQUE (codigo),
  CONSTRAINT ck_producto_precio CHECK (precio_unitario > 0),
  INDEX ix_producto_descripcion (descripcion)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS inventario (
  id_producto          INT UNSIGNED PRIMARY KEY,
  stock_disponible     INT NOT NULL DEFAULT 0,
  stock_reservado      INT NOT NULL DEFAULT 0,
  stock_minimo         INT NOT NULL DEFAULT 0,
  fecha_actualizacion  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_inventario_producto FOREIGN KEY (id_producto) REFERENCES producto (id_producto),
  CONSTRAINT ck_inventario_no_negativo CHECK (stock_disponible >= 0 AND stock_reservado >= 0 AND stock_minimo >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS movimiento_inventario (
  id_movimiento  BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_producto    INT UNSIGNED NOT NULL,
  tipo           ENUM('ENTRADA','SALIDA','RESERVA','LIBERACION') NOT NULL,
  cantidad       INT NOT NULL,
  fecha          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  id_usuario     INT UNSIGNED NOT NULL,
  referencia     VARCHAR(60) NULL COMMENT 'N.° de pedido, guía o motivo del ajuste',
  CONSTRAINT fk_mov_producto FOREIGN KEY (id_producto) REFERENCES producto (id_producto),
  CONSTRAINT fk_mov_usuario  FOREIGN KEY (id_usuario)  REFERENCES usuario (id_usuario),
  CONSTRAINT ck_mov_cantidad CHECK (cantidad > 0),
  INDEX ix_mov_producto_fecha (id_producto, fecha)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS pedido (
  id_pedido               INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  numero                  CHAR(14) NOT NULL COMMENT 'PED-AAAA-NNNNN',
  id_cliente              INT UNSIGNED NOT NULL,
  id_usuario              INT UNSIGNED NOT NULL COMMENT 'Vendedor que registra',
  fecha_registro          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  fecha_entrega_estimada  DATE NOT NULL,
  estado                  ENUM('REGISTRADO','VALIDADO','PREPARACION','DESPACHADO','EN_TRANSITO','ENTREGADO','ANULADO') NOT NULL DEFAULT 'REGISTRADO',
  total                   DECIMAL(14,2) NOT NULL DEFAULT 0,
  CONSTRAINT uk_pedido_numero UNIQUE (numero),
  CONSTRAINT fk_pedido_cliente FOREIGN KEY (id_cliente) REFERENCES cliente (id_cliente),
  CONSTRAINT fk_pedido_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id_usuario),
  INDEX ix_pedido_estado (estado),
  INDEX ix_pedido_cliente_fecha (id_cliente, fecha_registro)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS detalle_pedido (
  id_pedido        INT UNSIGNED NOT NULL,
  id_producto      INT UNSIGNED NOT NULL,
  cantidad         INT NOT NULL,
  precio_unitario  DECIMAL(12,2) NOT NULL COMMENT 'Precio vigente al registrar',
  subtotal         DECIMAL(14,2) NOT NULL,
  PRIMARY KEY (id_pedido, id_producto),
  CONSTRAINT fk_detalle_pedido   FOREIGN KEY (id_pedido)   REFERENCES pedido (id_pedido) ON DELETE CASCADE,
  CONSTRAINT fk_detalle_producto FOREIGN KEY (id_producto) REFERENCES producto (id_producto),
  CONSTRAINT ck_detalle_cantidad CHECK (cantidad > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS historial_estado_pedido (
  id_historial  BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_pedido     INT UNSIGNED NOT NULL,
  estado        ENUM('REGISTRADO','VALIDADO','PREPARACION','DESPACHADO','EN_TRANSITO','ENTREGADO','ANULADO') NOT NULL,
  fecha         DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  id_usuario    INT UNSIGNED NOT NULL,
  observacion   VARCHAR(200) NULL,
  CONSTRAINT fk_hist_pedido  FOREIGN KEY (id_pedido)  REFERENCES pedido (id_pedido) ON DELETE CASCADE,
  CONSTRAINT fk_hist_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id_usuario),
  INDEX ix_hist_pedido_fecha (id_pedido, fecha)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS transporte (
  id_transporte  INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  empresa        VARCHAR(120) NOT NULL,
  ruc_empresa    CHAR(11) NULL,
  placa          VARCHAR(10) NOT NULL,
  conductor      VARCHAR(100) NOT NULL,
  licencia       VARCHAR(15) NULL,
  estado         ENUM('DISPONIBLE','EN_RUTA','INACTIVO') NOT NULL DEFAULT 'DISPONIBLE',
  CONSTRAINT uk_transporte_placa UNIQUE (placa)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS despacho (
  id_despacho    INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_pedido      INT UNSIGNED NOT NULL,
  id_transporte  INT UNSIGNED NOT NULL,
  guia_remision  VARCHAR(20) NOT NULL,
  fecha_salida   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  id_usuario     INT UNSIGNED NOT NULL,
  CONSTRAINT uk_despacho_pedido UNIQUE (id_pedido),
  CONSTRAINT uk_despacho_guia   UNIQUE (guia_remision),
  CONSTRAINT fk_despacho_pedido     FOREIGN KEY (id_pedido)     REFERENCES pedido (id_pedido),
  CONSTRAINT fk_despacho_transporte FOREIGN KEY (id_transporte) REFERENCES transporte (id_transporte),
  CONSTRAINT fk_despacho_usuario    FOREIGN KEY (id_usuario)    REFERENCES usuario (id_usuario)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS entrega (
  id_entrega     INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_pedido      INT UNSIGNED NOT NULL,
  fecha_entrega  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  receptor       VARCHAR(100) NOT NULL,
  observacion    VARCHAR(250) NULL,
  a_tiempo       BOOLEAN NOT NULL COMMENT 'fecha_entrega <= fecha_entrega_estimada (ICE)',
  evidencia_url  VARCHAR(255) NULL COMMENT 'Foto o firma de conformidad',
  CONSTRAINT uk_entrega_pedido UNIQUE (id_pedido),
  CONSTRAINT fk_entrega_pedido FOREIGN KEY (id_pedido) REFERENCES pedido (id_pedido)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE OR REPLACE VIEW v_productos_bajo_stock AS
SELECT p.codigo, p.descripcion, i.stock_disponible, i.stock_reservado, i.stock_minimo
FROM producto p JOIN inventario i ON i.id_producto = p.id_producto
WHERE p.estado = 'ACTIVO' AND i.stock_disponible <= i.stock_minimo;
