package com.negocio.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.negocio.entidades.Producto;

import jakarta.persistence.LockModeType;

@Repository
public interface ProductoRepository
        extends JpaRepository<Producto, Long> {

    // LISTAR PRODUCTOS ADMINISTRATIVOS

    List<Producto> findByEliminadoFalse();

    // CATALOGO PUBLICO

    interface Disponibilidad {
        Long getId();
        Long getDisponible();
    }

    @Query("""
        select p.id as id, p.stock - coalesce(sum(r.cantidad), 0L) as disponible
        from Producto p
        left join ReservaStock r on r.producto = p and r.expiraEn > CURRENT_TIMESTAMP
        where p.activo = true and p.eliminado = false and p.categoria.activo = true
        group by p.id, p.stock
        """)
    List<Disponibilidad> disponibilidadCatalogo();

    List<Producto>
        findByActivoTrueAndEliminadoFalseAndCategoria_ActivoTrue();

    // FILTRAR POR CATEGORIA

    List<Producto>
        findByCategoria_IdAndActivoTrueAndEliminadoFalseAndCategoria_ActivoTrue(
            Long categoriaId
        );

    // BUSCAR POR NOMBRE

    List<Producto>
        findByNombreContainingIgnoreCaseAndActivoTrueAndEliminadoFalseAndCategoria_ActivoTrue(
            String nombre
        );

    // BUSCAR PRODUCTO POR ID

    Optional<Producto> findByIdAndEliminadoFalse(Long id);

    // VALIDAR PRODUCTOS DUPLICADOS

    boolean existsByNombreIgnoreCaseAndCategoria_IdAndEliminadoFalse(
        String nombre,
        Long categoriaId
    );

    boolean existsByNombreIgnoreCaseAndCategoria_IdAndEliminadoFalseAndIdNot(
        String nombre,
        Long categoriaId,
        Long id
    );

    // BUSCAR Y BLOQUEAR PRODUCTO DURANTE UNA VENTA

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT p FROM Producto p
        WHERE p.id = :id
        AND p.eliminado = false
        """)
    Optional<Producto> buscarParaVenta(
        @Param("id") Long id
    );

    // CONSULTAR STOCK RESERVADO

    @Query(value = """
        SELECT COALESCE(SUM(cantidad), 0)
        FROM public.reservas_stock
        WHERE producto_id = :id
        AND expira_en > CURRENT_TIMESTAMP
        """, nativeQuery = true)
    Long obtenerStockReservado(
        @Param("id") Long id
    );
}
