package pe.edu.utp.sigpid.web;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import pe.edu.utp.sigpid.repositorio.EntregaRepository;
import pe.edu.utp.sigpid.repositorio.PedidoRepository;
import pe.edu.utp.sigpid.servicio.ClienteService;
import pe.edu.utp.sigpid.servicio.ClienteService.DatosCliente;
import pe.edu.utp.sigpid.web.Dto.ClienteDto;
import pe.edu.utp.sigpid.web.Dto.PedidoResumenDto;

@RestController
@RequestMapping("/api/v1/clientes")
@PreAuthorize("hasAnyRole('ADMIN','VENDEDOR')")
public class ClienteController {

    private final ClienteService clientes;
    private final PedidoRepository pedidos;
    private final EntregaRepository entregas;

    public ClienteController(ClienteService clientes, PedidoRepository pedidos, EntregaRepository entregas) {
        this.clientes = clientes;
        this.pedidos = pedidos;
        this.entregas = entregas;
    }

    @GetMapping
    public List<ClienteDto> buscar(@RequestParam(defaultValue = "") String q) {
        return clientes.buscar(q).stream().map(c -> ClienteDto.de(c, pedidos.countByClienteId(c.getId()))).toList();
    }

    @PostMapping
    public ClienteDto registrar(@RequestBody DatosCliente d) {
        return ClienteDto.de(clientes.registrar(d), 0);
    }

    @PutMapping("/{id}")
    public ClienteDto actualizar(@PathVariable Integer id, @RequestBody DatosCliente d) {
        return ClienteDto.de(clientes.actualizar(id, d), pedidos.countByClienteId(id));
    }

    @GetMapping("/{id}/pedidos")
    public List<PedidoResumenDto> historial(@PathVariable Integer id) {
        return clientes.historial(id).stream()
                .map(p -> PedidoResumenDto.de(p, entregas.findByPedidoId(p.getId()).orElse(null))).toList();
    }
}
