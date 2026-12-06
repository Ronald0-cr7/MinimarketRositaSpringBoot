// ==========================================
// VERIFICAR SESION ADMINISTRATIVA
// ==========================================

let correoAdminActual = "";

async function verificarSesionAdmin() {

    try {

        const sesion = await consultarSesionAdmin();

        if (sesion.exitoso && sesion.rol === "ADMIN") {
            correoAdminActual = sesion.correo;
            return true;
        }

    } catch (error) {

        console.error("Error al verificar sesión:", error);
    }

    location.replace("login.html");

    return false;
}

// ==========================================
// CERRAR SESION ADMINISTRATIVA
// ==========================================

async function salirAdministracion() {

    try {

        await cerrarSesionAdmin();

        location.replace("login.html");

    } catch (error) {

        console.error("Error al cerrar sesión:", error);

        avisar("No se pudo cerrar la sesión. Intenta nuevamente.");
    }
}

// ==========================================
// CONFIGURAR CIERRE DE SESION
// ==========================================

function configurarCierreSesion() {

    const boton = document.querySelector("[data-logout]");

    if (!boton) {
        return;
    }

    boton.onclick = async evento => {

        evento.preventDefault();

        await salirAdministracion();
    };
}

// ==========================================
// CARGAR ARCHIVOS JAVASCRIPT
// ==========================================

function cargarScript(ruta) {

    return new Promise((resolver, rechazar) => {

        const script = document.createElement("script");

        script.src = ruta;

        script.onload = resolver;

        script.onerror = () => {
            rechazar(new Error("No se pudo cargar: " + ruta));
        };

        document.body.appendChild(script);
    });
}

// ==========================================
// INICIALIZAR ADMINISTRACION
// ==========================================

// ==========================================
// INICIALIZAR ADMINISTRACION
// ==========================================

async function iniciarAdministracion() {

    if (!await verificarSesionAdmin()) return;
    document.body.hidden = false;
    configurarCierreSesion();

    const contenido = document.querySelector("#contenido");
    const vista = contenido.dataset.vista;
    try {
        const cargas = [];
        if (["panel", "productos", "agregar-producto", "editar-producto", "agregar-pedido", "form-pedido", "agregar-venta", "editar-venta"].includes(vista)) {
            cargas.push(cargarInventarioReal());
        }
        if (["panel", "ventas", "dashboard-ventas", "reportes"].includes(vista)) cargas.push(cargarVentasReales());
        if (["panel", "pedidos", "dashboard-pedidos", "reportes"].includes(vista)) cargas.push(cargarPedidosAdmin());
        if (vista === "tienda") {
            cargas.push(cargarTienda().catch(error => {
                if (error.status !== 404) throw error;
            }));
        }
        if (["agregar-pedido", "form-pedido"].includes(vista)) cargas.push(cargarTienda());
        if (vista === "usuarios") cargas.push(cargarUsuariosAdmin());
        if ((await Promise.all(cargas)).includes(false)) throw new Error("No se pudieron cargar los datos.");
        await cargarScript("../../js/administracion.js");
        if (vista === "pagos-manuales") {
            await cargarScript("../../js/pagos-manuales-admin.js");
            return;
        }
        await cargarScript("../../js/formularios.js");
        await cargarScript("../../js/indicadores.js");
    } catch (error) {
        console.error(error);
        contenido.textContent = vista === "usuarios"
            ? "No se pudieron cargar las cuentas. " + error.message
            : "No se pudo cargar la información. Actualiza la página.";
    }
}

async function cargarUsuariosAdmin() {
    const usuarios = await consultarAPI("/usuarios");
    datosAPI.usuarios = usuarios.map(usuario => ({...usuario, estado: usuario.activo ? "Activo" : "Inactivo"}));
}

document.addEventListener("DOMContentLoaded", iniciarAdministracion);
