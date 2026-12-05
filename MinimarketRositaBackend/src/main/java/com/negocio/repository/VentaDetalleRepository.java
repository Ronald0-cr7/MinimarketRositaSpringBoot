package com.negocio.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.negocio.entidades.VentaDetalle;

@Repository
public interface VentaDetalleRepository
        extends JpaRepository<VentaDetalle, Long> {

    //permite obtener todos los productos pertenecientes a una determinada venta.
	List<VentaDetalle> findByVenta_Id(UUID ventaId);
	
	 // ELIMINAR LOS DETALLES DE UNA VENTA
    void deleteByVenta_Id(UUID ventaId);
}