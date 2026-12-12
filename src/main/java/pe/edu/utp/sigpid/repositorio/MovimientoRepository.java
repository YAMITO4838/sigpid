package pe.edu.utp.sigpid.repositorio;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.edu.utp.sigpid.dominio.MovimientoInventario;

public interface MovimientoRepository extends JpaRepository<MovimientoInventario, Long> {
    List<MovimientoInventario> findTop10ByOrderByIdDesc();
}

