
const frontendLocal = location.protocol === "file:" || ["localhost", "127.0.0.1"].includes(location.hostname);
const API_URL = window.ROSITA_API_URL || (frontendLocal
    ? `${location.protocol === "file:" ? "http:" : location.protocol}//${location.hostname || "localhost"}:8080/api`
    : `${location.origin}/api`);

// ==========================================
// CLIENTE HTTP GENERAL
// ==========================================

async function consultarAPI(ruta, opciones = {}) {

    const respuesta = await fetch(`${API_URL}${ruta}`, {
        ...opciones,
        credentials: "include"
    });

    if (!respuesta.ok) {
        const detalle = await respuesta.json().catch(() => null);
        const error = new Error(detalle?.detail || detalle?.message || `Error HTTP: ${respuesta.status}`);
        error.status = respuesta.status;
        throw error;
    }

    // Procesar respuestas sin contenido
    const contenido = await respuesta.text();

    if (!contenido) {
        return null;
    }

    return JSON.parse(contenido);
}

async function modificarAPI(ruta, method, datos) {
    const csrf = await obtenerCsrf();
    return consultarAPI(ruta, {
        method,
        headers: {"Content-Type": "application/json", [csrf.headerName]: csrf.token},
        body: datos === undefined ? undefined : JSON.stringify(datos)
    });
}
