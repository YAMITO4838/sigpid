package pe.edu.utp.sigpid.web;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import pe.edu.utp.sigpid.dominio.Usuario;
import pe.edu.utp.sigpid.servicio.AuthService;
import pe.edu.utp.sigpid.web.Dto.LoginReq;
import pe.edu.utp.sigpid.web.Dto.SesionDto;
import pe.edu.utp.sigpid.web.Dto.UsuarioDto;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService auth;
    private final Actor actor;

    public AuthController(AuthService auth, Actor actor) {
        this.auth = auth;
        this.actor = actor;
    }

    @PostMapping("/login")
    public SesionDto login(@RequestBody LoginReq req) {
        Usuario u = auth.login(req.correo(), req.clave());
        return new SesionDto(auth.token(u), UsuarioDto.de(u));
    }

    /** La interfaz renueva el token mientras el usuario está activo; sin actividad expira a los 15 minutos (RNF03). */
    @PostMapping("/renovar")
    public SesionDto renovar(@AuthenticationPrincipal Jwt jwt) {
        Usuario u = actor.de(jwt);
        return new SesionDto(auth.token(u), UsuarioDto.de(u));
    }
}
