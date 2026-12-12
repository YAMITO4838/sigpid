package pe.edu.utp.sigpid.servicio;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.edu.utp.sigpid.comun.ErrorNegocio;
import pe.edu.utp.sigpid.comun.RelojAjustable;
import pe.edu.utp.sigpid.dominio.EstadoCuenta;
import pe.edu.utp.sigpid.dominio.Usuario;
import pe.edu.utp.sigpid.repositorio.UsuarioRepository;

@Service
public class AuthService {

    public static final int MAX_INTENTOS = 3;

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final JwtEncoder jwt;
    private final RelojAjustable reloj;
    private final long minutosSesion;

    public AuthService(UsuarioRepository usuarios, PasswordEncoder encoder, JwtEncoder jwt, RelojAjustable reloj,
                       @Value("${sigpid.jwt.minutos}") long minutosSesion) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.jwt = jwt;
        this.reloj = reloj;
        this.minutosSesion = minutosSesion;
    }

    /** RF02. Los intentos fallidos deben guardarse aunque el método termine con error, por eso no se revierte. */
    @Transactional(noRollbackFor = ErrorNegocio.class)
    public Usuario login(String correo, String clave) {
        Usuario u = usuarios.findByCorreo(correo == null ? "" : correo.trim().toLowerCase())
                .orElseThrow(() -> new ErrorNegocio("CREDENCIALES", "Correo o contraseña incorrectos."));
        if (u.getEstado() == EstadoCuenta.BLOQUEADO)
            throw new ErrorNegocio("BLOQUEADO", "La cuenta está bloqueada por intentos fallidos. Contacte al administrador.");
        if (u.getEstado() == EstadoCuenta.INACTIVO)
            throw new ErrorNegocio("INACTIVO", "La cuenta está desactivada. Contacte al administrador.");
        if (clave == null || !encoder.matches(clave, u.getClaveHash())) {
            u.setIntentosFallidos(u.getIntentosFallidos() + 1);
            if (u.getIntentosFallidos() >= MAX_INTENTOS) {
                u.setEstado(EstadoCuenta.BLOQUEADO);
                throw new ErrorNegocio("BLOQUEADO", "La cuenta está bloqueada por intentos fallidos. Contacte al administrador.");
            }
            throw new ErrorNegocio("CREDENCIALES",
                    "Correo o contraseña incorrectos. Intentos restantes: " + (MAX_INTENTOS - u.getIntentosFallidos()) + ".");
        }
        u.setIntentosFallidos(0);
        u.setUltimoAcceso(LocalDateTime.now(reloj));
        return u;
    }

    /** Token de corta duración: si el usuario deja de usar el sistema 15 minutos, la sesión expira (RNF03). */
    public String token(Usuario u) {
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("sigpid").issuedAt(ahora).expiresAt(ahora.plus(minutosSesion, ChronoUnit.MINUTES))
                .subject(u.getCorreo())
                .claim("uid", u.getId()).claim("nombre", u.getNombre()).claim("rol", u.getRol().name())
                .build();
        return jwt.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}
