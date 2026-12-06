const metodosPagoManual = {"YAPE_QR": "Yape QR", "TRANSFERENCIA": "Transferencia bancaria"};

function consultarMetodosPagoManuales() {
    return consultarAPI("/pagos-manuales/metodos");
}

function consultarPagoManual(pedidoId) {
    return consultarAPI(`/pagos-manuales/${encodeURIComponent(pedidoId)}`);
}

async function enviarFormularioPago(ruta, datos) {
    const csrf = await obtenerCsrf();
    return consultarAPI(ruta, {
        method: "POST",
        headers: {[csrf.headerName]: csrf.token},
        body: datos
    });
}

function validarImagenPago(archivo) {
    if (!archivo?.size || archivo.size > 2 * 1024 * 1024
        || !["image/png", "image/jpeg"].includes(archivo.type)) {
        throw new Error("Adjunta una imagen JPG o PNG de hasta 2 MB.");
    }
}

function consultarPago(pedidoId) {
    return consultarAPI(`/pagos/${encodeURIComponent(pedidoId)}`);
}

function consultarPedidoParaPago(pedidoId) {
    return consultarAPI(`/pagos/${encodeURIComponent(pedidoId)}/pedido`);
}
