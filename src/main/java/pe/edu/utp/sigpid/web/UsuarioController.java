package pe.edu.utp.sigpid.web;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import pe.edu.utp.sigpid.servicio.UsuarioService;
import pe.edu.utp.sigpid.web.Dto.EstadoUsuarioReq;
import pe.edu.utp.sigpid.web.Dto.RolReq;
import pe.edu.utp.sigpid.web.Dto.UsuarioDto;
import pe.edu.utp.sigpid.web.Dto.UsuarioReq;

@RestController
@RequestMapping("/api/v1/usuarios")
@PreAuthorize("hasRole('ADMIN')")
public class UsuarioController {

    private final UsuarioService usuarios;

    public UsuarioController(UsuarioService usuarios) {
        this.usuarios = usuarios;
    }

    @GetMapping
    public List<UsuarioDto> listar() {
        return usuarios.listar().stream().map(UsuarioDto::de).toList();
    }

    @PostMapping
    public UsuarioDto registrar(@RequestBody UsuarioReq r) {
        return UsuarioDto.de(usuarios.registrar(r.nombre(), r.correo(), r.clave(), r.rol()));
    }

    @PatchMapping("/{id}/estado")
    public UsuarioDto estado(@PathVariable Integer id, @RequestBody EstadoUsuarioReq r) {
        return UsuarioDto.de(usuarios.cambiarEstado(id, r.activo()));
    }

    @PatchMapping("/{id}/rol")
    public UsuarioDto rol(@PathVariable Integer id, @RequestBody RolReq r) {
        return UsuarioDto.de(usuarios.asignarRol(id, r.rol()));
    }
}
