// ==========================================
// API DEL CARRITO Y RESERVAS DE STOCK
// ==========================================

async function obtenerCarrito() {
    return await consultarAPI("/carrito");
}

// Reservar o actualizar cantidad
async function reservarProducto(productoId, cantidad) {

    const csrf = await obtenerCsrf();

    return await consultarAPI("/carrito/reservar", {
        method: "POST",
        headers: {
            "Content-Type": "application/json",
            [csrf.headerName]: csrf.token
        },
        body: JSON.stringify({
            productoId: Number(productoId),
            cantidad: Number(cantidad)
        })
    });
}

// Eliminar producto del carrito
async function eliminarProductoCarrito(productoId) {

    const csrf = await obtenerCsrf();

    return await consultarAPI(
        `/carrito/productos/${productoId}`, {
            method: "DELETE",
            headers: {
                [csrf.headerName]: csrf.token
            }
        }
    );
}

// Vaciar carrito y liberar reservas
async function vaciarCarrito() {

    const csrf = await obtenerCsrf();

    return await consultarAPI("/carrito", {
        method: "DELETE",
        headers: {
            [csrf.headerName]: csrf.token
        }
    });
}