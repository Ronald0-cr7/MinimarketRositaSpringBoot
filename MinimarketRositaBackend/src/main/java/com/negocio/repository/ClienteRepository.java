package com.negocio.repository;
import com.negocio.entidades.Cliente;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ClienteRepository extends JpaRepository<Cliente,UUID> {
 Optional<Cliente> findByCorreoIgnoreCaseAndActivoTrue(String correo);
 boolean existsByCorreoIgnoreCase(String correo);
 boolean existsByDni(String dni);
}