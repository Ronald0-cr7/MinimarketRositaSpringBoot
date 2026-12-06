package com.negocio.service;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import com.negocio.entidades.ReservaStock;
import com.negocio.repository.ReservaStockRepository;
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
import com.negocio.dto.PedidoRequest;
import com.negocio.dto.PedidoDetalleRequest;
import com.negocio.entidades.Pedido;
import com.negocio.entidades.PedidoDetalle;
import com.negocio.entidades.Producto;
import com.negocio.entidades.MovimientoInventario;
import com.negocio.repository.PedidoRepository;
import com.negocio.repository.PedidoDetalleRepository;
import com.negocio.repository.ProductoRepository;
import com.negocio.repository.VentaRepository;
import com.negocio.repository.MovimientoInventarioRepository;
import jakarta.persistence.EntityManager;
@Service
public class PedidoService {
    private final PedidoRepository pedidoRepository;
    private final PedidoDetalleRepository detalleRepository;
    private final ProductoRepository productoRepository;
    private final MovimientoInventarioRepository movimientoRepository;
    private final VentaRepository ventaRepository;
    private final EntityManager entityManager;
    private final ReservaStockRepository reservaRepository;
    private final PagoService pagos;
    private final PagoManualService pagosManuales;
    public PedidoService(
            PedidoRepository pedidoRepository,
            PedidoDetalleRepository detalleRepository,
            ProductoRepository productoRepository,
            MovimientoInventarioRepository movimientoRepository,
            VentaRepository ventaRepository,
            EntityManager entityManager, ReservaStockRepository reservaRepository, PagoService pagos,
            PagoManualService pagosManuales) {
        this.pedidoRepository = pedidoRepository;
        this.detalleRepository = detalleRepository;
        this.productoRepository = productoRepository;
        this.movimientoRepository = movimientoRepository;
        this.ventaRepository = ventaRepository;
        this.entityManager = entityManager;
        this.reservaRepository = reservaRepository;
        this.pagos = pagos;
        this.pagosManuales = pagosManuales;
    }
    // LISTAR PEDIDOS
    public List<Pedido> listarPedidos() {
        return pedidoRepository.findAllByOrderByCreadoEnDesc();
    }
    // BUSCAR PEDIDO
    public Pedido buscarPedido(UUID id) {
        return pedidoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Pedido no encontrado"));
    }
    // LISTAR DETALLES
    public List<PedidoDetalle> listarDetalles(UUID pedidoId) {
        buscarPedido(pedidoId);
        return detalleRepository.findByPedido_Id(pedidoId);
    }
    // REGISTRAR PEDIDO MANUAL
    @Transactional
    public Pedido registrarPedido(PedidoRequest datos) {
        return registrar(datos, null, null);
    }

    @Transactional
    public Pedido registrarDesdeCarrito(PedidoRequest datos, UUID carritoId, UUID cuentaClienteId) {
        if (datos == null || carritoId == null || datos.getCarritoId() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Carrito inválido");
        }
        List<ReservaStock> reservas = reservaRepository.findByCarritoId(carritoId);
        if (reservas.isEmpty()) throw conflicto("Carrito vacío o vencido");
        List<PedidoDetalleRequest> items = new ArrayList<>();
        for (ReservaStock reserva : reservas) {
            if (!reserva.getExpiraEn().isAfter(OffsetDateTime.now())) {
                throw conflicto("Carrito vencido");
            }
            PedidoDetalleRequest item = new PedidoDetalleRequest();
            item.setProductoId(reserva.getProducto().getId());
            item.setCantidad(reserva.getCantidad());
            items.add(item);
        }
        datos.setDetalles(items);
        return registrar(datos, carritoId, cuentaClienteId);
    }

    private Pedido registrar(PedidoRequest datos, UUID carritoId, UUID cuentaClienteId) {
        validarDatos(datos);
        Map<Long, Integer> cantidades = new TreeMap<>();
        for (PedidoDetalleRequest item : datos.getDetalles()) {
            if (item == null ||
                item.getProductoId() == null ||
                item.getProductoId() <= 0 ||
                item.getCantidad() == null ||
                item.getCantidad() <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Producto o cantidad inválida");
            }
            try {
                cantidades.merge(
                        item.getProductoId(),
                        item.getCantidad(),
                        Math::addExact);
            } catch (ArithmeticException e) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Cantidad demasiado elevada");
            }
        }
        String tipoEntrega = datos.getTipoEntrega()
                .trim().toUpperCase(Locale.ROOT);
        String metodoPago = datos.getMetodoPago()
                .trim().toUpperCase(Locale.ROOT);
        boolean pagoManual = PagoManualService.esManual(metodoPago);
        if (carritoId != null && !"EFECTIVO".equals(metodoPago) && !pagoManual) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Medio de pago no disponible en la tienda");
        }
        if (pagoManual && carritoId == null) throw conflicto("Registra este pedido desde el carrito del comprador");
        BigDecimal costoDelivery = BigDecimal.ZERO;
        // CONSULTAR COSTO REAL DE DELIVERY
        if ("DELIVERY".equals(tipoEntrega)) {
            costoDelivery = (BigDecimal) entityManager
                    .createNativeQuery("""
                        SELECT costo_delivery
                        FROM public.tienda
                        WHERE id = 1
                        """)
                    .getSingleResult();
        }
        Pedido pedido = new Pedido();
        pedido.setCuentaClienteId(cuentaClienteId);
        pedido.setNombreContacto(
                datos.getNombreContacto().trim());
        pedido.setTelefonoContacto(
                datos.getTelefonoContacto().trim());
        pedido.setTipoEntrega(tipoEntrega);
        pedido.setMetodoPago(metodoPago);
        pedido.setObservaciones(datos.getObservaciones());
        // El pedido pendiente descuenta stock al registrarse.
        pedido.setEstado("Pendiente");
        pedido.setCostoDelivery(costoDelivery);
        if ("DELIVERY".equals(tipoEntrega)) {
            pedido.setDireccionEntrega(
                    datos.getDireccionEntrega().trim());
            pedido.setLatitud(datos.getLatitud());
            pedido.setLongitud(datos.getLongitud());
        }
        List<PedidoDetalle> detalles = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        // VALIDAR PRODUCTOS Y DESCONTAR STOCK
        for (Map.Entry<Long, Integer> entrada :
                cantidades.entrySet()) {
            Long productoId = entrada.getKey();
            Integer cantidad = entrada.getValue();
            Producto producto = productoRepository
                    .buscarParaVenta(productoId)
                    .orElseThrow(() ->
                            new ResponseStatusException(
                                    HttpStatus.NOT_FOUND,
                                    "Producto no encontrado"));
            if (!Boolean.TRUE.equals(producto.getActivo()) ||
                Boolean.TRUE.equals(producto.getEliminado()) ||
                !Boolean.TRUE.equals(
                        producto.getCategoria().getActivo())) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Producto no disponible");
            }
            // RESPETAR RESERVAS ACTIVAS DEL CARRITO
            if (carritoId != null) {
                ReservaStock reserva = reservaRepository
                        .findByCarritoIdAndProducto_Id(carritoId, productoId)
                        .orElseThrow(() -> conflicto("Reserva inexistente"));
                entityManager.refresh(reserva, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
                if (!reserva.getExpiraEn().isAfter(OffsetDateTime.now()) ||
                    !cantidad.equals(reserva.getCantidad())) {
                    throw conflicto("Reserva vencida o modificada");
                }
            }
            Long reservado = carritoId == null
                    ? productoRepository.obtenerStockReservado(productoId)
                    : reservaRepository.obtenerReservadoPorOtrosCarritos(productoId, carritoId);
            long stockDisponible =
                    producto.getStock() -
                    (reservado == null ? 0L : reservado);
            if (cantidad > stockDisponible) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Stock insuficiente para "
                        + producto.getNombre());
            }
            BigDecimal precio = producto.getPrecio();
            if (precio == null ||
                precio.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Precio de producto inválido");
            }
            BigDecimal importe = precio.multiply(
                    BigDecimal.valueOf(cantidad));
            subtotal = subtotal.add(importe);
            // CREAR DETALLE DEL PEDIDO
            PedidoDetalle detalle = new PedidoDetalle();
            detalle.setPedido(pedido);
            detalle.setProducto(producto);
            detalle.setNombreProducto(
                    producto.getNombre());
            detalle.setCantidad(cantidad);
            detalle.setPrecioUnitario(precio);
            detalles.add(detalle);
            producto.setStock(producto.getStock() - cantidad);
            productoRepository.save(producto);
        }
        if (pagoManual && subtotal.add(costoDelivery).stripTrailingZeros().scale() > 2) {
            throw conflicto("Hay un precio que no puede cobrarse en céntimos. Comunícate con la tienda.");
        }
        pedido.setSubtotal(
                subtotal);
        // GUARDAR PEDIDO
        pedidoRepository.saveAndFlush(pedido);
        // GUARDAR DETALLES
        detalleRepository.saveAllAndFlush(detalles);
        List<MovimientoInventario> movimientos = new ArrayList<>();
        for (PedidoDetalle detalle : detalles) {
            MovimientoInventario movimiento = new MovimientoInventario();
            movimiento.setProducto(detalle.getProducto());
            movimiento.setTipo("Salida");
            movimiento.setDelta(-detalle.getCantidad());
            movimiento.setStockFinal(detalle.getProducto().getStock());
            movimiento.setMotivo("Pedido pendiente: " + pedido.getId());
            movimientos.add(movimiento);
        }
        movimientoRepository.saveAllAndFlush(movimientos);
        // RECUPERAR CAMPOS GENERADOS POR POSTGRESQL
        if (carritoId != null) {
            reservaRepository.deleteByCarritoId(carritoId);
            reservaRepository.flush();
        }
        entityManager.refresh(pedido);
        if (pagoManual) {
            pagosManuales.guardarDestinos(pedido.getId(), metodoPago);
        }
        return pedido;
    }
    // Bloquear el pedido durante cualquier transición de estado.
    private Pedido bloquearPedido(UUID id) {
        return pedidoRepository.buscarParaModificar(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Pedido no encontrado"));
    }

    private ResponseStatusException conflicto(String mensaje) {
        return new ResponseStatusException(HttpStatus.CONFLICT, mensaje);
    }

    // Verificar que el descuento original coincide con todos los detalles.
    private List<MovimientoInventario> verificarSalidas(Pedido pedido) {
        UUID id = pedido.getId();

        if (ventaRepository.existsByPedidoId(id)) {
            throw conflicto("El pedido ya tiene una venta");
        }
        if (!movimientoRepository.findByMotivoAndTipo(
                "Pedido cancelado: " + id, "Entrada").isEmpty()) {
            throw conflicto("El stock ya fue devuelto");
        }
        List<MovimientoInventario> salidas = movimientoRepository
                .findByMotivoAndTipo("Pedido pendiente: " + id, "Salida");
        Map<Long, Integer> descontado = new TreeMap<>();
        for (MovimientoInventario salida : salidas) {
            if (salida.getDelta() >= 0 || salida.getVenta() != null) {
                throw conflicto("Movimiento de inventario inválido");
            }
            descontado.merge(salida.getProducto().getId(),
                    Math.negateExact(salida.getDelta()), Math::addExact);
        }
        Map<Long, Integer> esperado = new TreeMap<>();
        for (PedidoDetalle detalle : detalleRepository.findByPedido_Id(id)) {
            esperado.merge(detalle.getProducto().getId(),
                    detalle.getCantidad(), Math::addExact);
        }
        if (esperado.isEmpty() || !esperado.equals(descontado)) {
            throw conflicto("No existe un descuento de stock verificable");
        }
        return salidas;
    }

    @Transactional
    public Pedido confirmarPedido(UUID id) {
        Pedido pedido = bloquearPedido(id);
        if (!"Pendiente".equals(pedido.getEstado())) {
            throw conflicto("Solo se pueden confirmar pedidos pendientes");
        }
        verificarPago(pedido);
        verificarSalidas(pedido);
        pedido.setEstado("Confirmado");
        return pedidoRepository.saveAndFlush(pedido);
    }

    @Transactional
    public Pedido cancelarConDevolucionManual(UUID pago, Long admin, BigDecimal monto, String operacion) {
        UUID id = pagosManuales.registrarDevolucion(pago, admin, monto, operacion);
        return cancelarPedido(id);
    }

    @Transactional
    public Pedido cancelarPedido(UUID id) {
        Pedido pedido = bloquearPedido(id);
        if (!"Pendiente".equals(pedido.getEstado()) &&
                !"Confirmado".equals(pedido.getEstado())) {
            throw conflicto("El pedido no puede ser cancelado");
        }
        if (PagoManualService.esManual(pedido.getMetodoPago())) pagosManuales.verificarCancelacion(id);
        Map<Long, Integer> cantidades = new TreeMap<>();
        for (MovimientoInventario salida : verificarSalidas(pedido)) {
            cantidades.merge(salida.getProducto().getId(),
                    Math.negateExact(salida.getDelta()), Math::addExact);
        }
        for (Map.Entry<Long, Integer> entrada : cantidades.entrySet()) {
            Producto producto = productoRepository.buscarParaVenta(entrada.getKey())
                    .orElseThrow(() -> conflicto("Producto no disponible para devolución"));
            int cantidad = entrada.getValue();
            producto.setStock(Math.addExact(producto.getStock(), cantidad));
            productoRepository.save(producto);
            MovimientoInventario movimiento = new MovimientoInventario();
            movimiento.setProducto(producto);
            movimiento.setTipo("Entrada");
            movimiento.setDelta(cantidad);
            movimiento.setStockFinal(producto.getStock());
            movimiento.setMotivo("Pedido cancelado: " + id);
            movimientoRepository.save(movimiento);
        }
        if ("MERCADO_PAGO".equals(pedido.getMetodoPago())) pagos.cerrarParaCancelarPedido(id);
        pedido.setEstado("Cancelado");
        return pedidoRepository.saveAndFlush(pedido);
    }

    @Transactional
    public Pedido atenderPedido(UUID id) {

        Pedido pedido = bloquearPedido(id);

        if (!"Confirmado".equals(pedido.getEstado())) {
            throw conflicto("El pedido debe estar confirmado");
        }

        verificarPago(pedido);
        verificarSalidas(pedido);

        pedido.setEstado("Atendido");

        return pedidoRepository.saveAndFlush(pedido);
    }

    private void verificarPago(Pedido pedido) {
        if (PagoManualService.esManual(pedido.getMetodoPago())) {
            pagosManuales.exigirAprobado(pedido.getId(), pedido.getMetodoPago(), pedido.getTotalEstimado());
            return;
        }
        if (!"MERCADO_PAGO".equals(pedido.getMetodoPago())) return;
        long aprobados = ((Number) entityManager.createNativeQuery("SELECT count(*) FROM public.pagos WHERE pedido_id=:id AND estado='Aprobado' AND ambiente='Produccion' AND mp_status='processed' AND mp_status_detail='accredited' AND moneda='PEN' AND monto=:monto")
            .setParameter("id", pedido.getId()).setParameter("monto", pedido.getTotalEstimado()).getSingleResult()).longValue();
        if (aprobados != 1) throw conflicto("Se requiere un pago real aprobado");
    }
    // VALIDAR DATOS DEL PEDIDO
    private void validarDatos(PedidoRequest datos) {
        if (datos == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datos del pedido obligatorios");
        }
        if (datos.getNombreContacto() == null ||
            datos.getNombreContacto().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Nombre del cliente obligatorio");
        }
        if (datos.getTelefonoContacto() == null ||
            !datos.getTelefonoContacto().trim()
                    .matches("[0-9]{9}")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Teléfono inválido");
        }
        if (datos.getTipoEntrega() == null ||
            !Set.of("RECOJO", "DELIVERY").contains(
                    datos.getTipoEntrega().trim()
                            .toUpperCase(Locale.ROOT))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Tipo de entrega inválido");
        }
        if ("DELIVERY".equalsIgnoreCase(
                datos.getTipoEntrega().trim())) {
            if (datos.getDireccionEntrega() == null ||
                datos.getDireccionEntrega().isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Dirección de entrega obligatoria");
            }
        }
        BigDecimal latitud = datos.getLatitud();
        BigDecimal longitud = datos.getLongitud();
        if ((latitud == null) != (longitud == null)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Coordenadas incompletas");
        }
        if (latitud != null &&
            (latitud.abs().compareTo(
                    BigDecimal.valueOf(90)) > 0 ||
             longitud.abs().compareTo(
                    BigDecimal.valueOf(180)) > 0)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Coordenadas inválidas");
        }
        if (datos.getMetodoPago() == null ||
            !Set.of(
                    "EFECTIVO",
                    "YAPE",
                    "PLIN",
                    "TARJETA",
                    "OTRO", "YAPE_QR", "TRANSFERENCIA"
            ).contains(datos.getMetodoPago().trim()
                    .toUpperCase(Locale.ROOT))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Método de pago inválido");
        }
        if (datos.getDetalles() == null ||
            datos.getDetalles().isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El pedido debe contener productos");
        }
        if (datos.getCarritoId() != null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "No se admite un identificador de carrito enviado por el cliente");
        }
    }
}
