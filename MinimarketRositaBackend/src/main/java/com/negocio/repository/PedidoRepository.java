package com.negocio.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.negocio.entidades.Pedido;

import jakarta.persistence.LockModeType;

@Repository
public interface PedidoRepository extends JpaRepository<Pedido, UUID> {

    // Listar pedidos del más reciente al más antiguo
    List<Pedido> findAllByOrderByCreadoEnDesc();

    // Buscar pedidos por estado
    List<Pedido> findByEstado(String estado);

    // Buscar pedido por número
    Optional<Pedido> findByNumero(String numero);

    // Historial de pedidos de un cliente
    List<Pedido> findByCuentaClienteIdOrderByCreadoEnDesc(
            UUID cuentaClienteId);

    // Bloquear pedido durante cambios de estado
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Pedido p WHERE p.id = :id")
    Optional<Pedido> buscarParaModificar(@Param("id") UUID id);

}