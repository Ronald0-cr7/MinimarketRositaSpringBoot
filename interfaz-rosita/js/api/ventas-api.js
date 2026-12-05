// ==========================================
// ADAPTAR VENTA DEL BACKEND
// ==========================================

function adaptarVenta(venta) {
    return {
        id: venta.id,
        pedidoId: venta.pedidoId,
        registradoPor: venta.registradoPor,
        origen: venta.origen,
        metodoPago: venta.metodoPago,
        tasaIgv: Number(venta.tasaIgv),
        totalProductos: Number(venta.totalProductos),
        subtotalSinIgv: Number(venta.subtotalSinIgv),
        igv: Number(venta.igv),
        costoDelivery: Number(venta.costoDelivery),
        total: Number(venta.total),
        creadoEn: venta.creadoEn
    };
}

// ==========================================
// ADAPTAR DETALLE DE VENTA
// ==========================================

function adaptarDetalleVenta(detalle) {
    return {
        id: detalle.id,
        productoId: detalle.producto?.id,
        nombreProducto: detalle.nombreProducto,
        cantidad: Number(detalle.cantidad),
        precioUnitario: Number(detalle.precioUnitario),
        subtotal: Number(detalle.subtotal)
    };
}

// ==========================================
// LISTAR VENTAS
// ==========================================

async function obtenerVentas() {

    const ventas = await consultarAPI("/ventas");

    return ventas.map(adaptarVenta);
}

// ==========================================
// BUSCAR VENTA POR ID
// ==========================================

async function obtenerVentaPorId(id) {

    const venta = await consultarAPI(
        `/ventas/${encodeURIComponent(id)}`
    );

    return adaptarVenta(venta);
}

// ==========================================
// OBTENER DETALLES DE UNA VENTA
// ==========================================

async function obtenerDetallesVenta(id) {

    const detalles = await consultarAPI(
        `/ventas/${encodeURIComponent(id)}/detalles`
    );

    return detalles.map(adaptarDetalleVenta);
}

// ==========================================
// PREPARAR DATOS DE VENTA
// ==========================================

function prepararDatosVenta(datos) {

    return {
        metodoPago: datos.metodoPago,

        detalles: datos.detalles.map(detalle => ({
            productoId: Number(detalle.productoId),
            cantidad: Number(detalle.cantidad)
        }))
    };
}

// ==========================================
// REGISTRAR VENTA
// ==========================================

async function registrarVenta(datos) {

    const csrf = await obtenerCsrf();

    const venta = await consultarAPI("/ventas", {

        method: "POST",

        headers: {
            "Content-Type": "application/json",
            "X-CSRF-TOKEN": csrf.token
        },

        body: JSON.stringify(
            prepararDatosVenta(datos)
        )
    });

    return adaptarVenta(venta);
}

// ==========================================
// ACTUALIZAR VENTA
// ==========================================

async function actualizarVenta(id, datos) {

    const csrf = await obtenerCsrf();

    const venta = await consultarAPI(
        `/ventas/${encodeURIComponent(id)}`,
        {
            method: "PUT",

            headers: {
                "Content-Type": "application/json",
                "X-CSRF-TOKEN": csrf.token
            },

            body: JSON.stringify(
                prepararDatosVenta(datos)
            )
        }
    );

    return adaptarVenta(venta);
}

// ==========================================
// ELIMINAR VENTA
// ==========================================

async function eliminarVenta(id) {

    const csrf = await obtenerCsrf();

    await consultarAPI(
        `/ventas/${encodeURIComponent(id)}`,
        {
            method: "DELETE",

            headers: {
                "X-CSRF-TOKEN": csrf.token
            }
        }
    );
}