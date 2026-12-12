package pe.edu.utp.sigpid.repositorio;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import pe.edu.utp.sigpid.dominio.Entrega;

public interface EntregaRepository extends JpaRepository<Entrega, Integer> {
    Optional<Entrega> findByPedidoId(Integer pedidoId);
}

