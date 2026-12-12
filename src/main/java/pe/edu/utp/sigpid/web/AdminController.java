package pe.edu.utp.sigpid.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import pe.edu.utp.sigpid.datos.DatosDemo;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final DatosDemo datos;

    public AdminController(DatosDemo datos) {
        this.datos = datos;
    }

    /** Devuelve la base al estado inicial de demostración (útil antes de exponer). */
    @PostMapping("/restablecer-demo")
    public void restablecer() {
        datos.vaciar();
        datos.cargar();
    }
}
