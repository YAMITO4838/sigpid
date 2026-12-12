package pe.edu.utp.sigpid;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import pe.edu.utp.sigpid.comun.ErrorNegocio;
import pe.edu.utp.sigpid.datos.DatosDemo;
import pe.edu.utp.sigpid.dominio.EstadoCuenta;
import pe.edu.utp.sigpid.dominio.EstadoPedido;
import pe.edu.utp.sigpid.dominio.Inventario;
import pe.edu.utp.sigpid.dominio.Pedido;
import pe.edu.utp.sigpid.dominio.Usuario;
import pe.edu.utp.sigpid.repositorio.UsuarioRepository;
import pe.edu.utp.sigpid.servicio.AuthService;
import pe.edu.utp.sigpid.servicio.DistribucionService;
import pe.edu.utp.sigpid.servicio.InventarioService;
import pe.edu.utp.sigpid.servicio.PedidoService;
import pe.edu.utp.sigpid.servicio.PedidoService.Linea;

/** Reglas críticas de los Sprints 1–4 y seguridad por rol, sobre la base H2 del perfil «demo». */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class SigpidApplicationTests {

    @Autowired DatosDemo datos;
    @Autowired AuthService auth;
    @Autowired PedidoService pedidos;
    @Autowired InventarioService inventario;
    @Autowired DistribucionService distribucion;
    @Autowired UsuarioRepository usuarios;
    @Autowired MockMvc mvc;
    @Autowired TransactionTemplate tx;

    Usuario ventas;
    final LocalDate entrega = LocalDate.now().plusDays(5);

    @BeforeEach
    void datosLimpios() {
        datos.vaciar();
        datos.cargar();
        ventas = usuarios.findByCorreo("ventas@sigpid.pe").orElseThrow();
    }

    Inventario stock(String codigo) {
        return inventario.buscar(codigo).get(0);
    }

    Integer id(String codigo) {
        return stock(codigo).getIdProducto();
    }

    @Test
    void loginBloqueaLaCuentaAlTercerIntentoFallido() {
        for (int i = 1; i <= 2; i++) {
            assertThatThrownBy(() -> auth.login("almacen@sigpid.pe", "mala")).hasMessageContaining("Intentos restantes");
        }
        assertThatThrownBy(() -> auth.login("almacen@sigpid.pe", "mala")).hasMessageContaining("bloqueada");
        assertThatThrownBy(() -> auth.login("almacen@sigpid.pe", DatosDemo.CLAVE_DEMO)).hasMessageContaining("bloqueada");
        assertThat(usuarios.findByCorreo("almacen@sigpid.pe").orElseThrow().getEstado()).isEqualTo(EstadoCuenta.BLOQUEADO);
    }

    @Test
    void pedidoConStockInsuficienteNoDejaReservasParciales() {
        int antes = stock("BC-038").getStockDisponible();
        assertThatThrownBy(() -> pedidos.registrar(1, List.of(new Linea(id("BC-038"), 100), new Linea(id("BC-100"), 5000)), entrega, ventas))
                .isInstanceOf(ErrorNegocio.class).hasMessageContaining("Stock insuficiente en: BC-100");
        assertThat(stock("BC-038").getStockDisponible()).isEqualTo(antes);
    }

    @Test
    void pedidoValidoGeneraNumeroYReservaStock() {
        Inventario antes = stock("BC-038");
        int disp = antes.getStockDisponible(), res = antes.getStockReservado();
        Pedido p = pedidos.registrar(1, List.of(new Linea(id("BC-038"), 60), new Linea(id("BC-038"), 40)), entrega, ventas);
        assertThat(p.getNumero()).matches("PED-\\d{4}-\\d{5}");
        assertThat(p.getDetalles()).hasSize(1); // líneas repetidas consolidadas (RNF09)
        assertThat(stock("BC-038").getStockDisponible()).isEqualTo(disp - 100);
        assertThat(stock("BC-038").getStockReservado()).isEqualTo(res + 100);
    }

    @Test
    void fechaPasadaYTransicionInvalidaSeRechazan() {
        assertThatThrownBy(() -> pedidos.registrar(1, List.of(new Linea(id("BC-038"), 1)), LocalDate.now().minusDays(1), ventas))
                .hasMessageContaining("anterior a hoy");
        Pedido p = pedidos.registrar(1, List.of(new Linea(id("BC-038"), 1)), LocalDate.now(), ventas);
        assertThatThrownBy(() -> pedidos.cambiarEstado(p.getId(), EstadoPedido.ENTREGADO, ventas, null)).hasMessageContaining("No se puede pasar");
    }

    @Test
    void anularLiberaElStockReservado() {
        int disp = stock("BC-038").getStockDisponible();
        Pedido p = pedidos.registrar(2, List.of(new Linea(id("BC-038"), 100)), entrega, ventas);
        pedidos.cambiarEstado(p.getId(), EstadoPedido.ANULADO, ventas, null);
        assertThat(stock("BC-038").getStockDisponible()).isEqualTo(disp);
    }

    @Test
    void modificarConStockInsuficienteRevierteTodo() {
        Pedido p = pedidos.registrar(2, List.of(new Linea(id("BC-038"), 50)), entrega, ventas);
        int reservado = stock("BC-038").getStockReservado();
        assertThatThrownBy(() -> pedidos.modificar(p.getId(), List.of(new Linea(id("BC-100"), 9999)), null, ventas))
                .hasMessageContaining("Stock insuficiente");
        assertThat(stock("BC-038").getStockReservado()).isEqualTo(reservado);
        List<Integer> cantidades = tx.execute(s -> pedidos.obtener(p.getId()).getDetalles().stream().map(d -> d.getCantidad()).toList());
        assertThat(cantidades).containsExactly(50);
    }

    @Test
    void flujoCompletoHastaLaEntregaConsumeLaReserva() {
        int disp = stock("AR-016").getStockDisponible(), res = stock("AR-016").getStockReservado();
        Pedido p = pedidos.registrar(3, List.of(new Linea(id("AR-016"), 30)), entrega, ventas);
        pedidos.cambiarEstado(p.getId(), EstadoPedido.VALIDADO, ventas, null);
        pedidos.cambiarEstado(p.getId(), EstadoPedido.PREPARACION, ventas, null);
        distribucion.registrarDespacho(p.getId(), 1, "T001-999999", ventas);
        distribucion.iniciarTransito(p.getId(), ventas);
        assertThat(distribucion.registrarEntrega(p.getId(), "Ana", null, ventas).getATiempo()).isTrue();
        assertThat(stock("AR-016").getStockDisponible()).isEqualTo(disp - 30);
        assertThat(stock("AR-016").getStockReservado()).isEqualTo(res);
        Integer cambios = tx.execute(s -> pedidos.obtener(p.getId()).getHistorial().size());
        assertThat(cambios).isEqualTo(6);
    }

    @Test
    void laApiAutorizaPorRol() throws Exception {
        mvc.perform(get("/api/v1/usuarios")).andExpect(status().isUnauthorized());
        String vendedor = token("ventas@sigpid.pe");
        mvc.perform(get("/api/v1/usuarios").header("Authorization", "Bearer " + vendedor)).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/clientes").header("Authorization", "Bearer " + vendedor)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/usuarios").header("Authorization", "Bearer " + token("admin@sigpid.pe")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(5));
    }

    @Test
    void loginIncorrectoDevuelve401ConMensaje() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"correo\":\"admin@sigpid.pe\",\"clave\":\"x\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.mensaje").value("Correo o contraseña incorrectos. Intentos restantes: 2."));
    }

    private String token(String correo) {
        return auth.token(usuarios.findByCorreo(correo).orElseThrow());
    }
}
