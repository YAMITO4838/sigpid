package pe.edu.utp.sigpid.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import pe.edu.utp.sigpid.repositorio.EntregaRepository;
import pe.edu.utp.sigpid.repositorio.PedidoRepository;
import pe.edu.utp.sigpid.servicio.IndicadorService;
import pe.edu.utp.sigpid.servicio.InventarioService;
import pe.edu.utp.sigpid.web.Dto.EstadoDto;
import pe.edu.utp.sigpid.web.Dto.IndicadoresDto;
import pe.edu.utp.sigpid.web.Dto.MesDto;
import pe.edu.utp.sigpid.web.Dto.PedidoResumenDto;
import pe.edu.utp.sigpid.web.Dto.ProductoDto;

@RestController
@RequestMapping("/api/v1/indicadores")
@PreAuthorize("hasAnyRole('ADMIN','GERENCIA')")
public class IndicadorController {

    private final IndicadorService indicadores;
    private final InventarioService inventario;
    private final PedidoRepository pedidos;
    private final EntregaRepository entregas;

    public IndicadorController(IndicadorService indicadores, InventarioService inventario, PedidoRepository pedidos, EntregaRepository entregas) {
        this.indicadores = indicadores;
        this.inventario = inventario;
        this.pedidos = pedidos;
        this.entregas = entregas;
    }

    @GetMapping
    public IndicadoresDto obtener() {
        return new IndicadoresDto(indicadores.ice().doubleValue(), indicadores.npp().doubleValue(), indicadores.tpa().doubleValue(),
                indicadores.pendientes(),
                indicadores.porMes().entrySet().stream().map(e -> new MesDto(e.getKey(), e.getValue())).toList(),
                indicadores.porEstado().entrySet().stream().map(e -> new EstadoDto(e.getKey().name(), e.getValue())).toList(),
                inventario.stockBajo().stream().map(ProductoDto::de).toList(),
                pedidos.findAllByOrderByIdDesc().stream().limit(5)
                        .map(p -> PedidoResumenDto.de(p, entregas.findByPedidoId(p.getId()).orElse(null))).toList());
    }
}
