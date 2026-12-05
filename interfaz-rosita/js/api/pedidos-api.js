function normalizarPedido(pedido) {
    return {
        ...pedido,
        cliente: pedido.nombreContacto,
        telefono: pedido.telefonoContacto,
        entrega: pedido.tipoEntrega === "DELIVERY" ? "Delivery" : "Recojo en tienda",
        direccion: pedido.direccionEntrega,
        pago: [...pagos, "Mercado Pago", "Otro"].find(metodo => codigoPago(metodo) === pedido.metodoPago) || pedido.metodoPago,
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
