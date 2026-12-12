package pe.edu.utp.sigpid.servicio;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.edu.utp.sigpid.comun.ErrorNegocio;
import pe.edu.utp.sigpid.comun.Reglas;
import pe.edu.utp.sigpid.comun.RelojAjustable;
import pe.edu.utp.sigpid.dominio.EstadoRegistro;
import pe.edu.utp.sigpid.dominio.Inventario;
import pe.edu.utp.sigpid.dominio.MovimientoInventario;
import pe.edu.utp.sigpid.dominio.Producto;
import pe.edu.utp.sigpid.dominio.TipoMovimiento;
import pe.edu.utp.sigpid.dominio.Usuario;
import pe.edu.utp.sigpid.repositorio.InventarioRepository;
import pe.edu.utp.sigpid.repositorio.MovimientoRepository;
import pe.edu.utp.sigpid.repositorio.ProductoRepository;

@Service
@Transactional
public class InventarioService {

    public record DatosProducto(String codigo, String descripcion, String categoria, String unidad, BigDecimal precio,
                                Integer minimo, Integer stockInicial) {
    }

    private final ProductoRepository productos;
    private final InventarioRepository inventarios;
    private final MovimientoRepository movimientos;
    private final RelojAjustable reloj;

    public InventarioService(ProductoRepository productos, InventarioRepository inventarios, MovimientoRepository movimientos,
                             RelojAjustable reloj) {
        this.productos = productos;
        this.inventarios = inventarios;
        this.movimientos = movimientos;
        this.reloj = reloj;
    }

    /** RF09: el producto nace con su fila de inventario; el stock inicial queda registrado como ENTRADA (RNF08). */
    public Producto registrarProducto(DatosProducto d, Usuario actor) {
        String codigo = Reglas.texto(d.codigo()).toUpperCase();
        if (!Reglas.CODIGO_PRODUCTO.matcher(codigo).matches())
            throw new ErrorNegocio("CODIGO", "El código debe tener el formato AA-000 (ej. BC-100).");
        if (productos.existsByCodigo(codigo)) throw new ErrorNegocio("DUPLICADO", "Ya existe un producto con ese código.");
        if (Reglas.texto(d.descripcion()).isEmpty()) throw new ErrorNegocio("DATOS", "La descripción es obligatoria.");
        if (d.precio() == null || d.precio().signum() <= 0) throw new ErrorNegocio("PRECIO", "El precio debe ser mayor que cero.");
        if (d.minimo() == null || d.minimo() < 0)
            throw new ErrorNegocio("MINIMO", "El stock mínimo debe ser un entero mayor o igual a cero.");
        String categoria = Reglas.texto(d.categoria()).isEmpty() ? "General" : Reglas.texto(d.categoria());
        String unidad = Reglas.texto(d.unidad()).isEmpty() ? "Unidad" : Reglas.texto(d.unidad());
        Producto p = productos.save(new Producto(codigo, Reglas.texto(d.descripcion()), categoria, unidad, d.precio()));
        inventarios.save(new Inventario(p, d.minimo()));
        if (d.stockInicial() != null && d.stockInicial() > 0) registrarEntrada(p.getId(), d.stockInicial(), actor, "Stock inicial");
        return p;
    }

    /** RF12. */
    public Inventario registrarEntrada(Integer productoId, Integer cantidad, Usuario actor, String referencia) {
        Reglas.validarCantidad(cantidad);
        Inventario inv = bloquear(productoId);
        inv.setStockDisponible(inv.getStockDisponible() + cantidad);
        mover(inv.getProducto(), TipoMovimiento.ENTRADA, cantidad, actor, referencia);
        return inv;
    }

    /** RF13: no se puede retirar más de lo disponible. */
    public Inventario registrarSalida(Integer productoId, Integer cantidad, Usuario actor, String referencia) {
        Reglas.validarCantidad(cantidad);
        Inventario inv = bloquear(productoId);
        if (cantidad > inv.getStockDisponible())
            throw new ErrorNegocio("STOCK", "Stock insuficiente: disponible " + inv.getStockDisponible() + ", solicitado " + cantidad + ".");
        inv.setStockDisponible(inv.getStockDisponible() - cantidad);
        mover(inv.getProducto(), TipoMovimiento.SALIDA, cantidad, actor, referencia);
        return inv;
    }

    void reservar(Inventario inv, int cantidad, Usuario actor, String referencia) {
        inv.setStockDisponible(inv.getStockDisponible() - cantidad);
        inv.setStockReservado(inv.getStockReservado() + cantidad);
        mover(inv.getProducto(), TipoMovimiento.RESERVA, cantidad, actor, referencia);
    }

    void liberar(Integer productoId, int cantidad, Usuario actor, String referencia) {
        Inventario inv = bloquear(productoId);
        inv.setStockReservado(inv.getStockReservado() - cantidad);
        inv.setStockDisponible(inv.getStockDisponible() + cantidad);
        mover(inv.getProducto(), TipoMovimiento.LIBERACION, cantidad, actor, referencia);
    }

    /** Al despachar, lo reservado sale físicamente del almacén. */
    void consumirReserva(Integer productoId, int cantidad, Usuario actor, String referencia) {
        Inventario inv = bloquear(productoId);
        inv.setStockReservado(inv.getStockReservado() - cantidad);
        mover(inv.getProducto(), TipoMovimiento.SALIDA, cantidad, actor, referencia);
    }

    Inventario bloquear(Integer productoId) {
        return inventarios.bloquear(productoId == null ? -1 : productoId)
                .orElseThrow(() -> new ErrorNegocio("NO_EXISTE", "Producto no encontrado."));
    }

    /** RF11 + búsqueda por código o descripción. */
    @Transactional(readOnly = true)
    public List<Inventario> buscar(String texto) {
        String t = Reglas.texto(texto).toLowerCase();
        return inventarios.findAll().stream()
                .filter(i -> t.isEmpty() || i.getProducto().getCodigo().toLowerCase().contains(t)
                        || i.getProducto().getDescripcion().toLowerCase().contains(t))
                .sorted(Comparator.comparing(Inventario::getIdProducto)).toList();
    }

    /** RF14: alerta cuando el disponible es igual o menor al mínimo. */
    @Transactional(readOnly = true)
    public List<Inventario> stockBajo() {
        return inventarios.findAll().stream()
                .filter(i -> i.getProducto().getEstado() == EstadoRegistro.ACTIVO && i.bajoMinimo())
                .sorted(Comparator.comparing(Inventario::getIdProducto)).toList();
    }

    @Transactional(readOnly = true)
    public List<MovimientoInventario> ultimosMovimientos() {
        return movimientos.findTop10ByOrderByIdDesc();
    }

    private void mover(Producto p, TipoMovimiento tipo, int cantidad, Usuario actor, String referencia) {
        movimientos.save(new MovimientoInventario(p, tipo, cantidad, LocalDateTime.now(reloj), actor, Reglas.texto(referencia)));
    }
}
