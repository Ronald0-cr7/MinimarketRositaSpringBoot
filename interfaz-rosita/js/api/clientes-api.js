// ==========================================
// API DE CLIENTES - SPRING BOOT
// ==========================================

// REGISTRAR CLIENTE

async function registrarCliente(datos) {

    const csrf = await obtenerCsrf();

    return await consultarAPI("/clientes/registro", {
        method: "POST",
        headers: {
            "Content-Type": "application/json",
            [csrf.headerName]: csrf.token
        },
        body: JSON.stringify(datos)
    });
}

// INICIAR SESION

async function iniciarSesionCliente(correo, password) {

    const csrf = await obtenerCsrf();

    return await consultarAPI("/clientes/login", {
        method: "POST",
        headers: {
            "Content-Type": "application/json",
            [csrf.headerName]: csrf.token
        },
        body: JSON.stringify({
            correo,
            password
        })
    });
}

// CONSULTAR CLIENTE AUTENTICADO

async function consultarSesionCliente() {

    return await consultarAPI("/clientes/me");
}

// CERRAR SESION

async function cerrarSesionCliente() {

    const csrf = await obtenerCsrf();

    return await consultarAPI("/auth/logout", {
        method: "POST",
        headers: {
            [csrf.headerName]: csrf.token
        }
    });
}

// CONSULTAR HISTORIAL DE PEDIDOS

async function obtenerPedidosCliente() {

    return await consultarAPI("/clientes/pedidos");
}

// CONSULTAR DETALLE DE PEDIDO

async function obtenerDetallePedidoCliente(pedidoId) {

    return await consultarAPI(
        `/clientes/pedidos/${pedidoId}/detalles`
    );
}