
// ==========================================
// API DE AUTENTICACION
// ==========================================

// Obtener token CSRF
async function obtenerCsrf() {

    return await consultarAPI("/auth/csrf");
}

// ==========================================
// INICIAR SESION ADMINISTRATIVA
// ==========================================

async function iniciarSesionAdmin(correo, password) {

    const csrf = await obtenerCsrf();

    return await consultarAPI("/auth/admin/login", {

        method: "POST",

        headers: {
            "Content-Type": "application/json",
            [csrf.headerName]: csrf.token
        },

        body: JSON.stringify({
            correo: correo,
            password: password
        })
    });
}

// ==========================================
// CONSULTAR SESION ADMINISTRATIVA
// ==========================================

async function consultarSesionAdmin() {

    return await consultarAPI("/auth/admin/me");
}

// ==========================================
// CERRAR SESION
// ==========================================

async function cerrarSesionAdmin() {

    const csrf = await obtenerCsrf();

    return await consultarAPI("/auth/logout", {

        method: "POST",

        headers: {
            [csrf.headerName]: csrf.token
        }
    });
}
