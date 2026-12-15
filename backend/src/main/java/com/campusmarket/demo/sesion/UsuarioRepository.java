package com.campusmarket.demo.sesion;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Usuario> findForUpdateById(Long id);

    Optional<Usuario> findByCorreo(String correo);
    boolean existsByCorreo(String correo); // agregado por S1-T09
}
