
// Listar categorias activas para la tienda virtual
async function obtenerCategorias() {
    const datos = await consultarAPI("/categorias/activas");

    return datos.map(categoria => categoria.nombre);
}

// Listar todas las categorias para administracion
async function obtenerCategoriasAdmin() {
    return await consultarAPI("/categorias");
}

// Buscar categoria por ID
async function obtenerCategoriaPorId(id) {
    return await consultarAPI(`/categorias/${id}`);
}

// Registrar categoria
async function registrarCategoria(datos) {

    const csrf = await obtenerCsrf();

    return await consultarAPI("/categorias", {
        method: "POST",
        headers: {
            "Content-Type": "application/json",
            [csrf.headerName]: csrf.token
        },
        body: JSON.stringify(datos)
    });
}

// Actualizar categoria
async function actualizarCategoria(id, datos) {

    const csrf = await obtenerCsrf();

    return await consultarAPI(`/categorias/${id}`, {
        method: "PUT",
        headers: {
            "Content-Type": "application/json",
            [csrf.headerName]: csrf.token
        },
        body: JSON.stringify(datos)
    });
}

// Activar o desactivar categoria
async function cambiarEstadoCategoria(id, activo) {

    const csrf = await obtenerCsrf();

    return await consultarAPI(
        `/categorias/${id}/estado?activo=${activo}`,
        {
            method: "PATCH",
            headers: {
                [csrf.headerName]: csrf.token
            }
        }
    );
}
