package com.negocio.security;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.stereotype.Service;

import com.negocio.entidades.AdminLogin;
import com.negocio.repository.AdminLoginRepository;

@Service
public class AdminUserDetailsService implements UserDetailsService {

    private final AdminLoginRepository adminLoginRepository;

    public AdminUserDetailsService(
            AdminLoginRepository adminLoginRepository) {

        this.adminLoginRepository = adminLoginRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String correo)
            throws UsernameNotFoundException {

        AdminLogin administrador = adminLoginRepository
                .findByCorreoIgnoreCaseAndActivoTrue(correo)
                .orElseThrow(() ->
                    new UsernameNotFoundException(
                        "Credenciales incorrectas"
                    )
                );

        return new AdministradorAutenticado(
                administrador.getId(),
                administrador.getCorreo(),
                administrador.getPasswordHash()
        );
    }

    public static class AdministradorAutenticado extends User {

        private static final long serialVersionUID = 1L;

        private final Long id;

        public AdministradorAutenticado(
                Long id,
                String correo,
                String passwordHash) {

            super(
                correo,
                passwordHash,
                AuthorityUtils.createAuthorityList("ROLE_ADMIN")
            );

            this.id = id;
        }

        public Long id() {
            return id;
        }
    }
}