# SIGPID – Sistema Integrado de Gestión de Pedidos, Inventarios y Distribución

Aplicación web del proyecto del curso Sistemas de Información Empresarial (UTP, sección 43221) para Corporación Aceros Arequipa.
Implementa los incrementos de los Sprints 1 a 5 con la arquitectura de tres capas descrita en el informe.

| Capa | Tecnología |
|---|---|
| Presentación | HTML5, CSS3, JavaScript, Bootstrap 5.3, Chart.js 4 (empaquetados: funciona sin internet) |
| Lógica de negocio | Java 17, Spring Boot 3.3 (API REST `/api/v1`), Spring Security + JWT (HS256), Spring Data JPA |
| Datos | MySQL 8.0 (script del modelo físico: `src/main/resources/schema-mysql.sql`) |

## Cómo iniciarla (Windows)

Requisitos: **Java 17 o superior** y **MySQL Server 8.0** instalado (solo se usan sus programas; no hace falta configurarlo).

1. Doble clic en **`iniciar.cmd`**.
   - La primera vez compila el proyecto (descarga dependencias, requiere internet) y crea una base MySQL propia en `mysql-data\`.
   - Levanta MySQL en `127.0.0.1:3307` y la aplicación en **http://localhost:8090**, que se abre sola en el navegador.
2. Para cerrar: `Ctrl+C` en la ventana de la aplicación y luego `detener.ps1` (apaga MySQL).

Sin MySQL (respaldo para la exposición): `iniciar.cmd -Demo` usa una base H2 en memoria con los mismos datos de demostración.

## Usuarios de demostración

Clave para todos: `Sigpid2026!`

| Correo | Rol | Módulos |
|---|---|---|
| admin@sigpid.pe | Administrador | Todos + «Restablecer datos demo» |
| ventas@sigpid.pe | Vendedor | Clientes, inventario (consulta), pedidos |
| almacen@sigpid.pe | Almacén | Inventario, pedidos, distribución |
| logistica@sigpid.pe | Logística | Distribución |
| gerencia@sigpid.pe | Gerencia | Dashboard gerencial |

Los datos son simulados (no corresponden a la operación de la empresa). El botón **Restablecer datos demo** (administrador) devuelve la base al estado inicial antes de exponer.

## Funcionalidades por Sprint

- **S1** Inicio de sesión con bloqueo al tercer intento, sesión que expira tras 15 minutos sin actividad, menú y API restringidos por rol, administración de usuarios, gestión de clientes con historial.
- **S2** Catálogo de productos, stock disponible/reservado, entradas y salidas con trazabilidad, alertas de bajo stock.
- **S3** Registro de pedidos con validación y reserva de stock (sin reservas parciales), numeración PED-AAAA-NNNNN, estados con historial, modificación, anulación con liberación de stock.
- **S4** Tablero de distribución: picking, despacho con guía y transportista, salida a ruta y confirmación de entrega.
- **S5** Dashboard gerencial: ICE, NPP, TPA, pedidos por mes (Chart.js), pedidos por estado y productos con bajo stock.

## Pruebas

- `mvnw.cmd test` — pruebas JUnit de las reglas de negocio y de la seguridad por rol (base H2).
- `pruebas/caja-negra.playwright.js` — los 32 casos de caja negra del informe, ejecutados sobre la interfaz con Playwright.

## Estructura

```
src/main/java/pe/edu/utp/sigpid/
  config/       Spring Security + JWT
  dominio/      entidades JPA y enumeraciones
  repositorio/  repositorios Spring Data JPA
  servicio/     reglas de negocio (Auth, Usuario, Cliente, Inventario, Pedido, Distribucion, Indicador)
  web/          controladores REST y DTO
  datos/        datos de demostración
src/main/resources/
  schema-mysql.sql, application.properties, static/ (interfaz web)
```

Variables opcionales: `SIGPID_PUERTO` (8090), `SIGPID_DB_PUERTO` (3307), `SIGPID_DB_USUARIO`, `SIGPID_DB_CLAVE`, `SIGPID_JWT_SECRETO`.
