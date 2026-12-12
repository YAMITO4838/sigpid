package pe.edu.utp.sigpid.web;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import pe.edu.utp.sigpid.servicio.InventarioService;
import pe.edu.utp.sigpid.servicio.InventarioService.DatosProducto;
import pe.edu.utp.sigpid.web.Dto.MovimientoDto;
import pe.edu.utp.sigpid.web.Dto.MovimientoReq;
import pe.edu.utp.sigpid.web.Dto.ProductoDto;
import pe.edu.utp.sigpid.web.Dto.ProductoReq;

@RestController
@RequestMapping("/api/v1")
public class InventarioController {

    private final InventarioService inventario;
    private final Actor actor;

    public InventarioController(InventarioService inventario, Actor actor) {
        this.inventario = inventario;
        this.actor = actor;
    }

    @GetMapping("/productos")
    @PreAuthorize("hasAnyRole('ADMIN','ALMACEN','VENDEDOR')")
    public List<ProductoDto> buscar(@RequestParam(defaultValue = "") String q) {
        return inventario.buscar(q).stream().map(ProductoDto::de).toList();
    }

    @PostMapping("/productos")
    @PreAuthorize("hasAnyRole('ADMIN','ALMACEN')")
    public ProductoDto registrar(@RequestBody ProductoReq r, @AuthenticationPrincipal Jwt jwt) {
        var p = inventario.registrarProducto(new DatosProducto(r.codigo(), r.descripcion(), r.categoria(), r.unidad(), r.precio(),
                r.minimo(), r.stockInicial()), actor.de(jwt));
        return inventario.buscar(p.getCodigo()).stream().map(ProductoDto::de).findFirst().orElseThrow();
    }

    @GetMapping("/inventario/alertas")
    @PreAuthorize("hasAnyRole('ADMIN','ALMACEN','VENDEDOR','GERENCIA')")
    public List<ProductoDto> alertas() {
        return inventario.stockBajo().stream().map(ProductoDto::de).toList();
    }

    @GetMapping("/inventario/movimientos")
    @PreAuthorize("hasAnyRole('ADMIN','ALMACEN','VENDEDOR')")
    public List<MovimientoDto> movimientos() {
        return inventario.ultimosMovimientos().stream().map(MovimientoDto::de).toList();
    }

    @PostMapping("/inventario/movimientos")
    @PreAuthorize("hasAnyRole('ADMIN','ALMACEN')")
    public ProductoDto registrarMovimiento(@RequestBody MovimientoReq r, @AuthenticationPrincipal Jwt jwt) {
        var inv = "SALIDA".equals(r.tipo())
                ? inventario.registrarSalida(r.productoId(), r.cantidad(), actor.de(jwt), r.referencia())
                : inventario.registrarEntrada(r.productoId(), r.cantidad(), actor.de(jwt), r.referencia());
        return ProductoDto.de(inv);
    }
}
