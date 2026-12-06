async function iniciarPedidosTienda() {
    if (vistaTienda === "resultado-pago") {
        await mostrarResultadoPago();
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
        if (!pedido) {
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
                    ${(metodosPagoManual[pedido.metodoPago] || pedido.metodoPago === "MERCADO_PAGO")
                        ? '<a class="boton" href="resultado-pago.html?id=' + encodeURIComponent(pedido.id) + '">Consultar pago</a>' : ""}
                    <a class="boton secundario" href="mis-pedidos.html">Mis pedidos</a>
                </div>
            </aside></div>`;
    } catch (error) {
        contenidoTienda.textContent = "No se pudo consultar el pedido. " + error.message;
    }
}

async function mostrarResultadoPago() {
    const id = parametros.get("id");
    try {
        if (!id) throw new Error("Falta el identificador del pedido.");
        const resultado = await consultarPagoManual(id).catch(async error => {
            if (error.status !== 404) throw error;
            const pedido = await consultarPedidoParaPago(id);
            const pago = await consultarPago(id).catch(fallo => {
                if (fallo.status === 404) return {};
                throw fallo;
            });
            return {pedido: {...pedido, metodo_pago: "MERCADO_PAGO"}, pago, destinos: [], puedeEnviar: false};
        });
        renderizarResultadoPago(id, resultado);
    } catch (error) {
        contenidoTienda.textContent = "No se pudo abrir el pago. " + error.message;
    }
}

function renderizarResultadoPago(id, {pedido, pago, destinos, puedeEnviar}) {
    const metodo = metodosPagoManual[pedido.metodo_pago];
    const estado = pago.estado === "Reembolsado" ? "Reembolsado"
        : pedido.estado === "Cancelado" ? "Pedido cancelado"
        : pago.estado === "Pendiente" && metodo ? "Pendiente de verificación" : pago.estado || "Pendiente";
    contenidoTienda.innerHTML = `<div class="pedido">
        <section class="tarjeta">
            <h2>Pedido ${escapar(pedido.numero)}</h2>
            <p>Método de pago: ${escapar(metodo || "Mercado Pago (historial)")}</p>
            <p>Monto exacto <strong>${dinero(pedido.total_estimado)}</strong></p>
            <p role="status">Estado del pago: ${escapar(estado)}</p>
            ${pago.operacion ? `<p>Operación: ${escapar(pago.operacion)}</p>` : ""}
            ${pago.motivo ? `<p>Motivo: ${escapar(pago.motivo)}</p>` : ""}
            <div class="acciones">
                <button id="actualizar-pago" class="secundario" type="button">Actualizar estado</button>
                <a class="boton secundario" href="${datosAPI.cuenta.id ? "mis-pedidos.html" : "catalogo.html"}">${datosAPI.cuenta.id ? "Mis pedidos" : "Volver al catálogo"}</a>
            </div>
        </section>
        ${puedeEnviar && destinos.length ? `<section class="tarjeta resumen-pedido" id="comprobante-pago">
            <h2>Registrar pago</h2>
            <p>${pago.motivo ? "Si ya pagaste, corrige el comprobante antes de enviar. Evita repetir el abono." : "Paga el monto exacto y envía tu comprobante."}</p>
            <form>
                <label>Destino de pago <select name="destinoId" required>${destinos.map((destino, i) =>
                    `<option value="${escapar(destino.id)}"${pago.destino_id === destino.id || (!pago.destino_id && !i) ? " selected" : ""}>${escapar(destino.banco || "Yape")} · ${escapar(destino.titular)}</option>`).join("")}</select></label>
                <div id="datos-destino-pago"></div>
                <label>Monto pagado (S/) <input name="monto" type="number" min="0.01" step="0.01" required></label>
                <label>Número de operación <input name="operacion" maxlength="64" inputmode="text"
                    value="${escapar(pago.operacion || "")}" required></label>
                <label>Comprobante (JPG o PNG, hasta 2 MB) <input name="comprobante" type="file" accept="image/png,image/jpeg" required></label>
                <button type="submit">Enviar comprobante</button>
                <p class="mensaje" role="status"></p>
            </form>
        </section>` : ""}
    </div>`;
    contenidoTienda.querySelector("#actualizar-pago").onclick = evento => {
        evento.currentTarget.disabled = true;
        mostrarResultadoPago();
    };
    const formulario = contenidoTienda.querySelector("#comprobante-pago form");
    if (!formulario) return;
    const selectorDestino = formulario.elements.destinoId;
    function mostrarDestino() {
        const destino = destinos.find(item => item.id === selectorDestino.value);
        const contenedor = formulario.querySelector("#datos-destino-pago");
        contenedor.innerHTML = destino.metodo === "YAPE_QR"
            ? `<img class="qr-pago" src="${escapar(API_URL)}/pagos-manuales/${encodeURIComponent(id)}/qr/${encodeURIComponent(destino.id)}" alt="QR de Yape">
                <p>Titular: ${escapar(destino.titular)}</p>`
            : `<p>Banco: ${escapar(destino.banco)} · Titular: ${escapar(destino.titular)}</p>
                <p>Cuenta: <strong>${escapar(destino.cuenta)}</strong></p>
                ${destino.cci ? `<p>CCI: <strong>${escapar(destino.cci)}</strong></p>` : ""}`;
    }
    selectorDestino.onchange = mostrarDestino;
    mostrarDestino();
    formulario.onsubmit = async evento => {
        evento.preventDefault();
        const mensaje = formulario.querySelector("[role=status]");
        const boton = formulario.querySelector("button");
        try {
            if (Number(formulario.elements.monto.value) !== Number(pedido.total_estimado)) {
                throw new Error("El monto debe coincidir con el total del pedido.");
            }
            const datos = new FormData(formulario);
            if (!/^[A-Z0-9]{4,32}$/i.test(datos.get("operacion").trim().replace(/[ -]/g, ""))) {
                throw new Error("Ingresa un número de operación válido.");
            }
            validarImagenPago(datos.get("comprobante"));
            boton.disabled = true;
            mensaje.textContent = "Enviando comprobante…";
            await enviarFormularioPago(`/pagos-manuales/${encodeURIComponent(id)}`, datos);
            await mostrarResultadoPago();
        } catch (error) {
            mensaje.textContent = error.message;
        } finally {
            boton.disabled = false;
        }
    };
}
