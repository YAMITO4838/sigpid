package pe.edu.utp.sigpid.servicio;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.edu.utp.sigpid.comun.ErrorNegocio;
import pe.edu.utp.sigpid.comun.Reglas;
import pe.edu.utp.sigpid.comun.RelojAjustable;
import pe.edu.utp.sigpid.dominio.DetallePedido;
import pe.edu.utp.sigpid.dominio.Despacho;
import pe.edu.utp.sigpid.dominio.Entrega;
import pe.edu.utp.sigpid.dominio.EstadoPedido;
import pe.edu.utp.sigpid.dominio.Pedido;
import pe.edu.utp.sigpid.dominio.Transporte;
import pe.edu.utp.sigpid.dominio.Usuario;
import pe.edu.utp.sigpid.repositorio.DespachoRepository;
import pe.edu.utp.sigpid.repositorio.EntregaRepository;
import pe.edu.utp.sigpid.repositorio.TransporteRepository;

/** Épica 5 (RF21–RF26). */
@Service
@Transactional
public class DistribucionService {

    private final PedidoService pedidos;
    private final InventarioService inventario;
    private final TransporteRepository transportes;
    private final DespachoRepository despachos;
    private final EntregaRepository entregas;
    private final RelojAjustable reloj;

    public DistribucionService(PedidoService pedidos, InventarioService inventario, TransporteRepository transportes,
                               DespachoRepository despachos, EntregaRepository entregas, RelojAjustable reloj) {
        this.pedidos = pedidos;
        this.inventario = inventario;
        this.transportes = transportes;
        this.despachos = despachos;
        this.entregas = entregas;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public List<Transporte> transportes() {
        return transportes.findAll();
    }

    /** RF22–RF24: el pedido debe estar en PREPARACION; el stock reservado sale del almacén. */
    public Despacho registrarDespacho(Integer pedidoId, Integer transporteId, String guia, Usuario actor) {
        Pedido p = pedidos.obtener(pedidoId);
        if (p.getEstado() != EstadoPedido.PREPARACION)
            throw new ErrorNegocio("ESTADO", "El pedido debe estar en PREPARACION para despacharse.");
        Transporte t = transportes.findById(transporteId == null ? -1 : transporteId)
                .orElseThrow(() -> new ErrorNegocio("NO_EXISTE", "Transporte no encontrado."));
        guia = Reglas.texto(guia);
        if (guia.isEmpty()) throw new ErrorNegocio("DATOS", "Ingrese el número de guía de remisión.");
        if (despachos.existsByGuiaRemision(guia)) throw new ErrorNegocio("DUPLICADO", "Ya existe un despacho con esa guía de remisión.");
        for (DetallePedido d : p.getDetalles()) inventario.consumirReserva(d.getProducto().getId(), d.getCantidad(), actor, p.getNumero());
        Despacho des = despachos.save(new Despacho(p, t, guia, LocalDateTime.now(reloj), actor));
        pedidos.cambiarEstado(p.getId(), EstadoPedido.DESPACHADO, actor, "Guía " + guia);
        return des;
    }

    public Pedido iniciarTransito(Integer pedidoId, Usuario actor) {
        return pedidos.cambiarEstado(pedidoId, EstadoPedido.EN_TRANSITO, actor, null);
    }

    /** RF25–RF26: confirma la recepción y registra si llegó a tiempo (insumo del ICE). */
    public Entrega registrarEntrega(Integer pedidoId, String receptor, String observacion, Usuario actor) {
        Pedido p = pedidos.obtener(pedidoId);
        receptor = Reglas.texto(receptor);
        if (receptor.isEmpty()) throw new ErrorNegocio("DATOS", "Ingrese el nombre de quien recibe.");
        if (p.getEstado() != EstadoPedido.EN_TRANSITO)
            throw new ErrorNegocio("ESTADO", "El pedido debe estar EN_TRANSITO para confirmar la entrega.");
        LocalDateTime ahora = LocalDateTime.now(reloj);
        Entrega e = entregas.save(new Entrega(p, ahora, receptor, Reglas.texto(observacion),
                !ahora.toLocalDate().isAfter(p.getFechaEntrega())));
        pedidos.cambiarEstado(p.getId(), EstadoPedido.ENTREGADO, actor, "Recibió: " + receptor);
        return e;
    }
}
