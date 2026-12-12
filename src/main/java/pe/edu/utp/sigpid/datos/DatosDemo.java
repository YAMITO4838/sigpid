package pe.edu.utp.sigpid.datos;

import java.math.BigDecimal;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import pe.edu.utp.sigpid.comun.RelojAjustable;
import pe.edu.utp.sigpid.dominio.Cliente;
import pe.edu.utp.sigpid.dominio.EstadoPedido;
import pe.edu.utp.sigpid.dominio.Pedido;
import pe.edu.utp.sigpid.dominio.Producto;
import pe.edu.utp.sigpid.dominio.Transporte;
import pe.edu.utp.sigpid.dominio.Usuario;
import pe.edu.utp.sigpid.repositorio.TransporteRepository;
import pe.edu.utp.sigpid.repositorio.UsuarioRepository;
import pe.edu.utp.sigpid.servicio.ClienteService;
import pe.edu.utp.sigpid.servicio.ClienteService.DatosCliente;
import pe.edu.utp.sigpid.servicio.DistribucionService;
import pe.edu.utp.sigpid.servicio.InventarioService;
import pe.edu.utp.sigpid.servicio.InventarioService.DatosProducto;
import pe.edu.utp.sigpid.servicio.PedidoService;
import pe.edu.utp.sigpid.servicio.PedidoService.Linea;
import pe.edu.utp.sigpid.servicio.UsuarioService;

/**
 * Datos de demostración (simulados; no son datos reales de la empresa). Se cargan si la base está vacía.
 * Los pedidos históricos recorren el flujo completo usando los mismos servicios que la aplicación.
 * Se ejecuta antes de que arranque el servidor web, así nadie ve la base a medio cargar.
 */
@Component
public class DatosDemo implements SmartInitializingSingleton {

    private static final Logger log = LoggerFactory.getLogger(DatosDemo.class);
    public static final String CLAVE_DEMO = "Sigpid2026!";
    private static final List<String> TABLAS = List.of("entrega", "despacho", "historial_estado_pedido", "detalle_pedido", "pedido",
            "movimiento_inventario", "inventario", "producto", "transporte", "cliente", "usuario");

    private final UsuarioRepository usuarioRepo;
    private final TransporteRepository transportes;
    private final UsuarioService usuarios;
    private final ClienteService clientes;
    private final InventarioService inventario;
    private final PedidoService pedidos;
    private final DistribucionService distribucion;
    private final RelojAjustable reloj;
    private final JdbcTemplate jdbc;
    private long semilla;
    private LocalDateTime t;

    public DatosDemo(UsuarioRepository usuarioRepo, TransporteRepository transportes, UsuarioService usuarios, ClienteService clientes,
                     InventarioService inventario, PedidoService pedidos, DistribucionService distribucion, RelojAjustable reloj, JdbcTemplate jdbc) {
        this.usuarioRepo = usuarioRepo;
        this.transportes = transportes;
        this.usuarios = usuarios;
        this.clientes = clientes;
        this.inventario = inventario;
        this.pedidos = pedidos;
        this.distribucion = distribucion;
        this.reloj = reloj;
        this.jdbc = jdbc;
    }

    @Override
    public void afterSingletonsInstantiated() {
        if (usuarioRepo.count() == 0) {
            cargar();
            log.info("Datos de demostración cargados. Usuarios: admin@, ventas@, almacen@, logistica@, gerencia@sigpid.pe / {}", CLAVE_DEMO);
        }
    }

    /** Vacía todas las tablas (usado por «Restablecer datos demo»). */
    public void vaciar() {
        jdbc.execute((ConnectionCallback<Void>) con -> {
            boolean mysql = con.getMetaData().getDatabaseProductName().toLowerCase().contains("mysql");
            try (Statement st = con.createStatement()) {
                st.execute(mysql ? "SET FOREIGN_KEY_CHECKS = 0" : "SET REFERENTIAL_INTEGRITY FALSE");
                for (String tabla : TABLAS) st.execute("TRUNCATE TABLE " + tabla + (mysql ? "" : " RESTART IDENTITY"));
                st.execute(mysql ? "SET FOREIGN_KEY_CHECKS = 1" : "SET REFERENTIAL_INTEGRITY TRUE");
            }
            return null;
        });
    }

    @Transactional
    public void cargar() {
        LocalDateTime hoy = LocalDateTime.now(RelojAjustable.ZONA).withSecond(0).withNano(0);
        t = hoy.minusMonths(5).withDayOfMonth(3).withHour(9).withMinute(0);
        semilla = 7;
        reloj.fijar(t);
        try {
            cargarMaestros();
            Usuario ventas = usuarioRepo.findByCorreo("ventas@sigpid.pe").orElseThrow();
            Usuario almacen = usuarioRepo.findByCorreo("almacen@sigpid.pe").orElseThrow();
            Usuario logistica = usuarioRepo.findByCorreo("logistica@sigpid.pe").orElseThrow();
            List<Cliente> cs = clientes.buscar("");
            List<Producto> ps = inventario.buscar("").stream().map(i -> i.getProducto()).toList();
            List<Transporte> ts = transportes.findAll();
            int[] porMes = {4, 5, 6, 7, 8, 7};
            for (int mes = 0; mes < porMes.length; mes++) {
                for (int k = 0; k < porMes[mes]; k++) {
                    t = hoy.minusMonths(5 - mes).withDayOfMonth(2 + k * 3).withHour(9 + k % 6).withMinute(15);
                    if (t.isAfter(hoy)) break;
                    reloj.fijar(t);
                    var entrega = t.toLocalDate().plusDays(5 + azar(4));
                    List<Linea> items = List.of(new Linea(ps.get(azar(8)).getId(), 20 + azar(80)), new Linea(ps.get(azar(8)).getId(), 10 + azar(40)));
                    Cliente cliente = cs.get(azar(5));
                    if (!hayStock(items)) continue; // evita lanzar errores dentro de la transacción de carga
                    Pedido p = pedidos.registrar(cliente.getId(), items, entrega, ventas);
                    boolean ultimo = mes == porMes.length - 1;
                    int etapa = ultimo ? k % 4 : (p.getId() % 13 == 0 ? 5 : 4);
                    if (etapa == 5) { paso(2); pedidos.cambiarEstado(p.getId(), EstadoPedido.ANULADO, ventas, null); continue; }
                    if (etapa >= 1) { paso(3); pedidos.cambiarEstado(p.getId(), EstadoPedido.VALIDADO, ventas, null); }
                    if (etapa >= 2) { paso(20); pedidos.cambiarEstado(p.getId(), EstadoPedido.PREPARACION, almacen, null); }
                    if (etapa >= 3) {
                        paso(24);
                        distribucion.registrarDespacho(p.getId(), ts.get(azar(3)).getId(), String.format("T001-%06d", 4100 + p.getId()), almacen);
                    }
                    if (etapa >= 4) {
                        paso(6);
                        distribucion.iniciarTransito(p.getId(), logistica);
                        paso(24 * (1 + azar(4)) + (p.getId() % 9 == 0 ? 24 * 6 : 0)); // algunas entregas llegan con retraso
                        distribucion.registrarEntrega(p.getId(), "Responsable de obra", null, logistica);
                    }
                }
            }
            // deja tres productos bajo el mínimo para mostrar las alertas
            reloj.fijar(hoy);
            for (Map.Entry<Integer, Integer> m : Map.of(0, 980, 2, 310, 4, 145).entrySet()) {
                Producto pr = ps.get(m.getKey());
                int disp = inventario.buscar(pr.getCodigo()).get(0).getStockDisponible();
                if (disp > m.getValue()) inventario.registrarSalida(pr.getId(), disp - m.getValue(), almacen, "Ajuste por inventario físico");
            }
        } finally {
            reloj.liberar();
        }
    }

    private void cargarMaestros() {
        String[][] us = {{"Administrador SIGPID", "admin@sigpid.pe", "ADMIN"}, {"Carla Ríos", "ventas@sigpid.pe", "VENDEDOR"},
                {"Jorge Salas", "almacen@sigpid.pe", "ALMACEN"}, {"Lucía Paredes", "logistica@sigpid.pe", "LOGISTICA"},
                {"Martín Vega", "gerencia@sigpid.pe", "GERENCIA"}};
        for (String[] u : us) usuarios.registrar(u[0], u[1], CLAVE_DEMO, u[2]);
        clientes.registrar(new DatosCliente("20601234571", "Constructora Andina S.A.C.", "Rosa Medina", "987 654 321", "compras@andina.pe", "Av. Argentina 1450, Lima"));
        clientes.registrar(new DatosCliente("20548812345", "Metalmecánica Industrial Centro S.R.L.", "Pedro Quispe", "964 112 908", "logistica@micentro.pe", "Jr. Huancavelica 220, Huancayo"));
        clientes.registrar(new DatosCliente("20455678901", "Ferretera del Sur E.I.R.L.", "Ana Flores", "951 300 774", "ventas@ferresur.pe", "Av. Ejército 812, Arequipa"));
        clientes.registrar(new DatosCliente("20100234567", "Minera Altiplano S.A.", "Luis Mamani", "974 228 115", "abastecimiento@altiplano.pe", "Carretera Juliaca km 4, Puno"));
        clientes.registrar(new DatosCliente("20512345678", "Distribuidora El Constructor S.A.C.", "Sofía Torres", "945 667 021", "pedidos@elconstructor.pe", "Av. Túpac Amaru 3021, Lima"));
        Usuario almacen = usuarioRepo.findByCorreo("almacen@sigpid.pe").orElseThrow();
        Object[][] prods = {{"BC-012", "Barra corrugada 1/2\" x 9 m", "Barras", "Varilla", "48.50", 1200, 3200},
                {"BC-038", "Barra corrugada 3/8\" x 9 m", "Barras", "Varilla", "26.50", 1500, 6800},
                {"BC-100", "Barra corrugada 1\" x 9 m", "Barras", "Varilla", "188.00", 400, 1350},
                {"AR-016", "Alambre recocido N.° 16", "Alambres", "kg", "5.60", 500, 5200},
                {"PA-203", "Perfil angular 2\" x 2\" x 3/16\"", "Perfiles", "Unidad", "96.00", 200, 700},
                {"PL-014", "Plancha LAC 1/4\" x 4' x 8'", "Planchas", "Unidad", "420.00", 60, 520},
                {"TU-020", "Tubo LAC redondo 2\" x 6 m", "Tubos", "Unidad", "78.00", 150, 900},
                {"CL-003", "Clavo para madera 3\"", "Clavos", "kg", "6.20", 300, 1800}};
        for (Object[] p : prods)
            inventario.registrarProducto(new DatosProducto((String) p[0], (String) p[1], (String) p[2], (String) p[3],
                    new BigDecimal((String) p[4]), (Integer) p[5], (Integer) p[6]), almacen);
        transportes.save(new Transporte("Transportes Rápido Sur S.A.C.", "ABC-123", "Juan Huamán"));
        transportes.save(new Transporte("Logística Andina E.I.R.L.", "D4F-882", "Raúl Ccori"));
        transportes.save(new Transporte("Flota propia – Camión 03", "F1K-310", "Edwin Soto"));
    }

    private boolean hayStock(List<Linea> items) {
        Map<Integer, Integer> total = new java.util.HashMap<>();
        items.forEach(l -> total.merge(l.productoId(), l.cantidad(), Integer::sum));
        return total.entrySet().stream().allMatch(e ->
                inventario.buscar("").stream().filter(i -> i.getIdProducto().equals(e.getKey())).findFirst().orElseThrow().getStockDisponible() >= e.getValue());
    }

    private int azar(int n) {
        semilla = (semilla * 9301 + 49297) % 233280; // long: en int el producto se desborda
        return (int) Math.floor(semilla / 233280.0 * n);
    }

    private void paso(int horas) {
        t = t.plusHours(horas);
        reloj.fijar(t);
    }
}
