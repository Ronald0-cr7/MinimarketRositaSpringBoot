// ADAPTAR PRODUCTO DEL BACKEND AL FRONTEND

function adaptarProducto(producto) {
    return {
        id: producto.id,
        nombre: producto.nombre,
        categoriaId: producto.categoria.id,
        categoria: producto.categoria.nombre,
        categoriaActiva: producto.categoria.activo,
        descripcion: producto.descripcion || "",
        precio: Number(producto.precio),
        stock: producto.stock,
        minimo: producto.minimo,
        imagen: resolverImagen(producto.imagen),
        imagenOriginal: producto.imagen,
        vencimiento: producto.vencimiento || "",
        activo: producto.activo,
        eliminado: producto.eliminado,
        visible: producto.activo && !producto.eliminado,
        icono: "🛍️"
    };
}


// LISTAR PRODUCTOS DEL CATALOGO PUBLICO

async function obtenerProductos() {
    const datos = await consultarAPI("/productos/catalogo");
    return datos.map(adaptarProducto);
}


// LISTAR PRODUCTOS DEL INVENTARIO ADMINISTRATIVO

async function obtenerProductosAdmin() {
    const datos = await consultarAPI("/productos");
    return datos.map(adaptarProducto);
}


// FILTRAR PRODUCTOS POR CATEGORIA

async function obtenerProductosPorCategoria(id) {
    const datos = await consultarAPI(`/productos/categoria/${id}`);
    return datos.map(adaptarProducto);
}


// BUSCAR PRODUCTOS POR NOMBRE

async function buscarProductos(nombre) {
    const datos = await consultarAPI(
        `/productos/buscar?nombre=${encodeURIComponent(nombre)}`
    );

    return datos.map(adaptarProducto);
}


// CONSULTAR PRODUCTO POR ID

async function obtenerProductoPorId(id) {
    const producto = await consultarAPI(`/productos/${id}`);
    return adaptarProducto(producto);
}


// REGISTRAR PRODUCTO

async function registrarProducto(datos) {

    const csrf = await obtenerCsrf();

    return await consultarAPI("/productos", {
        method: "POST",
        headers: {
            "Content-Type": "application/json",
            [csrf.headerName]: csrf.token
        },
        body: JSON.stringify(datos)
    });
}


// ACTUALIZAR PRODUCTO

async function actualizarProducto(id, datos) {

    const csrf = await obtenerCsrf();

    return await consultarAPI(`/productos/${id}`, {
        method: "PUT",
        headers: {
            "Content-Type": "application/json",
            [csrf.headerName]: csrf.token
        },
        body: JSON.stringify(datos)
    });
}


// ACTIVAR O DESACTIVAR PRODUCTO

async function cambiarEstadoProducto(id, activo) {

    const csrf = await obtenerCsrf();

    return await consultarAPI(
        `/productos/${id}/estado?activo=${activo}`,
        {
            method: "PATCH",
            headers: {
                [csrf.headerName]: csrf.token
            }
        }
    );
}


// ELIMINAR PRODUCTO DE FORMA LOGICA

async function eliminarProducto(id) {

    const csrf = await obtenerCsrf();

    return await consultarAPI(`/productos/${id}`, {
        method: "DELETE",
        headers: {
            [csrf.headerName]: csrf.token
        }
    });
}


// RESOLVER IMAGEN DEL PRODUCTO
// SUBIR IMAGEN DEL PRODUCTO A SUPABASE STORAGE

async function subirImagenProducto(archivo) {

    // Validar que exista un archivo
    if (!archivo) {
        throw new Error("Debes seleccionar una imagen");
    }

    // Validar tamaño máximo de 2 MB
    if (archivo.size > 2 * 1024 * 1024) {
        throw new Error("La imagen no debe superar los 2 MB");
    }

    // Validar formato permitido
    const formatosPermitidos = [
        "image/jpeg",
        "image/png",
        "image/webp"
    ];

    if (!formatosPermitidos.includes(archivo.type)) {
        throw new Error("Solo se permiten imágenes JPG, PNG o WebP");
    }

    // Obtener token CSRF
    const csrf = await obtenerCsrf();

    // Preparar archivo
    const formulario = new FormData();

    formulario.append("archivo", archivo);

    // Enviar imagen al backend
    const respuesta = await consultarAPI("/productos/imagen", {
        method: "POST",
        headers: {
            [csrf.headerName]: csrf.token
        },
        body: formulario
    });

    // Retornar referencia de la imagen
    return respuesta.imagen;
}
function resolverImagen(imagen) {

    if (!imagen) {
        return "";
    }

    if (imagen.startsWith("/imagenProducto?archivo=")) {
        return new URL(imagen, API_URL).href;
    }

    if (imagen.startsWith("https://")) {
        return imagen;
    }

    return "";
}
