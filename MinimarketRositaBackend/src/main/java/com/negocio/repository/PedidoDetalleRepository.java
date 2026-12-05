package com.negocio.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.negocio.entidades.PedidoDetalle;

@Repository
public interface PedidoDetalleRepository
        extends JpaRepository<PedidoDetalle, Long> {

    // Obtener los productos de un pedido
    List<PedidoDetalle> findByPedido_Id(UUID pedidoId);

}