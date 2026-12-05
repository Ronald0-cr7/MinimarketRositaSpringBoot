package com.negocio.repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.negocio.entidades.ReservaStock;

@Repository
public interface ReservaStockRepository
        extends JpaRepository<ReservaStock, Long> {

    // Obtener todas las reservas del carrito
    List<ReservaStock> findByCarritoId(UUID carritoId);

    // Obtener reservas vigentes del carrito
    List<ReservaStock> findByCarritoIdAndExpiraEnAfter(
            UUID carritoId,
            OffsetDateTime fecha);

    // Buscar reserva de un producto específico
    Optional<ReservaStock> findByCarritoIdAndProducto_Id(
            UUID carritoId,
            Long productoId);

    // Calcular stock reservado por otros carritos
    @Query("""
        SELECT COALESCE(SUM(r.cantidad), 0)
        FROM ReservaStock r
        WHERE r.producto.id = :productoId
        AND r.carritoId <> :carritoId
        AND r.expiraEn > CURRENT_TIMESTAMP
        """)
    Long obtenerReservadoPorOtrosCarritos(
            @Param("productoId") Long productoId,
            @Param("carritoId") UUID carritoId);

    // Eliminar reserva de un producto
    void deleteByCarritoIdAndProducto_Id(
            UUID carritoId,
            Long productoId);

    // Liberar todas las reservas del carrito
    void deleteByCarritoId(UUID carritoId);

    // Eliminar reservas vencidas
    void deleteByExpiraEnLessThanEqual(
            OffsetDateTime fecha);
}