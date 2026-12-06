
// ==========================================
// CONFIGURACION DEL CARRITO
// ==========================================

const telefonoPeru =
    'required autocomplete="tel" maxlength="9" ' +
    'pattern="9[0-9]{8}" inputmode="numeric"';

// ==========================================
// RECUPERAR PRODUCTOS REALES DEL CARRITO
// ==========================================

let reservasCarrito = [];
let temporizadorCarrito = null;
let modificandoCarrito = false;

function lineasCarrito() {

    return reservasCarrito.map(reserva => {

        const producto = adaptarProducto(reserva.producto);

        return {
            id: producto.id,
            nombre: producto.nombre,
            precio: producto.precio,
            stock: producto.stock,
            imagen: producto.imagen,
            icono: producto.icono,
            cantidad: Number(reserva.cantidad),
            expiraEn: reserva.expiraEn
        };
    });
}

// ==========================================
// CALCULAR RESUMEN DEL PEDIDO
// ==========================================

function resumenPedido(lineas, entrega) {

    const productos = subtotal(lineas);
    const reparto = costoEntrega(entrega);

    return `
        <dl>
            <div>
                <dt>Productos</dt>
                <dd>${dinero(productos)}</dd>
            </div>

            <div>
                <dt>Delivery</dt>
                <dd>${dinero(reparto)}</dd>
            </div>

            <div class="importe">
                <dt>Total</dt>
                <dd>${dinero(productos + reparto)}</dd>
            </div>
        </dl>
    `;
}

// ==========================================
// MOSTRAR PRODUCTO CON SU IMAGEN REAL
// ==========================================

function filaCarrito(linea) {

    const imagen = linea.imagen

        ? `<img
            src="${escapar(linea.imagen)}"
            alt="${escapar(linea.nombre)}"
            loading="lazy"
            style="width:65px;height:65px;object-fit:contain;"
            onerror="this.onerror=null;this.src='../../recursos/producto.svg';"
          >`

        : escapar(linea.icono || "🛍️");

    return `
        <div class="linea-carrito" data-id="${linea.id}">

            <span>${imagen}</span>

            <div>
                <strong>${escapar(linea.nombre)}</strong>

                <p class="mensaje">
                    ${dinero(linea.precio)} por unidad
                </p>

                <small>
                    Stock disponible: ${linea.stock}
                </small>
            </div>

            <div class="acciones">

                <button
                    type="button"
                    class="secundario"
                    data-cambio="-1"
                    aria-label="Disminuir cantidad">

                    ${linea.cantidad > 1 ? "−" : "×"}

                </button>

                <span>${linea.cantidad}</span>

                <button
                    type="button"
                    class="secundario"
                    data-cambio="1"
                    aria-label="Aumentar cantidad"
                    ${linea.cantidad >= linea.stock
                        ? "disabled"
                        : ""}>

                    +

                </button>

            </div>

            <strong>
                ${dinero(linea.precio * linea.cantidad)}
            </strong>

            <button
                type="button"
                class="secundario peligro"
                data-cambio="0">

                Quitar

            </button>

        </div>
    `;
}

// ==========================================
// MOSTRAR CARRITO DE COMPRAS
// ==========================================

async function mostrarCarrito(borrador = {}) {

    clearInterval(temporizadorCarrito);

    try {

        reservasCarrito = await obtenerCarrito();

    } catch (error) {

        contenidoTienda.innerHTML = `
            <p class="mensaje">
                No se pudo consultar el carrito.
                Recarga la página.
            </p>
        `;

        return;
    }

    const lineas = lineasCarrito();

    await actualizarCarrito();

    // Mostrar carrito vacio

    if (!lineas.length) {

        contenidoTienda.innerHTML = `
            <section class="tarjeta">

                <h2>Tu carrito está vacío</h2>

                <a class="boton" href="catalogo.html">
                    Explorar productos
                </a>

            </section>
        `;

        return;
    }

    const cuenta = leerDatos("cuenta");

    contenidoTienda.innerHTML = `

        <div class="pedido">

            <div class="pedido-izquierda">

                <section class="tarjeta">

                    <div class="encabezado">

                        <h2>Productos seleccionados</h2>
                        <p class="mensaje">
    Tiempo de reserva:
    <strong id="contador-reserva">--:--</strong>
</p>
                        <span>
                            ${lineas.length} referencias
                        </span>

                    </div>

                    <div class="productos-carrito">
                        ${lineas.map(filaCarrito).join("")}
                    </div>

                    <button
                        class="secundario peligro"
                        type="button"
                        data-cambio="vaciar">

                        Vaciar carrito

                    </button>

                </section>

                <form
                    class="tarjeta formulario"
                    id="formulario-pedido">

                    <h2>Datos para tu pedido</h2>

                    <div class="campos">

                        ${campo(
                            "Nombre completo",
                            "cliente",
                            "text",
                            borrador.cliente ?? cuenta.nombre,
                            'required minlength="3" maxlength="100"'
                        )}

                        ${campo(
                            "Celular / WhatsApp",
                            "telefono",
                            "tel",
                            borrador.telefono ?? cuenta.telefono,
                            telefonoPeru
                        )}

                    </div>

                    <fieldset class="entregas">

                        <legend>Tipo de entrega</legend>

                        <div class="campos">

                            ${entregas.map((entrega, indice) => `

                                <label>

                                    <input
                                        name="entrega"
                                        type="radio"
                                        value="${entrega}"
                                        ${entrega ===
                                            (borrador.entrega || entregas[0])
                                            ? "checked"
                                            : ""}>

                                    <span>
                                        ${entrega}
                                        <br>
                                        <small>
                                            ${indice
                                                ? "+ " + dinero(costoEntrega(entrega))
                                                : "Sin costo adicional"}
                                        </small>
                                    </span>

                                </label>

                            `).join("")}

                        </div>

                    </fieldset>

                    <div id="direccion-entrega">

                        ${campo(
                            "Dirección de entrega",
                            "direccion",
                            "text",
                            borrador.direccion,
                            'maxlength="200"'
                        )}

                        <div>

                            <button
                                class="secundario"
                                type="button"
                                id="ubicacion">

                                Usar mi ubicación

                            </button>

                        </div>

                    </div>

                    <label>Método de pago
                        <select name="pago" aria-describedby="estado-metodos-pago">
                            <option>Efectivo</option>
                            ${Object.values(metodosPagoManual).map(nombre =>
                                `<option value="${escapar(nombre)}" disabled>${escapar(nombre)}</option>`).join("")}
                        </select>
                    </label>
                    <p id="estado-metodos-pago" class="mensaje" role="status"></p>
                    <button id="recargar-metodos-pago" class="secundario" type="button" hidden>Reintentar carga de pagos</button>

                    <label>

                        Indicaciones

                        <textarea
                            name="observaciones"
                            maxlength="300"
                            placeholder="Referencia, horario u otras indicaciones">${escapar(borrador.observaciones || "")}</textarea>

                    </label>

                </form>

            </div>

            <aside class="tarjeta resumen-pedido">

                <h2>Resumen</h2>

                <div id="resumen" aria-live="polite"></div>

                <button
                    type="submit"
                    form="formulario-pedido"
                    >

                    Confirmar pedido

                </button>

                <p class="mensaje" id="nota-pedido">
                    ${cuenta.id ? "" : 'Puedes comprar como invitado. <a href="' + enlaceLogin() + '">Inicia sesión</a> si quieres guardar el pedido en tu historial.'}
                </p>

            </aside>

        </div>
    `;

    const formulario = document.querySelector(
        "#formulario-pedido"
    );
    const recargarMetodos = formulario.querySelector("#recargar-metodos-pago");
    recargarMetodos.onclick = () => cargarMetodosCheckout(formulario, formulario.elements.pago.value);
    cargarMetodosCheckout(formulario, borrador.pago);

    // ======================================
    // ACTUALIZAR RESUMEN
    // ======================================

    function actualizarResumen() {

        const {entrega} = datoFormulario(formulario);

        const delivery = entrega === "Delivery";


        formulario.querySelector(
            "#direccion-entrega"
        ).hidden = !delivery;

        formulario.elements.direccion.required = delivery;

        contenidoTienda.querySelector(
            "#resumen"
        ).innerHTML = resumenPedido(lineas, entrega);
    }

    formulario.onchange = actualizarResumen;

    actualizarResumen();
const vencimiento = Math.min(
    ...lineas.map(linea =>
        new Date(linea.expiraEn).getTime()
    )
);

function actualizarTemporizador() {

    const segundos = Math.max(
        0,
        Math.ceil((vencimiento - Date.now()) / 1000)
    );

    const minutos = Math.floor(segundos / 60);
    const resto = segundos % 60;

    const contador = document.querySelector(
        "#contador-reserva"
    );

    if (!contador) {
        clearInterval(temporizadorCarrito);
        return;
    }

    contador.textContent =
        String(minutos).padStart(2, "0") + ":" +
        String(resto).padStart(2, "0");

    if (segundos === 0 && !modificandoCarrito) {

        clearInterval(temporizadorCarrito);

        avisar("Tu reserva de stock ha vencido.");

        mostrarCarrito(datoFormulario(formulario));
    }
}

temporizadorCarrito = setInterval(
    actualizarTemporizador, 1000
);

actualizarTemporizador();
    // ======================================
    // OBTENER UBICACION
    // ======================================

    formulario.querySelector("#ubicacion").onclick = () => {

        if (!navigator.geolocation) {

            return avisar(
                "Escribe la dirección de entrega."
            );
        }

        navigator.geolocation.getCurrentPosition(

            ({coords}) => {

                if (formulario.isConnected) {

                    formulario.elements.direccion.value =
                        coords.latitude.toFixed(5) + ", " +
                        coords.longitude.toFixed(5);
                }
            },

            () => avisar(
                "Ubicación no disponible. Escribe tu dirección."
            )
        );
    };
// ======================================
// MODIFICAR CANTIDADES DEL CARRITO
// ======================================

contenidoTienda.querySelector(
    ".productos-carrito"
).parentElement.onclick = async evento => {

    const boton = evento.target.closest("[data-cambio]");

    if (!boton || modificandoCarrito) return;

    const cambio = boton.dataset.cambio;

    if (cambio === "vaciar" &&
        !confirm("¿Vaciar el carrito?")) return;

    const borradorActual = {...borrador, ...datoFormulario(formulario)};

    modificandoCarrito = true;
    boton.disabled = true;

    try {

        if (cambio === "vaciar") {

            await vaciarCarrito();

        } else {

            const id = Number(
                boton.closest("[data-id]").dataset.id
            );

            const reservas = await obtenerCarrito();

            const reserva = reservas.find(
                item => Number(item.producto.id) === id
            );

            if (!reserva) {

                avisar("La reserva ya no está disponible.");

            } else {

                const cantidad = cambio === "0"
                    ? 0
                    : Number(reserva.cantidad) + Number(cambio);

                if (cantidad <= 0) {

                    await eliminarProductoCarrito(id);

                } else {

                    await reservarProducto(id, cantidad);
                }
            }
        }

    } catch (error) {

        if (error.status === 409) {

            avisar("Stock insuficiente o reserva vencida.");

        } else {

            avisar("No se pudo actualizar el carrito.");
        }

        console.error(error);

    } finally {

        try {
            await mostrarCarrito(borradorActual);
        } finally {
            modificandoCarrito = false;
            boton.disabled = false;
        }
    }
};


    // ======================================
    formulario.querySelector("#ubicacion").onclick = () => {
        if (!navigator.geolocation) return avisar("Ubicación no disponible.");
        navigator.geolocation.getCurrentPosition(({coords}) => {
            borrador.latitud = coords.latitude;
            borrador.longitud = coords.longitude;
            avisar("Ubicación guardada. Indica también la dirección de entrega.");
        }, () => avisar("No se pudo obtener la ubicación."));
    };

    formulario.onsubmit = async evento => {
        evento.preventDefault();
        if (modificandoCarrito) return;
        const boton = evento.submitter;
        modificandoCarrito = true;
        if (boton) boton.disabled = true;
        try {
            const campos = datoFormulario(formulario);
            const datos = datosPedido(campos);
            if (datos.tipoEntrega === "DELIVERY" && borrador.latitud != null) {
                datos.latitud = borrador.latitud;
                datos.longitud = borrador.longitud;
            }
            const pedido = await modificarAPI("/carrito/pedido", "POST", datos);
            clearInterval(temporizadorCarrito);
            mostrarPedidoRegistrado(pedido, Boolean(cuenta.id));
            actualizarCarrito();
        } catch (error) {
            avisar(error.message);
            if ([401, 403].includes(error.status)) location.href = enlaceLogin();
        } finally {
            modificandoCarrito = false;
            if (boton) boton.disabled = false;
        }
    };
}

async function cargarMetodosCheckout(formulario, preferido) {
    const selector = formulario.elements.pago;
    const mensaje = formulario.querySelector("#estado-metodos-pago");
    const reintentar = formulario.querySelector("#recargar-metodos-pago");
    reintentar.hidden = true;
    mensaje.textContent = "Consultando disponibilidad de Yape y transferencia…";
    try {
        const activos = new Set(await consultarMetodosPagoManuales());
        for (const [codigo, nombre] of Object.entries(metodosPagoManual)) {
            const opcion = [...selector.options].find(item => item.value === nombre);
            opcion.disabled = !activos.has(codigo);
            opcion.textContent = opcion.disabled ? nombre + " (no disponible)" : nombre;
        }
        const disponibles = [...selector.options].filter(opcion => !opcion.disabled);
        if (preferido && disponibles.some(opcion => opcion.value === preferido)) selector.value = preferido;
        mensaje.textContent = disponibles.length === 1 ? "La tienda aún no habilitó Yape ni transferencia." : "";
    } catch {
        mensaje.textContent = "No se pudo consultar Yape ni transferencia. Puedes reintentar.";
        reintentar.hidden = false;
    }
}

function mostrarPedidoRegistrado(pedido, conCuenta) {
    const codigo = pedido.numero || pedido.id;
    const negocio = leerDatos("tienda").whatsapp;
    const delivery = pedido.tipoEntrega === "DELIVERY";
    const mensaje = [
        `Hola, acabo de registrar el pedido ${codigo} en Minimarket Rosita.`,
        `Cliente: ${pedido.nombreContacto}`,
        `Entrega: ${delivery ? "Delivery" : "Recojo en tienda"}`,
        delivery && pedido.direccionEntrega ? `Dirección: ${pedido.direccionEntrega}` : "",
        `Método de pago: ${pedido.metodoPago.replaceAll("_", " ")}`,
        `Total: ${dinero(pedido.totalEstimado)}`
    ].filter(Boolean).join("\n");
    const whatsapp = /^[1-9][0-9]{7,14}$/.test(negocio || "")
        ? `<a class="boton" href="https://wa.me/${negocio}?text=${encodeURIComponent(mensaje)}"
              target="_blank" rel="noopener">Abrir WhatsApp con el pedido</a>`
        : '<p class="mensaje">La tienda todavía no tiene un número de WhatsApp configurado.</p>';
    const pagoManual = Boolean(metodosPagoManual[pedido.metodoPago]);
    const enlacePedido = conCuenta || pagoManual
        ? `<a class="boton ${pagoManual ? "" : "secundario"}" href="${pagoManual ? "resultado-pago" : "detalle-pedido"}.html?id=${encodeURIComponent(pedido.id)}">${pagoManual ? "Ver datos y registrar pago" : "Ver detalle"}</a>`
        : '<a class="boton secundario" href="catalogo.html">Volver al catálogo</a>';
    contenidoTienda.innerHTML = `<section class="tarjeta">
        <h2>Pedido registrado</h2>
        <p>Pedido ${escapar(codigo)} · Total ${dinero(pedido.totalEstimado)}</p>
        ${pagoManual && !conCuenta ? "<p>Abre el pago desde este mismo navegador.</p>" : ""}
        ${conCuenta ? "" : "<p>Guarda el código de tu pedido para consultarlo con la tienda.</p>"}
        <div class="acciones">${enlacePedido}${whatsapp}</div>
    </section>`;
}

// ==========================================
// La inicializacion se realiza desde tienda.js
// despues de cargar los productos de la API.
// ==========================================
