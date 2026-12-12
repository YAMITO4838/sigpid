package pe.edu.utp.sigpid.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.edu.utp.sigpid.dominio.Producto;

public interface ProductoRepository extends JpaRepository<Producto, Integer> {
    boolean existsByCodigo(String codigo);
}

