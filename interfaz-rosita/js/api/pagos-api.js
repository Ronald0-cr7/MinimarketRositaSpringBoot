function iniciarPago(pedidoId) {
    return modificarAPI(`/pagos/${encodeURIComponent(pedidoId)}`, "POST");
}

function consultarPago(pedidoId) {
    return consultarAPI(`/pagos/${encodeURIComponent(pedidoId)}`);
}

function consultarPedidoParaPago(pedidoId) {
    return consultarAPI(`/pagos/${encodeURIComponent(pedidoId)}/pedido`);
}
