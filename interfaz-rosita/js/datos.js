// ==========================================
// CONFIGURACION GENERAL
// ==========================================

// Iconos para la presentacion de categorias
const categorias = {
    "Abarrotes": "🍚",
    "Bebidas": "🧃",
    "Lácteos": "🥛",
    "Snacks": "🍪",
    "Limpieza": "🧼",
    "Gaseosas": "🥤",
    "Helados": "🍦",
    "Cervezas y tragos": "🍺",
    "Frutas y verduras": "🍎",
    "Higiene y cuidado personal": "🧴",
    "Alimentos para mascotas": "🐾"
};

const pagos = ["Efectivo", "Yape", "Plin", "Tarjeta"];

const entregas = ["Recojo en tienda", "Delivery"];

const estadosPedido = [
    "Pendiente",
    "Confirmado",
    "Atendido",
    "Cancelado"
];

// ==========================================
// DATOS REALES DEL CATALOGO PUBLICO
// ==========================================

let productosReales = [];
let categoriasReales = [];

// ==========================================
// DATOS REALES DE ADMINISTRACION
// ==========================================

let productosAdmin = [];
let categoriasAdmin = [];
let ventasAdmin = [];

// ==========================================
// Datos recuperados de Spring Boot.
const datosAPI = {pedidos: [], usuarios: [], tienda: {}, cuenta: {}};

function asignarIconosProductos(productos) {

    return productos.map(producto => ({
        ...producto,
        icono: categorias[producto.categoria] || "🛍️"
    }));
}

// ==========================================
// CARGAR CATALOGO PUBLICO DESDE LA API
// ==========================================

async function cargarCatalogoReal() {

    try {

        const [productosAPI, categoriasAPI] = await Promise.all([
            obtenerProductos(),
            obtenerCategorias()
        ]);

        productosReales = asignarIconosProductos(productosAPI);

        categoriasReales = categoriasAPI;

        console.log("Catalogo conectado correctamente");

        console.log(
            "Productos del catalogo:",
            productosReales.length
        );

        console.log(
            "Categorias activas:",
            categoriasReales.length
        );

        return true;

    } catch (error) {

        console.error(
            "Error al cargar el catalogo:",
            error
        );

        productosReales = [];
        categoriasReales = [];

        return false;
    }
}

// ==========================================
// CARGAR INVENTARIO ADMINISTRATIVO
// ==========================================

async function cargarInventarioReal() {

    try {

        const [productosAPI, categoriasAPI] = await Promise.all([
            obtenerProductosAdmin(),
            obtenerCategoriasAdmin()
        ]);

        productosAdmin = asignarIconosProductos(productosAPI);

        categoriasAdmin = categoriasAPI;

        console.log("Inventario conectado correctamente");

        console.log(
            "Productos del inventario:",
            productosAdmin.length
        );

        console.log(
            "Categorias registradas:",
            categoriasAdmin.length
        );

        return true;

    } catch (error) {

        console.error(
            "Error al cargar el inventario:",
            error
        );

        productosAdmin = [];
        categoriasAdmin = [];

        return false;
    }
}

// ==========================================
// CONSULTAR DATOS DEL CATALOGO PUBLICO
// ==========================================

function leerProductosReales() {

    return structuredClone(productosReales);
}

function leerCategoriasReales() {

    return structuredClone(categoriasReales);
}

// ==========================================
// CONSULTAR DATOS ADMINISTRATIVOS
// ==========================================

function leerProductosAdmin() {

    return structuredClone(productosAdmin);
}

function leerCategoriasAdmin() {

    return structuredClone(categoriasAdmin);
}

function leerNombresCategoriasAdmin() {

    return categoriasAdmin.map(categoria => categoria.nombre);
}

function leerCategoriasActivasAdmin() {

    return structuredClone(
        categoriasAdmin.filter(categoria => categoria.activo)
    );
}

// ==========================================
// IDENTIFICAR SECCION ADMINISTRATIVA
// ==========================================

function esVistaAdministrativa() {

    return document.body.classList.contains("administracion");
}

// ==========================================
// ALMACENAMIENTO LOCAL TEMPORAL
// ==========================================

function leerDatos(clave) {

    // PRODUCTOS

    if (clave === "productos") {

        return esVistaAdministrativa()
            ? leerProductosAdmin()
            : leerProductosReales();
    }

    // CATEGORIAS

    if (clave === "categorias") {

        return esVistaAdministrativa()
            ? leerNombresCategoriasAdmin()
            : leerCategoriasReales();
    }

    // VENTAS REALES

    if (clave === "ventas") {

        return esVistaAdministrativa()
            ? leerVentasAdmin()
            : [];
    }

    return structuredClone(datosAPI[clave]);
}

async function cargarTienda() {
    datosAPI.tienda = await consultarAPI("/tienda");
}

async function cargarPedidosAdmin() {
    datosAPI.pedidos = (await consultarAPI("/pedidos")).map(normalizarPedido);
}

function subtotal(lineas) {

    return lineas.reduce(
        (suma, linea) =>
            suma + Math.round(linea.precio * 100)
            * linea.cantidad,
        0
    ) / 100;
}

function costoEntrega(entrega) {

    return entrega === "Delivery" ? Number(datosAPI.tienda.costoDelivery || 0) : 0;
}

function fechaActual() {

    const partes = new Intl.DateTimeFormat("en", {
        timeZone: "America/Lima",
        year: "numeric",
        month: "2-digit",
        day: "2-digit"
    }).formatToParts();

    const fecha = Object.fromEntries(
        partes.map(({type, value}) => [type, value])
    );

    return [
        fecha.year,
        fecha.month,
        fecha.day
    ].join("-");
}
// ==========================================
// CARGAR VENTAS ADMINISTRATIVAS
// ==========================================

async function cargarVentasReales() {

    try {

        ventasAdmin = (await obtenerVentas()).filter(venta => venta.origen === "Presencial" && !venta.pedidoId);

        console.log("Ventas conectadas correctamente");

        console.log(
            "Ventas registradas:",
            ventasAdmin.length
        );

        return true;

    } catch (error) {

        console.error(
            "Error al cargar las ventas:",
            error
        );

        ventasAdmin = [];

        return false;
    }
}

// ==========================================
// CONSULTAR VENTAS ADMINISTRATIVAS
// ==========================================

function leerVentasAdmin() {

    return structuredClone(ventasAdmin);
}