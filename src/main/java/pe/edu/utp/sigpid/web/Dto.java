package pe.edu.utp.sigpid.web;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import pe.edu.utp.sigpid.dominio.Cliente;
import pe.edu.utp.sigpid.dominio.DetallePedido;
import pe.edu.utp.sigpid.dominio.Despacho;
import pe.edu.utp.sigpid.dominio.Entrega;
import pe.edu.utp.sigpid.dominio.HistorialEstado;
import pe.edu.utp.sigpid.dominio.Inventario;
import pe.edu.utp.sigpid.dominio.MovimientoInventario;
import pe.edu.utp.sigpid.dominio.Pedido;
import pe.edu.utp.sigpid.dominio.Transporte;
import pe.edu.utp.sigpid.dominio.Usuario;

/** Objetos que viajan en la API REST (JSON). Las entidades JPA nunca se exponen directamente. */
public final class Dto {

    private Dto() {
    }

    public record UsuarioDto(Integer id, String nombre, String correo, String rol, String estado, Integer intentosFallidos) {
        static UsuarioDto de(Usuario u) {
            return new UsuarioDto(u.getId(), u.getNombre(), u.getCorreo(), u.getRol().name(), u.getEstado().name(), u.getIntentosFallidos());
        }
    }

    public record SesionDto(String token, UsuarioDto usuario) {
    }

    public record ClienteDto(Integer id, String ruc, String razonSocial, String contacto, String telefono, String correo,
                             String direccion, String estado, long pedidos) {
        static ClienteDto de(Cliente c, long pedidos) {
            return new ClienteDto(c.getId(), c.getRuc(), c.getRazonSocial(), c.getContacto(), c.getTelefono(), c.getCorreo(),
                    c.getDireccion(), c.getEstado().name(), pedidos);
        }
    }

    public record ProductoDto(Integer id, String codigo, String descripcion, String categoria, String unidad, BigDecimal precio,
                              int disponible, int reservado, int minimo, String estado) {
        static ProductoDto de(Inventario i) {
            var p = i.getProducto();
            return new ProductoDto(p.getId(), p.getCodigo(), p.getDescripcion(), p.getCategoria(), p.getUnidadMedida(),
                    p.getPrecioUnitario(), i.getStockDisponible(), i.getStockReservado(), i.getStockMinimo(), p.getEstado().name());
        }
    }

    public record MovimientoDto(Long id, LocalDateTime fecha, String codigo, String tipo, int cantidad, String referencia, String usuario) {
        static MovimientoDto de(MovimientoInventario m) {
            return new MovimientoDto(m.getId(), m.getFecha(), m.getProducto().getCodigo(), m.getTipo().name(), m.getCantidad(),
                    m.getReferencia(), m.getUsuario().getCorreo());
        }
    }

    public record PedidoResumenDto(Integer id, String numero, Integer clienteId, String cliente, LocalDateTime fechaRegistro,
                                   LocalDate fechaEntrega, BigDecimal total, String estado, LocalDateTime fechaEntregado, Boolean aTiempo) {
        static PedidoResumenDto de(Pedido p, Entrega e) {
            return new PedidoResumenDto(p.getId(), p.getNumero(), p.getCliente().getId(), p.getCliente().getRazonSocial(),
                    p.getFechaRegistro(), p.getFechaEntrega(), p.getTotal(), p.getEstado().name(),
                    e == null ? null : e.getFechaEntrega(), e == null ? null : e.getATiempo());
        }
    }

    public record LineaDto(Integer productoId, String codigo, String descripcion, int cantidad, BigDecimal precioUnitario, BigDecimal subtotal) {
        static LineaDto de(DetallePedido d) {
            return new LineaDto(d.getProducto().getId(), d.getProducto().getCodigo(), d.getProducto().getDescripcion(), d.getCantidad(),
                    d.getPrecioUnitario(), d.getSubtotal());
        }
    }

    public record HistorialDto(String estado, LocalDateTime fecha, String usuario, String observacion) {
        static HistorialDto de(HistorialEstado h) {
            return new HistorialDto(h.getEstado().name(), h.getFecha(), h.getUsuario().getNombre(), h.getObservacion());
        }
    }

    public record PedidoDto(Integer id, String numero, Integer clienteId, String cliente, String registradoPor, LocalDateTime fechaRegistro,
                            LocalDate fechaEntrega, String estado, BigDecimal total, List<String> accionesPermitidas, List<LineaDto> detalles,
                            List<HistorialDto> historial, String guiaRemision, String transporte, String receptor, Boolean aTiempo) {
        static PedidoDto de(Pedido p, Despacho d, Entrega e) {
            return new PedidoDto(p.getId(), p.getNumero(), p.getCliente().getId(), p.getCliente().getRazonSocial(), p.getUsuario().getNombre(),
                    p.getFechaRegistro(), p.getFechaEntrega(), p.getEstado().name(), p.getTotal(),
                    p.getEstado().siguientes().stream().map(Enum::name).sorted().toList(),
                    p.getDetalles().stream().map(LineaDto::de).toList(), p.getHistorial().stream().map(HistorialDto::de).toList(),
                    d == null ? null : d.getGuiaRemision(), d == null ? null : d.getTransporte().getEmpresa(),
                    e == null ? null : e.getReceptor(), e == null ? null : e.getATiempo());
        }
    }

    public record TransporteDto(Integer id, String empresa, String placa, String conductor) {
        static TransporteDto de(Transporte t) {
            return new TransporteDto(t.getId(), t.getEmpresa(), t.getPlaca(), t.getConductor());
        }
    }

    public record IndicadoresDto(double ice, double npp, double tpa, long pendientes, List<MesDto> porMes, List<EstadoDto> porEstado,
                                 List<ProductoDto> stockBajo, List<PedidoResumenDto> ultimos) {
    }

    public record MesDto(String mes, long pedidos) {
    }

    public record EstadoDto(String estado, long cantidad) {
    }

    // ---------- solicitudes ----------
    public record LoginReq(String correo, String clave) {
    }

    public record UsuarioReq(String nombre, String correo, String clave, String rol) {
    }

    public record EstadoUsuarioReq(boolean activo) {
    }

    public record RolReq(String rol) {
    }

    public record ProductoReq(String codigo, String descripcion, String categoria, String unidad, BigDecimal precio, Integer minimo,
                              Integer stockInicial) {
    }

    public record MovimientoReq(Integer productoId, String tipo, Integer cantidad, String referencia) {
    }

    public record LineaReq(Integer productoId, Integer cantidad) {
    }

    public record PedidoReq(Integer clienteId, LocalDate fechaEntrega, List<LineaReq> items) {
    }

    public record CambioEstadoReq(String estado) {
    }

    public record DespachoReq(Integer transporteId, String guiaRemision) {
    }

    public record EntregaReq(String receptor, String observacion) {
    }
}
