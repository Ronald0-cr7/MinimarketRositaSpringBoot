package com.negocio.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.negocio.dto.VentaRequest;
import com.negocio.dto.VentaDetalleRequest;

import com.negocio.entidades.Producto;
import com.negocio.entidades.Venta;
import com.negocio.entidades.VentaDetalle;
import com.negocio.entidades.MovimientoInventario;

import com.negocio.repository.ProductoRepository;
import com.negocio.repository.VentaRepository;
import com.negocio.repository.VentaDetalleRepository;
import com.negocio.repository.MovimientoInventarioRepository;

import jakarta.persistence.EntityManager;

@Service
public class VentaService {

    private final VentaRepository ventaRepository;
    private final VentaDetalleRepository detalleRepository;
    private final ProductoRepository productoRepository;
    private final MovimientoInventarioRepository movimientoRepository;
    private final EntityManager entityManager;

    // CONSTRUCTOR

    public VentaService(
            VentaRepository ventaRepository,
            VentaDetalleRepository detalleRepository,
            ProductoRepository productoRepository,
            MovimientoInventarioRepository movimientoRepository,
            EntityManager entityManager) {

        this.ventaRepository = ventaRepository;
        this.detalleRepository = detalleRepository;
        this.productoRepository = productoRepository;
        this.movimientoRepository = movimientoRepository;
        this.entityManager = entityManager;
    }

    // ==========================================
    // LISTAR VENTAS
    // ==========================================

    public List<Venta> listarVentas() {

        return ventaRepository
                .findAllByOrderByCreadoEnDesc();
    }

    // ==========================================
    // BUSCAR VENTA POR ID
    // ==========================================

    public Venta buscarVenta(UUID id) {

        return ventaRepository.findById(id)
                .orElseThrow(() ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Venta no encontrada"
                    )
                );
    }

    // ==========================================
    // LISTAR DETALLES DE UNA VENTA
    // ==========================================

    public List<VentaDetalle> listarDetalles(UUID ventaId) {

        buscarVenta(ventaId);

        return detalleRepository.findByVenta_Id(ventaId);
    }

    // ==========================================
    // REGISTRAR VENTA PRESENCIAL
    // ==========================================

    @Transactional
    public Venta registrarVenta(VentaRequest datos) {

        // 1. VALIDAR METODO DE PAGO

        if (datos.getMetodoPago() == null) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Seleccione un metodo de pago"
            );
        }

        String metodoPago = datos.getMetodoPago()
                .trim()
                .toUpperCase(Locale.ROOT);

        if (!Set.of(
                "EFECTIVO",
                "YAPE",
                "PLIN",
                "TARJETA",
                "OTRO"
            ).contains(metodoPago)) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Metodo de pago no valido"
            );
        }

        // 2. VALIDAR DETALLES

        if (datos.getDetalles() == null ||
            datos.getDetalles().isEmpty()) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Agregue al menos un producto"
            );
        }

        // 3. AGRUPAR PRODUCTOS REPETIDOS

        Map<Long, Integer> cantidades = new TreeMap<>();

        for (VentaDetalleRequest item : datos.getDetalles()) {

            if (item == null ||
                item.getProductoId() == null ||
                item.getCantidad() == null ||
                item.getCantidad() <= 0) {

                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Producto o cantidad no valida"
                );
            }

            try {

                cantidades.merge(
                    item.getProductoId(),
                    item.getCantidad(),
                    Math::addExact
                );

            } catch (ArithmeticException e) {

                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cantidad demasiado grande"
                );
            }
        }

        // 4. OBTENER IGV DE LA TIENDA

        BigDecimal tasaIgv =
                ventaRepository.obtenerTasaIgv();

        if (tasaIgv == null) {

            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "No existe configuracion de IGV"
            );
        }

        // 5. PREPARAR DETALLES Y MOVIMIENTOS

        BigDecimal totalProductos = BigDecimal.ZERO;

        List<VentaDetalle> detalles = new ArrayList<>();

        List<MovimientoInventario> movimientos =
                new ArrayList<>();

        // 6. RECORRER LOS PRODUCTOS

        for (Map.Entry<Long, Integer> item :
                cantidades.entrySet()) {

            Producto producto = productoRepository
                .buscarParaVenta(item.getKey())
                .orElseThrow(() ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Producto no encontrado"
                    )
                );

            int cantidad = item.getValue();

            // VALIDAR DISPONIBILIDAD

            if (!Boolean.TRUE.equals(producto.getActivo()) ||
                !Boolean.TRUE.equals(
                    producto.getCategoria().getActivo()
                )) {

                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Producto no disponible: "
                    + producto.getNombre()
                );
            }

            // CONSULTAR RESERVAS VIGENTES

            long reservado = productoRepository
                    .obtenerStockReservado(producto.getId());

            long disponible =
                    producto.getStock() - reservado;

            if (cantidad > disponible) {

                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Stock insuficiente para: "
                    + producto.getNombre()
                );
            }

            // CALCULAR SUBTOTAL DEL PRODUCTO

            BigDecimal subtotal = producto.getPrecio()
                    .multiply(BigDecimal.valueOf(cantidad));

            totalProductos =
                    totalProductos.add(subtotal);

            // PREPARAR DETALLE DE VENTA

            VentaDetalle detalle = new VentaDetalle();

            detalle.setProducto(producto);
            detalle.setNombreProducto(producto.getNombre());
            detalle.setCantidad(cantidad);
            detalle.setPrecioUnitario(producto.getPrecio());

            detalles.add(detalle);

            // DESCONTAR STOCK

            int stockFinal =
                    producto.getStock() - cantidad;

            producto.setStock(stockFinal);

            productoRepository.save(producto);

            // PREPARAR MOVIMIENTO DE INVENTARIO

            MovimientoInventario movimiento =
                    new MovimientoInventario();

            movimiento.setProducto(producto);
            movimiento.setTipo("Salida");
            movimiento.setDelta(-cantidad);
            movimiento.setStockFinal(stockFinal);
            movimiento.setMotivo("Venta presencial");

            movimientos.add(movimiento);
        }

        // 7. CALCULAR IGV

        BigDecimal factorIgv = BigDecimal.ONE.add(
                tasaIgv.movePointLeft(2)
        );

        BigDecimal subtotalSinIgv = totalProductos.divide(
                factorIgv,
                2,
                RoundingMode.HALF_UP
        );

        BigDecimal igv =
                totalProductos.subtract(subtotalSinIgv);

        // 8. REGISTRAR VENTA

        Venta venta = new Venta();

        venta.setOrigen("Presencial");
        venta.setMetodoPago(metodoPago);
        venta.setTasaIgv(tasaIgv);
        venta.setTotalProductos(totalProductos);
        venta.setSubtotalSinIgv(subtotalSinIgv);
        venta.setIgv(igv);
        venta.setCostoDelivery(BigDecimal.ZERO);

        ventaRepository.saveAndFlush(venta);

        // 9. REGISTRAR DETALLES

        for (VentaDetalle detalle : detalles) {

            detalle.setVenta(venta);
        }

        detalleRepository.saveAllAndFlush(detalles);

        // 10. REGISTRAR MOVIMIENTOS DE INVENTARIO

        for (MovimientoInventario movimiento : movimientos) {

            movimiento.setVenta(venta);
        }

        movimientoRepository.saveAllAndFlush(movimientos);

        // 11. RECUPERAR COLUMNAS CALCULADAS

        entityManager.refresh(venta);

        return venta;
    }
 // ==========================================
 // EDITAR VENTA PRESENCIAL
 // ==========================================

 @Transactional
 public Venta actualizarVenta(UUID id, VentaRequest datos) {

     Venta venta = buscarVentaModificable(id);

     String metodoPago = validarMetodoPago(datos);

     Map<Long, Integer> cantidadesNuevas =
             agruparCantidades(datos);

     List<VentaDetalle> detallesAnteriores =
             detalleRepository.findByVenta_Id(id);

     Map<Long, Integer> cantidadesAnteriores =
             new TreeMap<>();

     Map<Long, BigDecimal> preciosAnteriores =
             new TreeMap<>();

     Map<Long, String> nombresAnteriores =
             new TreeMap<>();

     for (VentaDetalle detalle : detallesAnteriores) {

         Long productoId = detalle.getProducto().getId();

         cantidadesAnteriores.merge(
                 productoId,
                 detalle.getCantidad(),
                 Math::addExact
         );

         preciosAnteriores.put(
                 productoId,
                 detalle.getPrecioUnitario()
         );

         nombresAnteriores.put(
                 productoId,
                 detalle.getNombreProducto()
         );
     }

     // AGRUPAR PRODUCTOS ANTERIORES Y NUEVOS

     Set<Long> productosIds = new java.util.TreeSet<>();

     productosIds.addAll(cantidadesAnteriores.keySet());
     productosIds.addAll(cantidadesNuevas.keySet());

     BigDecimal totalProductos = BigDecimal.ZERO;

     List<VentaDetalle> detallesNuevos =
             new ArrayList<>();

     List<MovimientoInventario> movimientos =
             new ArrayList<>();

     for (Long productoId : productosIds) {

         Producto producto = bloquearProducto(productoId);

         int cantidadAnterior =
                 cantidadesAnteriores.getOrDefault(productoId, 0);

         int cantidadNueva =
                 cantidadesNuevas.getOrDefault(productoId, 0);

         int diferencia = cantidadAnterior - cantidadNueva;

         // VALIDAR STOCK SI AUMENTA LA CANTIDAD

         if (diferencia < 0) {

             if (!Boolean.TRUE.equals(producto.getActivo()) ||
                 Boolean.TRUE.equals(producto.getEliminado()) ||
                 !Boolean.TRUE.equals(
                         producto.getCategoria().getActivo())) {

                 throw new ResponseStatusException(
                         HttpStatus.CONFLICT,
                         "Producto no disponible: "
                                 + producto.getNombre()
                 );
             }

             long reservado = productoRepository
                     .obtenerStockReservado(productoId);

             long disponible =
                     producto.getStock() - reservado;

             if (-(long) diferencia > disponible) {

                 throw new ResponseStatusException(
                         HttpStatus.CONFLICT,
                         "Stock insuficiente para: "
                                 + producto.getNombre()
                 );
             }
         }

         // AJUSTAR STOCK

         if (diferencia != 0) {

             int stockFinal = ajustarStock(
                     producto,
                     diferencia
             );

             MovimientoInventario movimiento =
                     crearMovimiento(
                             producto,
                             venta,
                             diferencia,
                             stockFinal,
                             "Edicion de venta: " + id
                     );

             movimientos.add(movimiento);
         }

         // PREPARAR NUEVO DETALLE

         if (cantidadNueva > 0) {

             BigDecimal precio = preciosAnteriores
                     .getOrDefault(
                             productoId,
                             producto.getPrecio()
                     );

             String nombre = nombresAnteriores
                     .getOrDefault(
                             productoId,
                             producto.getNombre()
                     );

             VentaDetalle detalle = new VentaDetalle();

             detalle.setVenta(venta);
             detalle.setProducto(producto);
             detalle.setNombreProducto(nombre);
             detalle.setCantidad(cantidadNueva);
             detalle.setPrecioUnitario(precio);

             detallesNuevos.add(detalle);

             totalProductos = totalProductos.add(
                     precio.multiply(
                             BigDecimal.valueOf(cantidadNueva)
                     )
             );
         }
     }

     // RECALCULAR IGV

     BigDecimal tasaIgv = venta.getTasaIgv();

     BigDecimal factorIgv = BigDecimal.ONE.add(
             tasaIgv.movePointLeft(2)
     );

     BigDecimal subtotalSinIgv = totalProductos.divide(
             factorIgv,
             2,
             RoundingMode.HALF_UP
     );

     BigDecimal igv =
             totalProductos.subtract(subtotalSinIgv);

     // ACTUALIZAR VENTA

     venta.setMetodoPago(metodoPago);
     venta.setTotalProductos(totalProductos);
     venta.setSubtotalSinIgv(subtotalSinIgv);
     venta.setIgv(igv);

     ventaRepository.saveAndFlush(venta);

     // REEMPLAZAR DETALLES ANTERIORES

     detalleRepository.deleteByVenta_Id(id);
     detalleRepository.flush();

     detalleRepository.saveAllAndFlush(detallesNuevos);

     // REGISTRAR AJUSTES DE INVENTARIO

     movimientoRepository.saveAllAndFlush(movimientos);

     entityManager.refresh(venta);

     return venta;
 }


 // ==========================================
 // ELIMINAR VENTA PRESENCIAL
 // ==========================================

 @Transactional
 public void eliminarVenta(UUID id) {

     Venta venta = buscarVentaModificable(id);

     List<VentaDetalle> detalles =
             detalleRepository.findByVenta_Id(id);

     if (detalles.isEmpty()) {

         throw new ResponseStatusException(
                 HttpStatus.CONFLICT,
                 "La venta no tiene detalles"
         );
     }

     Map<Long, Integer> cantidades = new TreeMap<>();

     for (VentaDetalle detalle : detalles) {

         cantidades.merge(
                 detalle.getProducto().getId(),
                 detalle.getCantidad(),
                 Math::addExact
         );
     }

     List<MovimientoInventario> movimientos =
             movimientoRepository.findByVenta_Id(id);

     // DEVOLVER STOCK

     for (Map.Entry<Long, Integer> item :
             cantidades.entrySet()) {

         Producto producto =
                 bloquearProducto(item.getKey());

         int cantidad = item.getValue();

         int stockFinal = ajustarStock(
                 producto,
                 cantidad
         );

         MovimientoInventario movimiento =
                 crearMovimiento(
                         producto,
                         null,
                         cantidad,
                         stockFinal,
                         "Devolucion por eliminacion de venta: " + id
                 );

         movimientos.add(movimiento);
     }

     // CONSERVAR MOVIMIENTOS Y DESVINCULAR VENTA

     for (MovimientoInventario movimiento : movimientos) {

         if (movimiento.getVenta() != null) {

             movimiento.setMotivo(
                     movimiento.getMotivo()
                     + " | Venta eliminada: " + id
             );

             movimiento.setVenta(null);
         }
     }

     movimientoRepository.saveAllAndFlush(movimientos);

     // ELIMINAR DETALLES

     detalleRepository.deleteByVenta_Id(id);
     detalleRepository.flush();

     // ELIMINAR VENTA

     ventaRepository.delete(venta);
     ventaRepository.flush();
 }


 // ==========================================
 // VALIDAR VENTA MODIFICABLE
 // ==========================================

 private Venta buscarVentaModificable(UUID id) {

     Venta venta = ventaRepository
             .buscarParaModificar(id)
             .orElseThrow(() ->
                     new ResponseStatusException(
                             HttpStatus.NOT_FOUND,
                             "Venta no encontrada"
                     )
             );

     if (!"Presencial".equals(venta.getOrigen()) ||
         venta.getPedidoId() != null ||
         "MERCADO_PAGO".equals(venta.getMetodoPago())) {

         throw new ResponseStatusException(
                 HttpStatus.CONFLICT,
                 "Esta venta no se puede modificar directamente"
         );
     }

     return venta;
 }


 // ==========================================
 // VALIDAR METODO DE PAGO
 // ==========================================

 private String validarMetodoPago(VentaRequest datos) {

     if (datos == null || datos.getMetodoPago() == null) {

         throw new ResponseStatusException(
                 HttpStatus.BAD_REQUEST,
                 "Seleccione un metodo de pago"
         );
     }

     String metodoPago = datos.getMetodoPago()
             .trim()
             .toUpperCase(Locale.ROOT);

     if (!Set.of(
             "EFECTIVO",
             "YAPE",
             "PLIN",
             "TARJETA",
             "OTRO"
     ).contains(metodoPago)) {

         throw new ResponseStatusException(
                 HttpStatus.BAD_REQUEST,
                 "Metodo de pago no valido"
         );
     }

     return metodoPago;
 }


 // ==========================================
 // AGRUPAR CANTIDADES
 // ==========================================

 private Map<Long, Integer> agruparCantidades(
         VentaRequest datos) {

     if (datos == null ||
         datos.getDetalles() == null ||
         datos.getDetalles().isEmpty()) {

         throw new ResponseStatusException(
                 HttpStatus.BAD_REQUEST,
                 "Agregue al menos un producto"
         );
     }

     Map<Long, Integer> cantidades = new TreeMap<>();

     for (VentaDetalleRequest item : datos.getDetalles()) {

         if (item == null ||
             item.getProductoId() == null ||
             item.getCantidad() == null ||
             item.getCantidad() <= 0) {

             throw new ResponseStatusException(
                     HttpStatus.BAD_REQUEST,
                     "Producto o cantidad no valida"
             );
         }

         try {

             cantidades.merge(
                     item.getProductoId(),
                     item.getCantidad(),
                     Math::addExact
             );

         } catch (ArithmeticException e) {

             throw new ResponseStatusException(
                     HttpStatus.BAD_REQUEST,
                     "Cantidad demasiado grande"
             );
         }
     }

     return cantidades;
 }


 // ==========================================
 // BLOQUEAR PRODUCTO
 // ==========================================

 private Producto bloquearProducto(Long id) {

     Producto producto = entityManager.find(
             Producto.class,
             id,
             jakarta.persistence.LockModeType.PESSIMISTIC_WRITE
     );

     if (producto == null) {

         throw new ResponseStatusException(
                 HttpStatus.NOT_FOUND,
                 "Producto no encontrado"
         );
     }

     entityManager.refresh(
             producto,
             jakarta.persistence.LockModeType.PESSIMISTIC_WRITE
     );

     return producto;
 }


 // ==========================================
 // AJUSTAR STOCK
 // ==========================================

 private int ajustarStock(
         Producto producto,
         int diferencia) {

     long stockFinal =
             (long) producto.getStock() + diferencia;

     if (stockFinal < 0 ||
         stockFinal > Integer.MAX_VALUE) {

         throw new ResponseStatusException(
                 HttpStatus.CONFLICT,
                 "Stock final no valido"
         );
     }

     producto.setStock((int) stockFinal);

     productoRepository.save(producto);

     return (int) stockFinal;
 }


 // ==========================================
 // CREAR MOVIMIENTO DE INVENTARIO
 // ==========================================

 private MovimientoInventario crearMovimiento(
         Producto producto,
         Venta venta,
         int diferencia,
         int stockFinal,
         String motivo) {

     MovimientoInventario movimiento =
             new MovimientoInventario();

     movimiento.setProducto(producto);
     movimiento.setVenta(venta);
     movimiento.setTipo("Ajuste");
     movimiento.setDelta(diferencia);
     movimiento.setStockFinal(stockFinal);
     movimiento.setMotivo(motivo);

     return movimiento;
 }
}