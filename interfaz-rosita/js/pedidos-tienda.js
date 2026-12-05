async function iniciarPedidosTienda() {
    if (vistaTienda === "resultado-pago" && !datosAPI.cuenta.id) {
        await mostrarPagoInvitado();
        return;
    }
    if (!datosAPI.cuenta.id) {
        contenidoTienda.innerHTML = '<section class="tarjeta"><a class="boton" href="' +
            enlaceLogin() + '">Inicia sesión para consultar tus pedidos</a></section>';
        return;
    }

    try {
        const pedidos = (await obtenerPedidosCliente()).map(normalizarPedido);
        const detalleUrl = pedido => "detalle-pedido.html?id=" + encodeURIComponent(pedido.id);
        if (vistaTienda === "mis-pedidos") {
            contenidoTienda.innerHTML = '<section class="tarjeta">' + tabla(
                ["Pedido", "Fecha", "Entrega", "Método de pago", "Total", "Estado", "Acciones"],
                pedidos.map(pedido => [
                    escapar(pedido.numero || pedido.id), escapar(pedido.fecha), escapar(pedido.entrega),
                    escapar(pedido.pago), dinero(pedido.total), escapar(pedido.estado),
                    '<a href="' + detalleUrl(pedido) + '">Ver detalle</a>'
                ]), "Todavía no tienes pedidos.") + '</section>';
            return;
        }

        const pedido = pedidos.find(item => item.id === parametros.get("id"));
       if (pedido.metodoPago === "MERCADO_PAGO") {
    await mostrarPago(pedido);
}
        if (!pedido || (vistaTienda === "resultado-pago" && pedido.metodoPago !== "MERCADO_PAGO")) {
            contenidoTienda.textContent = "Pedido no disponible.";
            return;
        }

        const lineas = normalizarLineas(await obtenerDetallePedidoCliente(pedido.id));
        contenidoTienda.innerHTML = `<div class="pedido">
            <section class="tarjeta"><h2>Pedido ${escapar(pedido.numero || pedido.id)}</h2>
                <p>${escapar(pedido.fecha)} · ${escapar(pedido.entrega)} · ${escapar(pedido.estado)}</p>
                ${pedido.direccion ? '<p>' + escapar(pedido.direccion) + '</p>' : ""}
                ${tablaLineas(lineas)}
            </section>
            <aside class="tarjeta resumen-pedido"><h2>Resumen</h2>
                <p>Subtotal ${dinero(pedido.subtotal)}</p><p>Delivery ${dinero(pedido.costoDelivery)}</p>
                <p><strong>Total ${dinero(pedido.total)}</strong></p>
                <p>Método de pago: ${escapar(pedido.pago)}</p>
                <p id="estado-pago" role="status"></p>
                <div class="acciones">
                    ${pedido.metodoPago === "MERCADO_PAGO" && vistaTienda === "detalle-pedido"
                        ? '<a class="boton" href="resultado-pago.html?id=' + encodeURIComponent(pedido.id) + '">Consultar pago</a>' : ""}
                    <a class="boton secundario" href="mis-pedidos.html">Mis pedidos</a>
                </div>
            </aside></div>`;
        if (vistaTienda === "resultado-pago") await mostrarPago(pedido);
    } catch (error) {
        contenidoTienda.textContent = "No se pudo consultar el pedido. " + error.message;
    }
}

async function mostrarPagoInvitado() {
    try {
        const id = parametros.get("id");
        if (!id) throw new Error("Falta el identificador del pedido.");
        const pedido = await consultarPedidoParaPago(id);
        contenidoTienda.innerHTML = `<section class="tarjeta resumen-pedido">
            <h2>Pedido ${escapar(pedido.numero || pedido.id)}</h2>
            <p>Total <strong>${dinero(pedido.total_estimado)}</strong></p>
            <p>Método de pago: Mercado Pago</p>
            <p id="estado-pago" role="status"></p>
            <div class="acciones"><a class="boton secundario" href="catalogo.html">Volver al catálogo</a></div>
        </section>`;
        await mostrarPago(pedido);
    } catch (error) {
        contenidoTienda.textContent = "No se pudo abrir el pago. " + error.message;
    }
}

async function mostrarPago(pedido) {
    let estado = contenidoTienda.querySelector("#estado-pago");

    const acciones = contenidoTienda.querySelector(
        ".resumen-pedido .acciones"
    );

    if (!acciones) return;

    if (!estado) {
        estado = document.createElement("p");
        estado.id = "estado-pago";
        estado.setAttribute("role", "status");
        acciones.before(estado);
    }
    const pagar = document.createElement("button");
    pagar.textContent = "Ir a Mercado Pago";
    const consultar = document.createElement("button");
    consultar.className = "secundario";
    consultar.textContent = "Actualizar estado";
    acciones.prepend(pagar, consultar);

    async function actualizar(iniciar = false) {
        pagar.disabled = consultar.disabled = true;
        pagar.hidden = true;
        try {
            const pago = iniciar ? await iniciarPago(pedido.id) : await consultarPago(pedido.id);
            estado.textContent = "Estado del pago: " + pago.estado;
            pagar.hidden = pago.estado !== "Pendiente" || pedido.estado !== "Pendiente";
            if (iniciar && !pagar.hidden && pago.checkout_url) location.assign(pago.checkout_url);
        } catch (error) {
            const sinPago = error.status === 404 && !iniciar;
            estado.textContent = sinPago ? "Pago por iniciar." : error.message;
            pagar.hidden = pedido.estado !== "Pendiente";
        } finally {
            pagar.disabled = consultar.disabled = false;
        }
    }
    pagar.onclick = () => actualizar(true);
    consultar.onclick = () => actualizar();
    await actualizar();
}
