(() => {
    const ruta = "/admin/pagos-manuales";
    const lista = document.querySelector("#lista-pagos-manuales");
    const filtro = document.querySelector("#filtro-pagos-manuales");
    const anterior = document.querySelector("#pagos-anterior");
    const siguiente = document.querySelector("#pagos-siguiente");
    const destinos = document.querySelector("#destinos-pago-manual");
    const configuracion = document.querySelector("#configurar-pago-manual");
    const mensajeConfig = document.querySelector("#configuracion-pago-estado");
    let pagina = 0;
    let consulta = 0;

    function cuentaDestino(dato) {
        return [dato.banco, dato.titular, dato.cuenta && `Cuenta ${dato.cuenta}`, dato.cci && `CCI ${dato.cci}`]
            .filter(Boolean).map(escapar).join(" · ");
    }

    function urlApi(subruta) {
        return escapar(API_URL + ruta + subruta);
    }

    async function cargarDestinos() {
        const datos = await consultarAPI(ruta + "/destinos");
        destinos.innerHTML = datos.length ? `<ul>${datos.map(dato => `<li>
            ${escapar(metodosPagoManual[dato.metodo])} · ${cuentaDestino(dato)}
            ${dato.metodo === "YAPE_QR" ? `<a href="${urlApi("/destinos/" + encodeURIComponent(dato.id) + "/qr")}" target="_blank" rel="noopener">Ver QR</a>` : ""}
            <button type="button" class="secundario" data-desactivar="${escapar(dato.id)}">Desactivar</button>
        </li>`).join("")}</ul>` : "<p>Aún no hay destinos activos.</p>";
    }

    async function cargarPagos() {
        const actual = ++consulta;
        anterior.disabled = siguiente.disabled = true;
        try {
            const datos = await consultarAPI(`${ruta}?pendientes=${filtro.value}&pagina=${pagina}`);
            if (actual !== consulta) return;
            lista.innerHTML = datos.length ? datos.slice(0, 20).map(pago => `
                <article class="revision-pago-manual">
                    <h3><a href="detalle-pedido.html?id=${encodeURIComponent(pago.pedido_id)}">${escapar(pago.numero)}</a></h3>
                    <p>${escapar(metodosPagoManual[pago.metodo])} · ${dinero(pago.monto)} · ${escapar(pago.estado)}</p>
                    <p>${cuentaDestino(pago)}</p>
                    <p>Operación <strong>${escapar(pago.operacion)}</strong> · ${escapar(new Date(pago.registrado_en).toLocaleString("es-PE", {timeZone: "America/Lima"}))}</p>
                    <p><a href="${urlApi("/" + encodeURIComponent(pago.id) + "/comprobante")}" target="_blank" rel="noopener">Ver comprobante</a></p>
                    ${pago.motivo ? `<p>Motivo: ${escapar(pago.motivo)}</p>` : ""}
                    ${pago.operacion_devolucion ? `<p>Operación de devolución: ${escapar(pago.operacion_devolucion)}</p>` : ""}
                    ${pago.estado === "Pendiente" ? `<form data-revision="${escapar(pago.id)}">
                        <label>Monto abonado según la cuenta (S/) <input name="monto" type="number" min="0.01" step="0.01"></label>
                        <label>Motivo del rechazo <input name="motivo" maxlength="300"></label>
                        <div class="acciones">
                            <button type="submit" value="aprobar">Aprobar pago</button>
                            <button class="secundario peligro" type="submit" value="rechazar">Rechazar pago</button>
                        </div>
                        <p class="mensaje" role="status"></p>
                    </form>` : ""}
                    ${pago.estado === "Aprobado" && ["Pendiente", "Confirmado"].includes(pago.estado_pedido) ? `<details>
                        <summary>Registrar devolución y cancelar pedido</summary>
                        <p>Primero realiza la devolución en Yape o en el banco.</p>
                        <form data-devolucion="${escapar(pago.id)}">
                            <label>Monto devuelto (S/) <input name="monto" type="number" min="0.01" step="0.01" required></label>
                            <label>Operación de devolución <input name="operacion" maxlength="64" required></label>
                            <button type="submit" class="secundario peligro">Registrar devolución</button>
                            <p class="mensaje" role="status"></p>
                        </form>
                    </details>` : ""}
                </article>`).join("") : "<p>No hay comprobantes en esta página.</p>";
            anterior.disabled = pagina === 0;
            siguiente.disabled = datos.length <= 20;
            document.querySelector("#pagos-pagina").textContent = `Página ${pagina + 1}`;
        } catch (error) {
            if (actual === consulta) lista.textContent = error.message;
        }
    }

    lista.onsubmit = async evento => {
        evento.preventDefault();
        const formulario = evento.target;
        if (formulario.dataset.devolucion) {
            if (!confirm("¿Confirmas que ya devolviste el dinero al cliente? El pedido se cancelará.")) return;
            const boton = formulario.querySelector("button");
            boton.disabled = true;
            try {
                await modificarAPI(ruta + "/" + encodeURIComponent(formulario.dataset.devolucion) + "/devolucion", "PATCH", {
                    monto: formulario.elements.monto.value,
                    operacion: formulario.elements.operacion.value.trim()
                });
                avisar("Devolución registrada y pedido cancelado.");
                await cargarPagos();
            } catch (error) {
                formulario.querySelector("[role=status]").textContent = error.message;
            } finally {
                boton.disabled = false;
            }
            return;
        }
        const aprobar = evento.submitter?.value === "aprobar";
        if (!evento.submitter) return;
        const monto = formulario.elements.monto.value;
        const motivo = formulario.elements.motivo.value.trim();
        const mensaje = formulario.querySelector("[role=status]");
        if (aprobar && (!monto || Number(monto) <= 0)) {
            mensaje.textContent = "Ingresa el monto que realmente figura abonado.";
            return;
        }
        if (!aprobar && !motivo) {
            mensaje.textContent = "Indica el motivo para que el cliente pueda corregirlo.";
            return;
        }
        if (aprobar && !confirm("¿Confirmas que verificaste este abono en la cuenta receptora?")) return;
        const botones = [...formulario.querySelectorAll("button")];
        botones.forEach(boton => boton.disabled = true);
        try {
            await modificarAPI(ruta + "/" + encodeURIComponent(formulario.dataset.revision) + "/revision",
                "PATCH", {aprobar, monto: aprobar ? monto : null, motivo: aprobar ? null : motivo});
            avisar(aprobar ? "Pago aprobado. Ya puedes confirmar el pedido." : "Pago rechazado.");
            await cargarPagos();
        } catch (error) {
            mensaje.textContent = error.message;
        } finally {
            botones.forEach(boton => boton.disabled = false);
        }
    };

    configuracion.elements.metodo.onchange = () => {
        const yape = configuracion.elements.metodo.value === "YAPE_QR";
        document.querySelector("#archivo-qr-admin").hidden = !yape;
        document.querySelector("#cuenta-pago-manual").hidden = yape;
        configuracion.elements.qr.disabled = !yape;
        configuracion.elements.qr.required = yape;
        for (const campo of ["banco", "cuenta", "cci"]) {
            configuracion.elements[campo].disabled = yape;
            configuracion.elements[campo].required = !yape && campo !== "cci";
        }
    };
    configuracion.elements.metodo.onchange();
    configuracion.onsubmit = async evento => {
        evento.preventDefault();
        const boton = configuracion.querySelector("button");
        try {
            const datos = new FormData(configuracion);
            if (datos.get("metodo") === "YAPE_QR") {
                validarImagenPago(datos.get("qr"));
            } else {
                const cuenta = datos.get("cuenta").replace(/[ -]/g, "");
                const cci = datos.get("cci").replace(/[ -]/g, "");
                if (!/^\d{6,24}$/.test(cuenta) || !/^(\d{20})?$/.test(cci)) {
                    throw new Error("Revisa el número de cuenta y el CCI de 20 dígitos.");
                }
            }
            boton.disabled = true;
            await enviarFormularioPago(ruta + "/destinos", datos);
            configuracion.reset();
            configuracion.elements.metodo.onchange();
            mensajeConfig.textContent = "Destino guardado.";
            await cargarDestinos();
        } catch (error) {
            mensajeConfig.textContent = error.message;
        } finally {
            boton.disabled = false;
        }
    };
    destinos.onclick = async evento => {
        const boton = evento.target.closest("[data-desactivar]");
        if (!boton || !confirm("¿Dejar de ofrecer este destino para los nuevos pedidos?")) return;
        boton.disabled = true;
        try {
            await modificarAPI(ruta + "/destinos/" + encodeURIComponent(boton.dataset.desactivar) + "/desactivar", "PATCH");
            await cargarDestinos();
        } catch (error) {
            mensajeConfig.textContent = error.message;
        } finally {
            boton.disabled = false;
        }
    };
    filtro.onchange = () => { pagina = 0; cargarPagos(); };
    anterior.onclick = () => { if (pagina > 0) { pagina--; cargarPagos(); } };
    siguiente.onclick = () => { pagina++; cargarPagos(); };
    cargarDestinos().catch(error => { destinos.textContent = error.message; });
    cargarPagos();
})();
