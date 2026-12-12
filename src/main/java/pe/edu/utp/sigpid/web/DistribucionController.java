package pe.edu.utp.sigpid.web;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import pe.edu.utp.sigpid.servicio.DistribucionService;
import pe.edu.utp.sigpid.web.Dto.DespachoReq;
import pe.edu.utp.sigpid.web.Dto.EntregaReq;
import pe.edu.utp.sigpid.web.Dto.TransporteDto;

@RestController
@RequestMapping("/api/v1/distribucion")
@PreAuthorize("hasAnyRole('ADMIN','ALMACEN','LOGISTICA','DISTRIBUCION')")
public class DistribucionController {

    private final DistribucionService distribucion;
    private final Actor actor;

    public DistribucionController(DistribucionService distribucion, Actor actor) {
        this.distribucion = distribucion;
        this.actor = actor;
    }

    @GetMapping("/transportes")
    public List<TransporteDto> transportes() {
        return distribucion.transportes().stream().map(TransporteDto::de).toList();
    }

    @PostMapping("/{pedidoId}/despacho")
    public void despachar(@PathVariable Integer pedidoId, @RequestBody DespachoReq r, @AuthenticationPrincipal Jwt jwt) {
        distribucion.registrarDespacho(pedidoId, r.transporteId(), r.guiaRemision(), actor.de(jwt));
    }

    @PostMapping("/{pedidoId}/transito")
    public void transito(@PathVariable Integer pedidoId, @AuthenticationPrincipal Jwt jwt) {
        distribucion.iniciarTransito(pedidoId, actor.de(jwt));
    }

    @PostMapping("/{pedidoId}/entrega")
    public void entregar(@PathVariable Integer pedidoId, @RequestBody EntregaReq r, @AuthenticationPrincipal Jwt jwt) {
        distribucion.registrarEntrega(pedidoId, r.receptor(), r.observacion(), actor.de(jwt));
    }
}
