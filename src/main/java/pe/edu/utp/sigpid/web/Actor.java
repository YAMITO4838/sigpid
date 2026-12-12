package pe.edu.utp.sigpid.web;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import pe.edu.utp.sigpid.comun.ErrorNegocio;
import pe.edu.utp.sigpid.dominio.Usuario;
import pe.edu.utp.sigpid.repositorio.UsuarioRepository;

/** Obtiene el usuario que hace la solicitud a partir del token, para registrar quién hizo cada cambio (RNF12). */
@Component
public class Actor {

    private final UsuarioRepository usuarios;

    public Actor(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    public Usuario de(Jwt jwt) {
        Number uid = jwt.getClaim("uid");
        return usuarios.findById(uid.intValue()).orElseThrow(() -> new ErrorNegocio("NO_EXISTE", "Usuario no encontrado."));
    }
}
