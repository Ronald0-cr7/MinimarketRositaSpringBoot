
package com.negocio.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.negocio.entidades.AdminLogin;

@Repository
public interface AdminLoginRepository
        extends JpaRepository<AdminLogin, Long> {

    // Buscar administrador por correo

    Optional<AdminLogin> findByCorreoIgnoreCase(String correo);

    // Buscar administrador activo por correo

    Optional<AdminLogin> findByCorreoIgnoreCaseAndActivoTrue(
            String correo);

}
