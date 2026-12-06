function normalizarPedido(pedido) {
    return {
        ...pedido,
        cliente: pedido.nombreContacto,
        telefono: pedido.telefonoContacto,
        entrega: pedido.tipoEntrega === "DELIVERY" ? "Delivery" : "Recojo en tienda",
        direccion: pedido.direccionEntrega,
        pago: ({YAPE_QR: "Yape QR", TRANSFERENCIA: "Transferencia bancaria", MERCADO_PAGO: "Mercado Pago"})[pedido.metodoPago]
            || [...pagos, "Otro"].find(metodo => codigoPago(metodo) === pedido.metodoPago) || pedido.metodoPago,
        fecha: new Date(pedido.creadoEn).toLocaleString("es-PE", {timeZone: "America/Lima"}),
        total: Number(pedido.totalEstimado)
    };
}

function normalizarLineas(detalles) {
    return detalles.map(detalle => ({
        nombre: detalle.nombreProducto,
        cantidad: Number(detalle.cantidad),
        precio: Number(detalle.precioUnitario)
    }));
}

function codigoPago(metodo) {
    if (metodo === "Transferencia bancaria") return "TRANSFERENCIA";
    return metodo.toUpperCase().replaceAll(" ", "_");
}

function datosPedido(datos) {
    const delivery = datos.entrega === "Delivery";
    return {
        nombreContacto: datos.cliente.trim(),
        telefonoContacto: datos.telefono.trim(),
        tipoEntrega: delivery ? "DELIVERY" : "RECOJO",
        direccionEntrega: delivery ? datos.direccion.trim() : null,
        observaciones: datos.observaciones,
        metodoPago: codigoPago(datos.pago)
    };
}
