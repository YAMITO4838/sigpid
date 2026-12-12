package pe.edu.utp.sigpid.servicio;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.edu.utp.sigpid.comun.ErrorNegocio;
import pe.edu.utp.sigpid.comun.Reglas;
import pe.edu.utp.sigpid.comun.RelojAjustable;
import pe.edu.utp.sigpid.dominio.EstadoCuenta;
import pe.edu.utp.sigpid.dominio.Rol;
import pe.edu.utp.sigpid.dominio.Usuario;
import pe.edu.utp.sigpid.repositorio.UsuarioRepository;

@Service
@Transactional
public class UsuarioService {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final RelojAjustable reloj;

    public UsuarioService(UsuarioRepository usuarios, PasswordEncoder encoder, RelojAjustable reloj) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public List<Usuario> listar() {
        return usuarios.findAll();
    }

    /** RF01 + RNF01: la contraseña se guarda con BCrypt, nunca en claro. */
    public Usuario registrar(String nombre, String correo, String clave, String rol) {
        nombre = Reglas.texto(nombre);
        correo = Reglas.texto(correo).toLowerCase();
        if (nombre.isEmpty()) throw new ErrorNegocio("DATOS", "El nombre es obligatorio.");
        if (!Reglas.CORREO.matcher(correo).matches()) throw new ErrorNegocio("CORREO", "El correo no tiene un formato válido.");
        if (usuarios.existsByCorreo(correo)) throw new ErrorNegocio("DUPLICADO", "Ya existe un usuario con ese correo.");
        if (clave == null || clave.length() < 8) throw new ErrorNegocio("CLAVE", "La contraseña debe tener al menos 8 caracteres.");
        return usuarios.save(new Usuario(nombre, correo, encoder.encode(clave), rol(rol), LocalDateTime.now(reloj)));
    }

    /** RF04. Reactivar una cuenta también limpia los intentos fallidos (desbloqueo). */
    public Usuario cambiarEstado(Integer id, boolean activo) {
        Usuario u = obtener(id);
        u.setEstado(activo ? EstadoCuenta.ACTIVO : EstadoCuenta.INACTIVO);
        if (activo) u.setIntentosFallidos(0);
        return u;
    }

    /** RF03. */
    public Usuario asignarRol(Integer id, String rol) {
        Usuario u = obtener(id);
        u.setRol(rol(rol));
        return u;
    }

    public Usuario obtener(Integer id) {
        return usuarios.findById(id == null ? -1 : id).orElseThrow(() -> new ErrorNegocio("NO_EXISTE", "Usuario no encontrado."));
    }

    private Rol rol(String valor) {
        try {
            return Rol.valueOf(Reglas.texto(valor));
        } catch (IllegalArgumentException e) {
            throw new ErrorNegocio("ROL", "Seleccione un rol válido.");
        }
    }
}
