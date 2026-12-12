package pe.edu.utp.sigpid.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.edu.utp.sigpid.dominio.Transporte;

public interface TransporteRepository extends JpaRepository<Transporte, Integer> {
}

