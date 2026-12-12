package pe.edu.utp.sigpid.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.edu.utp.sigpid.dominio.Cliente;

public interface ClienteRepository extends JpaRepository<Cliente, Integer> {
    boolean existsByRuc(String ruc);
}

