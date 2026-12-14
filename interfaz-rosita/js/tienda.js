
const principalTienda = document.querySelector("main");
const vistaTienda = principalTienda.dataset.seccion;
const rutaTienda = principalTienda.dataset.ruta;
const contenidoTienda = document.querySelector("#contenido");

// ==========================================
// ACTUALIZAR CONTADOR DEL CARRITO
// ==========================================

async function actualizarCarrito() {

    try {

        const reservas = await obtenerCarrito();

        const cantidad = reservas.reduce(
            (total, reserva) =>
                total + Number(reserva.cantidad), 0
        );

        document.querySelectorAll(
            'nav a[href$="carrito.html"], .carrito-flotante'
        ).forEach(enlace => {

            enlace.textContent = cantidad > 0
                ? `Carrito (${cantidad})`
                : "Carrito";
            enlace.setAttribute("aria-label", enlace.textContent);
            if (cantidad > 0) enlace.dataset.cantidad = cantidad;
            else delete enlace.dataset.cantidad;
        });

    } catch (error) {
        console.error("Error consultando carrito:", error);
    }
}

// ==========================================
// PRODUCTOS REALES DISPONIBLES
// ==========================================

let disponibilidad = null;
let consultaStock = 0;

function stockActual(producto) {
    return disponibilidad ? disponibilidad[producto.id] ?? 0 : producto.stock;
}

async function refrescarStock() {
    const consulta = ++consultaStock;
    try {
        const datos = await consultarAPI("/productos/catalogo?disponibilidad=true");
        if (consulta !== consultaStock || Array.isArray(datos)) return;
        disponibilidad = datos;
        document.querySelectorAll("[data-agregar]").forEach(boton => {
            const stock = datos[boton.dataset.agregar] ?? 0;
            boton.previousElementSibling.textContent = stock ? "Disponibles: " + stock : "Agotado";
            boton.disabled = !stock;
            boton.textContent = stock ? "Agregar al carrito" : "Sin stock";
        });
    } catch (error) {
        console.error("No se pudo actualizar el stock", error);
    }
}

function disponiblesTienda() {

    return leerProductosReales().filter(
        producto => producto.visible
    );
}

// ==========================================
// GENERAR TARJETAS DE PRODUCTOS
// ==========================================

function tarjetasProductos(productos) {

    if (!productos.length) {
        return '<p class="mensaje">' +
            'No encontramos productos con esos filtros.' +
            '</p>';
    }

    return productos.map(producto => {
        const stock = stockActual(producto);

const imagen = producto.imagen
    ? `<img
        src="${escapar(producto.imagen)}"
        alt="${escapar(producto.nombre)}"
        loading="lazy"
        onerror="this.onerror=null;this.src='../../recursos/producto.svg';"
      >`
    : escapar(producto.icono || "🛍️");
        return `
            <article class="producto">

                <div class="producto-imagen" aria-hidden="true">
                    ${imagen}
                </div>

                <div class="producto-datos">

                    <span class="etiqueta">
                        ${escapar(producto.categoria)}
                    </span>

                    <h3>${escapar(producto.nombre)}</h3>

                    ${producto.descripcion
                        ? '<p>' + escapar(producto.descripcion) + '</p>'
                        : ''}

                    <strong>${dinero(producto.precio)}</strong>

                    <p class="mensaje">
                        ${stock
                            ? "Disponibles: " + stock
                            : "Agotado"}
                    </p>

                    <button
                        data-agregar="${producto.id}"
                        ${stock ? "" : "disabled"}>

                        ${stock
                            ? "Agregar al carrito"
                            : "Sin stock"}

                    </button>

                </div>

            </article>
        `;

    }).join("");
}

// ==========================================
// MOSTRAR CATALOGO REAL
// ==========================================

function mostrarCatalogo(productos) {

    contenidoTienda.innerHTML = `

        <form class="tarjeta filtros" id="filtros">

            ${campo(
                "Buscar producto",
                "buscar",
                "search",
                parametros.get("buscar"),
                ""
            )}

            ${selector(
                "Categoría",
                "categoria",
                ["Todas", ...leerCategoriasReales()],
                parametros.get("categoria")
            )}

            ${selector(
                "Ordenar",
                "orden",
                ["Nombre", "Menor precio", "Mayor precio"]
            )}

        </form>

        <div class="catalogo-resultados">

            <span id="cantidad-productos" role="status"></span>

            <button
                type="reset"
                form="filtros"
                class="secundario">
                Limpiar filtros
            </button>

        </div>

        <div class="productos" id="resultados"></div>
    `;

    const formulario = contenidoTienda.querySelector("form");

    function filtrar() {

        const {buscar, categoria, orden} =
            datoFormulario(formulario);

        const resultados = productos.filter(producto =>

            (producto.nombre + " " + producto.categoria)
                .toLocaleLowerCase()
                .includes(buscar.trim().toLocaleLowerCase())

            &&

            (categoria === "Todas" ||
                producto.categoria === categoria)
        );

        resultados.sort((a, b) =>

            orden === "Nombre"
                ? a.nombre.localeCompare(b.nombre)
                : orden === "Menor precio"
                    ? a.precio - b.precio
                    : b.precio - a.precio
        );

        document.querySelector("#resultados").innerHTML =
            tarjetasProductos(resultados);

        document.querySelector("#cantidad-productos")
            .textContent = resultados.length +
            (resultados.length === 1
                ? " producto"
                : " productos");
    }

    formulario.addEventListener("input", filtrar);

    formulario.addEventListener("submit", evento => {
        evento.preventDefault();
    });

    formulario.addEventListener("reset", evento => {

        evento.preventDefault();

        formulario.elements.buscar.value = "";
        formulario.elements.categoria.selectedIndex = 0;
        formulario.elements.orden.selectedIndex = 0;

        filtrar();
    });

    filtrar();
}

// ==========================================
// CUENTA DE CLIENTE TEMPORAL
// ==========================================

function mostrarCuenta(registro) {

    contenidoTienda.innerHTML = `
        <div class="tarjeta cuenta">

            <a href="inicio.html">Volver al inicio</a>

            <h2>
                ${registro ? "Crear cuenta" : "Iniciar sesión"}
            </h2>

            <form id="formulario-cuenta" class="formulario">

                ${registro ? `

                    ${campo("Nombres", "nombres", "text",
                        "", "required")}

                    ${campo("Apellidos", "apellidos", "text",
                        "", "required")}

                    ${campo("DNI", "dni", "text",
                        "", 'required maxlength="8" pattern="[0-9]{8}"')}

                    ${campo("Celular", "telefono", "tel",
                        "", 'required maxlength="9" pattern="9[0-9]{8}"')}

                ` : ""}

                ${campo("Correo electrónico", "correo",
                    "email", "", "required")}

                ${campo("Contraseña", "password",
                    "password", "", "required minlength='8'")}

                ${registro ? campo(
                    "Confirmar contraseña",
                    "confirmarPassword",
                    "password",
                    "",
                    "required minlength='8'"
                ) : ""}

                <button type="submit">
                    ${registro ? "Registrarme" : "Iniciar sesión"}
                </button>

                <p id="mensaje-cuenta" class="mensaje"
                   role="status"></p>

            </form>

            <p>
                ${registro
                    ? '¿Ya tienes cuenta? <a href="login.html">Inicia sesión</a>'
                    : '¿No tienes cuenta? <a href="registro.html">Regístrate</a>'
                }
            </p>

        </div>
    `;

    const formulario = document.querySelector(
        "#formulario-cuenta"
    );

    const mensaje = document.querySelector(
        "#mensaje-cuenta"
    );

    const volver = destinoCliente("");
    if (volver) {
        const enlace = contenidoTienda.querySelector(registro ? 'a[href="login.html"]' : 'a[href="registro.html"]');
        enlace.href += "?volver=" + encodeURIComponent(volver);
    }

    formulario.onsubmit = async evento => {

        evento.preventDefault();

        const datos = datoFormulario(formulario);

        const boton = formulario.querySelector(
            'button[type="submit"]'
        );

        if (registro &&
            datos.password !== datos.confirmarPassword) {

            mensaje.textContent =
                "Las contraseñas no coinciden.";

            return;
        }

        boton.disabled = true;
        mensaje.textContent = "Procesando...";

        try {

            if (registro) {

                await registrarCliente({
                    nombres: datos.nombres.trim(),
                    apellidos: datos.apellidos.trim(),
                    dni: datos.dni.trim(),
                    telefono: datos.telefono.trim(),
                    correo: datos.correo.trim(),
                    password: datos.password
                });

                mensaje.textContent =
                    "Cuenta registrada correctamente.";

                location.href = "login.html" + location.search;

            } else {

                await iniciarSesionCliente(
                    datos.correo.trim(),
                    datos.password
                );

                await consultarSesionCliente();

                location.replace(destinoCliente("inicio.html"));
            }

        } catch (error) {

            if (error.status === 409) {

                mensaje.textContent =
                    "El correo o DNI ya está registrado.";

            } else if (
                error.status === 401 ||
                error.status === 403
            ) {

                mensaje.textContent =
                    "No se pudo autenticar la cuenta.";

            } else if (error.status === 400) {

                mensaje.textContent =
                    "Verifica los datos ingresados.";

            } else {

                mensaje.textContent =
                    "No se pudo completar la operación.";
            }

            console.error(error);

        } finally {

            boton.disabled = false;
        }
    };
}

// ==========================================
// MOSTRAR PAGINA DE INICIO
// ==========================================

function mostrarInicio() {
    const tiendaPublicada = leerDatos("tienda");

    const direccion = document.querySelector("#direccion");

    direccion.textContent =
        [tiendaPublicada.nombre, tiendaPublicada.direccion].filter(Boolean).join(" · ") ||
        "Información de la tienda no disponible.";

    if (/^https:\/\//i.test((tiendaPublicada.maps || ""))) {

        const mapa = document.createElement("a");

        mapa.href = (tiendaPublicada.maps || "");
        mapa.textContent = "Ver ubicación en el mapa";

        direccion.after(mapa);
    }

    if (/^[1-9][0-9]{7,14}$/.test(tiendaPublicada.whatsapp || "")) {
        const contacto = document.createElement("p");
        const whatsapp = document.createElement("a");
        whatsapp.href = "https://wa.me/" + tiendaPublicada.whatsapp;
        whatsapp.textContent = "Contactar por WhatsApp";
        contacto.append(whatsapp);
        direccion.parentElement.append(contacto);
    }

    if (/^data:image\/(png|jpeg|webp);base64,/.test(
        tiendaPublicada.imagen || ""
    )) {

        const portada = document.querySelector(".portada");

        portada.style.setProperty(
            "--foto-portada",
            'url("' + tiendaPublicada.imagen + '")'
        );

        document.querySelector("#foto-tienda").src =
            tiendaPublicada.imagen;
    }

    mostrarCarruselCategorias(document.querySelector("#foto-tienda").src);

    // Categorias reales de Supabase

    document.querySelector("#categorias").innerHTML =
        leerCategoriasReales().map(categoria =>

            '<a href="' + rutaTienda +
            'catalogo.html?categoria=' +
            encodeURIComponent(categoria) + '">' +

            '<span aria-hidden="true">' +
            escapar(categorias[categoria] || "🛍️") +
            '</span>' +

            escapar(categoria) +

            '</a>'

        ).join("");

    // Productos reales destacados

    document.querySelector("#destacados").innerHTML =
        tarjetasProductos(
            disponiblesTienda().slice(0, 8)
        );
}

// ==========================================
// AGREGAR PRODUCTOS AL CARRITO
// ==========================================

let agregandoProducto = false;

document.addEventListener("click", async evento => {

    const boton = evento.target.closest("[data-agregar]");

    if (!boton || agregandoProducto) return;

    const producto = disponiblesTienda().find(
        item => item.id === Number(boton.dataset.agregar)
    );

    if (!producto || !stockActual(producto)) {
        return avisar("Producto no disponible.");
    }

    agregandoProducto = true;
    boton.disabled = true;

    try {

        const reservas = await obtenerCarrito();

        const reserva = reservas.find(
            item => Number(item.producto.id) === producto.id
        );

        const cantidad = Number(reserva?.cantidad || 0) + 1;

        await reservarProducto(producto.id, cantidad);

        await Promise.all([actualizarCarrito(), refrescarStock()]);

        avisar(producto.nombre + " se añadió al carrito.");

    } catch (error) {

        if (error.status === 409) {
            await refrescarStock();
            avisar("Stock insuficiente o reserva vencida.");
        } else {
            avisar("No se pudo agregar el producto.");
        }

        console.error(error);

    } finally {

        agregandoProducto = false;
        boton.disabled = !stockActual(producto);
    }
});

// ==========================================
// INICIALIZAR TIENDA DESDE SPRING BOOT
// ==========================================

function destinoCliente(alternativo) {
    const destino = parametros.get("volver");
    return /^(carrito|mis-pedidos|detalle-pedido|resultado-pago)\.html(?:\?id=[\da-f-]{36})?$/i.test(destino || "")
        ? destino : alternativo;
}

function enlaceLogin() {
    const id = parametros.get("id");
    const destino = vistaTienda + ".html" + (/^[\da-f-]{36}$/i.test(id || "") ? "?id=" + id : "");
    return "login.html?volver=" + encodeURIComponent(destino);
}

async function cargarSesionTienda() {
    try {
        const cliente = await consultarSesionCliente();
        datosAPI.cuenta = {...cliente, nombre: [cliente.nombres, cliente.apellidos].filter(Boolean).join(" ")};
        const enlace = document.querySelector('nav a[href$="login.html"]');
        if (enlace) {
            const salir = document.createElement("a");
            salir.href = rutaTienda + "login.html";
            salir.textContent = "Cerrar sesión";
            enlace.after(salir);
            salir.onclick = async evento => {
                evento.preventDefault();
                try {
                    await cerrarSesionCliente();
                    location.replace(salir.href);
                } catch (error) {
                    avisar(error.message);
                }
            };
        }
    } catch (error) {
        if (![401, 403].includes(error.status)) throw error;
    }
}

function mostrarCarruselCategorias(fotoTienda) {
    const banners = [
        ["abarrotes", ["abarrotes"]],
        ["bebidas", ["bebidas"]],
        ["frutas", ["frutas y verduras", "frutas"]],
        ["gaseosas", ["gaseosas"]],
        ["helados", ["helados"]],
        ["lacteos", ["lacteos"]],
        ["licores", ["cervezas y tragos", "licores", "cervezas y licores"]],
        ["limpieza", ["limpieza"]],
        ["snacks", ["snacks", "snaks"]]
    ];
    const normalizar = nombre => nombre.trim().toLowerCase().normalize("NFD").replace(/\p{Diacritic}/gu, "");
    const porNombre = new Map(leerCategoriasReales().map(nombre => [normalizar(nombre), nombre]));
    const activos = [{imagen: fotoTienda, categoria: null}, ...banners.flatMap(([imagen, nombres]) => {
        const categoria = nombres.map(nombre => porNombre.get(nombre)).find(Boolean);
        return categoria ? [{imagen: rutaTienda + "../../recursos/banners/" + imagen + ".png", categoria}] : [];
    })];

    const carrusel = document.createElement("section");
    carrusel.className = "carrusel-categorias";
    carrusel.setAttribute("aria-label", "Carrusel de categorías");
    carrusel.innerHTML = activos.map(({imagen, categoria}, indice) => `
        <img class="carrusel-banner${indice ? "" : " carrusel-portada"}" src="${escapar(imagen)}"
             alt="${escapar(categoria || "Interior de Minimarket Rosita")}"${indice ? ' hidden loading="lazy"' : ' fetchpriority="high"'}>`).join("") + `
        <div class="carrusel-controles">
            <button type="button" class="secundario" data-paso="-1" aria-label="Banner anterior"${activos.length === 1 ? " hidden" : ""}>‹</button>
                <span class="carrusel-estado" role="status"></span>
            <button type="button" class="secundario" data-paso="1" aria-label="Banner siguiente"${activos.length === 1 ? " hidden" : ""}>›</button>
            <a class="boton" data-ver-categoria>Ver más</a>
        </div>`;
    const diapositivas = carrusel.querySelectorAll(".carrusel-banner");
    const estado = carrusel.querySelector('[role="status"]');
    const enlace = carrusel.querySelector("[data-ver-categoria]");
    let actual = 0;
    const actualizar = () => {
        const {categoria} = activos[actual];
        estado.textContent = `${categoria || "Minimarket Rosita"} · ${actual + 1} de ${activos.length}`;
        enlace.href = rutaTienda + "catalogo.html" + (categoria ? "?categoria=" + encodeURIComponent(categoria) : "");
        enlace.setAttribute("aria-label", categoria ? "Ver más de " + categoria : "Ver todo el catálogo");
    };
    actualizar();
    carrusel.querySelectorAll("[data-paso]").forEach(boton => {
        boton.onclick = () => {
            diapositivas[actual].hidden = true;
            actual = (actual + Number(boton.dataset.paso) + activos.length) % activos.length;
            diapositivas[actual].hidden = false;
            actualizar();
        };
    });
    document.querySelector(".portada").replaceWith(carrusel);
}

async function iniciarTienda() {
    const carrito = document.querySelector('.cabecera nav a[href$="carrito.html"]');
    if (carrito && ["index", "inicio", "catalogo"].includes(vistaTienda)) {
        const flotante = carrito.cloneNode(true);
        flotante.className = "carrito-flotante";
        flotante.title = "Ver mi carrito";
        document.body.append(flotante);
        window.addEventListener("pageshow", evento => {
            if (evento.persisted) actualizarCarrito();
        });
    }
    try {
        await cargarSesionTienda();
    } catch (error) {
        console.error(error);
    }

    if (["mis-pedidos", "detalle-pedido", "resultado-pago"].includes(vistaTienda)) {
        await iniciarPedidosTienda();
        actualizarCarrito();
        return;
    }

    if (["login", "registro"].includes(vistaTienda)) {
        if (datosAPI.cuenta.id) {
            location.replace(destinoCliente("mis-pedidos.html"));
            return;
        }

        mostrarCuenta(vistaTienda === "registro");
        return;
    }

    // Mostrar mensaje de carga

    if (["catalogo", "carrito"].includes(vistaTienda)) {

        contenidoTienda.innerHTML =
            '<p class="mensaje">Cargando productos...</p>';
    }

    if (vistaTienda === "inicio") {

        document.querySelector("#destacados").innerHTML =
            '<p class="mensaje">Cargando productos...</p>';
    }

    // Esperar los datos de Spring Boot

    const [conectado] = await Promise.all([
        cargarCatalogoReal(),
        ["inicio", "carrito"].includes(vistaTienda) ? cargarTienda().catch(error => console.error(error)) : null
    ]);

    if (!conectado) {

        const mensaje =
            '<p class="mensaje">' +
            'No se pudo conectar con el servidor. ' +
            'Verifica que Spring Boot esté ejecutándose.' +
            '</p>';

        if (["catalogo", "carrito"].includes(vistaTienda)) {

            contenidoTienda.innerHTML = mensaje;

        } else if (vistaTienda === "inicio") {

            document.querySelector("#destacados").innerHTML =
                mensaje;
        }

        return;
    }

    // Actualizar contador del carrito


    actualizarCarrito();

    // Mostrar pagina de inicio

    if (vistaTienda === "inicio") {

        mostrarInicio();
    }

    // Mostrar catalogo real

    if (vistaTienda === "catalogo") {

        mostrarCatalogo(disponiblesTienda());
    }

    if (["inicio", "catalogo"].includes(vistaTienda)) {
        const sincronizar = () => {
            if (!document.hidden && !agregandoProducto) refrescarStock();
        };
        setInterval(sincronizar, 10000);
        document.addEventListener("visibilitychange", sincronizar);
        window.addEventListener("pageshow", evento => {
            if (evento.persisted) sincronizar();
        });
    }

    // Mostrar carrito con productos reales

    if (vistaTienda === "carrito") {
        if (datosAPI.tienda.costoDelivery == null) {
            contenidoTienda.textContent = "No se pudo consultar el costo de entrega. Actualiza la página.";
            return;
        }
        mostrarCarrito();
    }
}


// Ejecutar cuando el documento HTML este cargado

if (document.readyState === "complete") {
    iniciarTienda();
} else {
    document.addEventListener("DOMContentLoaded", iniciarTienda, {once: true});
}
