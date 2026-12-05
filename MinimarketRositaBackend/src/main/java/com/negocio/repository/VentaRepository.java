package com.negocio.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.negocio.entidades.Venta;

import jakarta.persistence.LockModeType;

@Repository
public interface VentaRepository
        extends JpaRepository<Venta, UUID> {

    // LISTAR VENTAS
    List<Venta> findAllByOrderByCreadoEnDesc();

    // FILTRAR POR ORIGEN
    List<Venta> findByOrigen(String origen);

    // VERIFICAR SI UN PEDIDO YA GENERO UNA VENTA
    boolean existsByPedidoId(UUID pedidoId);

    // OBTENER TASA DE IGV DE LA TIENDA
    @Query(value = """
        SELECT tasa_igv
        FROM public.tienda
        WHERE id = 1
        """, nativeQuery = true)
    BigDecimal obtenerTasaIgv();

    // BLOQUEAR VENTA PARA EDITAR O ELIMINAR
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM Venta v WHERE v.id = :id")
    Optional<Venta> buscarParaModificar(
            @Param("id") UUID id);

}