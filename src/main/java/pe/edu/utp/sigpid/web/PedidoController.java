package pe.edu.utp.sigpid.web;

import java.util.Arrays;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import pe.edu.utp.sigpid.comun.ErrorNegocio;
import pe.edu.utp.sigpid.dominio.EstadoPedido;
import pe.edu.utp.sigpid.dominio.Pedido;
import pe.edu.utp.sigpid.repositorio.DespachoRepository;
import pe.edu.utp.sigpid.repositorio.EntregaRepository;
import pe.edu.utp.sigpid.servicio.PedidoService;
import pe.edu.utp.sigpid.servicio.PedidoService.Linea;
import pe.edu.utp.sigpid.web.Dto.CambioEstadoReq;
import pe.edu.utp.sigpid.web.Dto.PedidoDto;
import pe.edu.utp.sigpid.web.Dto.PedidoReq;
import pe.edu.utp.sigpid.web.Dto.PedidoResumenDto;

@RestController
@RequestMapping("/api/v1/pedidos")
public class PedidoController {

    private final PedidoService pedidos;
    private final DespachoRepository despachos;
    private final EntregaRepository entregas;
    private final Actor actor;

    public PedidoController(PedidoService pedidos, DespachoRepository despachos, EntregaRepository entregas, Actor actor) {
        this.pedidos = pedidos;
        this.despachos = despachos;
        this.entregas = entregas;
        this.actor = actor;
    }

    /** RF17: listado, opcionalmente filtrado por uno o varios estados (estados=VALIDADO,PREPARACION). */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','VENDEDOR','ALMACEN','LOGISTICA','DISTRIBUCION')")
    public List<PedidoResumenDto> listar(@RequestParam(required = false) String estados) {
        List<EstadoPedido> filtro = estados == null || estados.isBlank() ? List.of()
                : Arrays.stream(estados.split(",")).map(String::trim).map(EstadoPedido::valueOf).toList();
        return pedidos.listar(filtro).stream().map(p -> PedidoResumenDto.de(p, entregas.findByPedidoId(p.getId()).orElse(null))).toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','VENDEDOR','ALMACEN','LOGISTICA','DISTRIBUCION')")
    public PedidoDto obtener(@PathVariable Integer id) {
        return detalle(pedidos.obtener(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','VENDEDOR')")
    public PedidoDto registrar(@RequestBody PedidoReq r, @AuthenticationPrincipal Jwt jwt) {
        return detalle(pedidos.registrar(r.clienteId(), lineas(r), r.fechaEntrega(), actor.de(jwt)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','VENDEDOR')")
    public PedidoDto modificar(@PathVariable Integer id, @RequestBody PedidoReq r, @AuthenticationPrincipal Jwt jwt) {
        return detalle(pedidos.modificar(id, lineas(r), r.fechaEntrega(), actor.de(jwt)));
    }

    /** Validar, pasar a preparación o anular. Despacho, tránsito y entrega pasan por /api/v1/distribucion. */
    @PostMapping("/{id}/estado")
    @PreAuthorize("hasAnyRole('ADMIN','VENDEDOR','ALMACEN')")
    public PedidoDto cambiarEstado(@PathVariable Integer id, @RequestBody CambioEstadoReq r, @AuthenticationPrincipal Jwt jwt) {
        EstadoPedido nuevo;
        try {
            nuevo = EstadoPedido.valueOf(r.estado());
        } catch (RuntimeException e) {
            throw new ErrorNegocio("TRANSICION", "Estado no válido.");
        }
        if (!List.of(EstadoPedido.VALIDADO, EstadoPedido.PREPARACION, EstadoPedido.ANULADO).contains(nuevo))
            throw new ErrorNegocio("TRANSICION", "Ese cambio de estado se registra desde el módulo de distribución.");
        return detalle(pedidos.cambiarEstado(id, nuevo, actor.de(jwt), null));
    }

    private static List<Linea> lineas(PedidoReq r) {
        return r.items() == null ? List.of() : r.items().stream().map(l -> new Linea(l.productoId(), l.cantidad())).toList();
    }

    private PedidoDto detalle(Pedido p) {
        return PedidoDto.de(p, despachos.findByPedidoId(p.getId()).orElse(null), entregas.findByPedidoId(p.getId()).orElse(null));
    }
}
