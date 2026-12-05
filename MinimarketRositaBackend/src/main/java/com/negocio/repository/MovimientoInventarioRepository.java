package com.negocio.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import com.negocio.entidades.MovimientoInventario;

@Repository
public interface MovimientoInventarioRepository extends JpaRepository<MovimientoInventario, Long> {
    List<MovimientoInventario> findByVenta_Id(UUID ventaId);
    List<MovimientoInventario> findByMotivoAndTipo(String motivo, String tipo);
}
