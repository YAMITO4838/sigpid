package pe.edu.utp.sigpid.servicio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.edu.utp.sigpid.comun.ErrorNegocio;
import pe.edu.utp.sigpid.comun.Reglas;
import pe.edu.utp.sigpid.comun.RelojAjustable;
import pe.edu.utp.sigpid.dominio.Cliente;
import pe.edu.utp.sigpid.dominio.DetallePedido;
import pe.edu.utp.sigpid.dominio.EstadoPedido;
import pe.edu.utp.sigpid.dominio.EstadoRegistro;
import pe.edu.utp.sigpid.dominio.HistorialEstado;
import pe.edu.utp.sigpid.dominio.Inventario;
import pe.edu.utp.sigpid.dominio.Pedido;
import pe.edu.utp.sigpid.dominio.Usuario;
import pe.edu.utp.sigpid.repositorio.ClienteRepository;
import pe.edu.utp.sigpid.repositorio.PedidoRepository;

/** Épica 4 (RF15–RF20). Toda operación es transaccional: si una regla falla no queda ninguna reserva parcial. */
@Service
@Transactional
public class PedidoService {

    public record Linea(Integer productoId, Integer cantidad) {
    }

    private final PedidoRepository pedidos;
    private final ClienteRepository clientes;
    private final InventarioService inventario;
    private final RelojAjustable reloj;

    public PedidoService(PedidoRepository pedidos, ClienteRepository clientes, InventarioService inventario, RelojAjustable reloj) {
        this.pedidos = pedidos;
        this.clientes = clientes;
        this.inventario = inventario;
        this.reloj = reloj;
    }

    public static String generarNumero(int anio, int n) {
        return String.format("PED-%d-%05d", anio, n);
    }

    /** RF15–RF16 + RNF10: valida cliente, cantidades, fecha y stock; luego reserva y genera el número único. */
    public Pedido registrar(Integer clienteId, List<Linea> items, LocalDate fechaEntrega, Usuario actor) {
        Cliente cliente = clienteId == null ? null : clientes.findById(clienteId).orElse(null);
        if (cliente == null || cliente.getEstado() != EstadoRegistro.ACTIVO) throw new ErrorNegocio("CLIENTE", "Seleccione un cliente activo.");
        Map<Integer, Integer> lineas = consolidar(items);
        LocalDateTime ahora = LocalDateTime.now(reloj);
        if (fechaEntrega == null || fechaEntrega.isBefore(ahora.toLocalDate()))
            throw new ErrorNegocio("FECHA", "La fecha estimada de entrega no puede ser anterior a hoy.");
        // el número definitivo depende del id generado; mientras tanto se guarda uno temporal único
        Pedido p = pedidos.saveAndFlush(new Pedido("T" + UUID.randomUUID().toString().replace("-", "").substring(0, 13),
                cliente, actor, ahora, fechaEntrega));
        p.setNumero(generarNumero(ahora.getYear(), p.getId()));
        validarYReservar(p, lineas, actor);
        p.getHistorial().add(new HistorialEstado(p, EstadoPedido.REGISTRADO, ahora, actor, null));
        return p;
    }

    /** RF18: solo pedidos REGISTRADO. Se liberan las reservas anteriores y se reservan las nuevas en la misma transacción. */
    public Pedido modificar(Integer id, List<Linea> items, LocalDate fechaEntrega, Usuario actor) {
        Pedido p = obtener(id);
        if (p.getEstado() != EstadoPedido.REGISTRADO)
            throw new ErrorNegocio("ESTADO", "Solo se pueden modificar pedidos en estado REGISTRADO.");
        Map<Integer, Integer> lineas = consolidar(items);
        if (fechaEntrega != null) {
            if (fechaEntrega.isBefore(LocalDate.now(reloj)))
                throw new ErrorNegocio("FECHA", "La fecha estimada de entrega no puede ser anterior a hoy.");
            p.setFechaEntrega(fechaEntrega);
        }
        for (DetallePedido d : p.getDetalles()) inventario.liberar(d.getProducto().getId(), d.getCantidad(), actor, p.getNumero());
        validarYReservar(p, lineas, actor);
        return p;
    }

    /** RF19 + RNF12: aplica la tabla de transiciones y deja constancia en el historial. */
    public Pedido cambiarEstado(Integer id, EstadoPedido nuevo, Usuario actor, String observacion) {
        Pedido p = obtener(id);
        if (nuevo == null || !p.getEstado().siguientes().contains(nuevo))
            throw new ErrorNegocio("TRANSICION", "No se puede pasar de " + p.getEstado() + " a " + nuevo + ".");
        if (nuevo == EstadoPedido.ANULADO)
            for (DetallePedido d : p.getDetalles()) inventario.liberar(d.getProducto().getId(), d.getCantidad(), actor, p.getNumero());
        p.setEstado(nuevo);
        p.getHistorial().add(new HistorialEstado(p, nuevo, LocalDateTime.now(reloj), actor, observacion));
        return p;
    }

    @Transactional(readOnly = true)
    public List<Pedido> listar(Collection<EstadoPedido> estados) {
        return estados == null || estados.isEmpty() ? pedidos.findAllByOrderByIdDesc() : pedidos.findByEstadoInOrderByIdDesc(estados);
    }

    public Pedido obtener(Integer id) {
        return pedidos.findById(id == null ? -1 : id).orElseThrow(() -> new ErrorNegocio("NO_EXISTE", "Pedido no encontrado."));
    }

    /** RNF09: las líneas repetidas del mismo producto se suman en una sola. */
    Map<Integer, Integer> consolidar(List<Linea> items) {
        if (items == null || items.isEmpty()) throw new ErrorNegocio("ITEMS", "El pedido debe tener al menos un producto.");
        Map<Integer, Integer> lineas = new LinkedHashMap<>();
        for (Linea it : items) {
            Reglas.validarCantidad(it.cantidad());
            lineas.merge(it.productoId(), it.cantidad(), Integer::sum);
        }
        return lineas;
    }

    /** Primero verifica todas las líneas y solo después reserva: o se reserva todo o nada. */
    private void validarYReservar(Pedido p, Map<Integer, Integer> lineas, Usuario actor) {
        List<String> faltantes = new ArrayList<>();
        Map<Integer, Inventario> filas = new LinkedHashMap<>();
        for (Map.Entry<Integer, Integer> l : lineas.entrySet()) {
            Inventario inv = inventario.bloquear(l.getKey());
            filas.put(l.getKey(), inv);
            if (l.getValue() > inv.getStockDisponible()) faltantes.add(inv.getProducto().getCodigo());
        }
        if (!faltantes.isEmpty())
            throw new ErrorNegocio("STOCK", "Stock insuficiente en: " + String.join(", ", faltantes) + ". El pedido no puede registrarse.");
        // se actualizan las líneas existentes en lugar de borrarlas y crearlas: la clave (pedido, producto) no puede repetirse
        p.getDetalles().removeIf(d -> !lineas.containsKey(d.getProducto().getId()));
        for (Map.Entry<Integer, Integer> l : lineas.entrySet()) {
            Inventario inv = filas.get(l.getKey());
            inventario.reservar(inv, l.getValue(), actor, p.getNumero());
            p.getDetalles().stream().filter(d -> d.getProducto().getId().equals(l.getKey())).findFirst()
                    .ifPresentOrElse(d -> d.setCantidad(l.getValue()),
                            () -> p.getDetalles().add(new DetallePedido(p, inv.getProducto(), l.getValue())));
        }
        p.setTotal(p.getDetalles().stream().map(DetallePedido::getSubtotal).reduce(BigDecimal.ZERO, BigDecimal::add));
    }
}
