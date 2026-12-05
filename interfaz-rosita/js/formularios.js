function montarFormulario(cuerpo, regreso, texto = "Guardar") {
  contenidoAdmin.innerHTML = '<form class="tarjeta formulario">' + cuerpo +
    '<div class="acciones"><button>' + texto + '</button>' +
    enlaceAdmin(regreso + '.html',"Volver","boton secundario") + '</div></form>';
  return contenidoAdmin.querySelector("form");
}

function sinRegistro(clave) {
  contenidoAdmin.innerHTML = '<div class="tarjeta"><p>El registro no está disponible.</p>' +
    enlaceAdmin(clave + ".html","Volver al listado","boton") + '</div>';
}

async function prepararImagenTienda(archivo) {
  if (!archivo?.size) return "";
  if (!["image/png", "image/jpeg", "image/webp"].includes(archivo.type)) {
    throw new Error("Elige una imagen PNG, JPG o WebP.");
  }
  if (archivo.size > 15_000_000) {
    throw new Error("Elige una imagen de hasta 15 MB.");
  }

  let imagen = archivo;
  if (archivo.size > 600_000) {
    const foto = await createImageBitmap(archivo).catch(() => {
      throw new Error("No se pudo abrir la imagen seleccionada.");
    });
    try {
      const lienzo = document.createElement("canvas");
      const contexto = lienzo.getContext("2d");
      for (const anchoMaximo of [1920, 1440, 1080]) {
        const escala = Math.min(1, anchoMaximo / Math.max(foto.width, foto.height));
        lienzo.width = Math.max(1, Math.round(foto.width * escala));
        lienzo.height = Math.max(1, Math.round(foto.height * escala));
        contexto.drawImage(foto, 0, 0, lienzo.width, lienzo.height);
        imagen = await new Promise(resolver => lienzo.toBlob(resolver, "image/webp", 0.9));
        if (imagen && imagen.size <= 600_000) break;
      }
    } finally {
      foto.close();
    }
    if (!imagen || imagen.size > 600_000) throw new Error("No se pudo optimizar la imagen. Prueba con otra foto.");
  }

  return new Promise((resolver, rechazar) => {
    const lector = new FileReader();
    lector.onload = () => resolver(lector.result);
    lector.onerror = () => rechazar(new Error("No se pudo leer la imagen."));
    lector.readAsDataURL(imagen);
  });
}

async function formularioProducto(producto = {}) {
  const editar = producto.id != null;
  let categorias;
  try {
    categorias = (await obtenerCategoriasAdmin()).filter(c => c.activo);
  } catch (error) {
    console.error(error);
    sinRegistro("productos");
    avisar("No se pudieron recuperar las categorías.");
    return;
  }
  const opcionesCategoria = '<option value="">Seleccionar categoría</option>' +
    categorias.map(c => `<option value="${c.id}" ${c.id === producto.categoriaId ? "selected" : ""}>${escapar(c.nombre)}</option>`).join("");
  const avisoCategoria = editar && !categorias.some(c => c.id === producto.categoriaId)
    ? '<p class="mensaje">La categoría actual está inactiva. Selecciona una categoría activa para guardar.</p>' : '';
  const formulario = montarFormulario('<h2>Datos del producto</h2>' +
    campo("Nombre", "nombre", "text", producto.nombre || "") +
    '<label>Categoría<select name="categoriaId" required>' + opcionesCategoria + '</select></label>' + avisoCategoria +
    '<label>Descripción<textarea name="descripcion">' + escapar(producto.descripcion || "") + '</textarea></label><div class="campos">' +
    campo("Precio (S/)", "precio", "number", producto.precio ?? "", "required min=0.01 step=0.01") +
    campo("Stock", "stock", "number", producto.stock ?? 0, "required min=0 step=1") +
    campo("Stock mínimo", "minimo", "number", producto.minimo ?? 5, "required min=0 step=1") +
    campo("Vencimiento", "vencimiento", "date", producto.vencimiento || "", "") + '</div>' +
    '<img class="foto-tienda" data-vista-imagen alt="Vista previa del producto"' +
    (producto.imagen ? ' src="' + escapar(producto.imagen) + '"' : ' hidden') + '>'  +
    '<label>Imagen del producto<input type="file" name="imagen" accept="image/png,image/jpeg,image/webp"></label>' +
    '<p class="mensaje">Imagen opcional: JPG, PNG o WebP de hasta 2 MB.</p>',
    "productos", editar ? "Guardar cambios" : "Guardar producto");
  const boton = formulario.querySelector('.acciones button');
  let ocupado = false;
  const selectorImagen = formulario.elements.imagen;
  const vistaImagen = formulario.querySelector("[data-vista-imagen]");
  let urlTemporal = null;
  let referenciaSubida = null;

  selectorImagen.addEventListener("change", () => {
    referenciaSubida = null;
    if (urlTemporal) URL.revokeObjectURL(urlTemporal);
    urlTemporal = null;
    const archivo = selectorImagen.files[0];
    if (archivo && (!archivo.size || archivo.size > 2 * 1024 * 1024 ||
        !["image/jpeg", "image/png", "image/webp"].includes(archivo.type))) {
      selectorImagen.value = "";
      avisar("Elige una imagen JPG, PNG o WebP de hasta 2 MB.");
    }
    if (selectorImagen.files[0]) {
      urlTemporal = URL.createObjectURL(selectorImagen.files[0]);
      vistaImagen.src = urlTemporal;
      vistaImagen.hidden = false;
    } else if (producto.imagen) {
      vistaImagen.src = producto.imagen;
      vistaImagen.hidden = false;
    } else {
      vistaImagen.removeAttribute("src");
      vistaImagen.hidden = true;
    }
  });
  formulario.onsubmit = async evento => {
    evento.preventDefault();
    if (ocupado || !formulario.reportValidity()) return;
    const f = formulario.elements;
    const datos = {
      categoriaId: Number(f.categoriaId.value),
      nombre: f.nombre.value.trim(),
      descripcion: f.descripcion.value.trim() || null,
      precio: f.precio.valueAsNumber,
      minimo: f.minimo.valueAsNumber,
      imagen: producto.imagenOriginal ?? null,
      vencimiento: f.vencimiento.value || null
    };
    datos.stock = f.stock.valueAsNumber;
    if (!datos.nombre || !categorias.some(c => c.id === datos.categoriaId) ||
        !Number.isFinite(datos.precio) || datos.precio <= 0 ||
        !Number.isInteger(datos.minimo) || datos.minimo < 0 ||
        !Number.isInteger(datos.stock) || datos.stock < 0) {
      return avisar("Verifica el nombre, categoría, precio y existencias.");
    }
    ocupado = true;

    boton.disabled = true;
    selectorImagen.disabled = true;
    let subiendo = false;
    boton.textContent = "Guardando...";
    try {
      const archivo = selectorImagen.files[0];
      if (archivo) {
        if (!referenciaSubida) {
          subiendo = true;
          boton.textContent = "Subiendo imagen...";
          referenciaSubida = await subirImagenProducto(archivo);
          subiendo = false;
        }
        datos.imagen = referenciaSubida;
      }
      boton.textContent = "Guardando...";
      if (editar) await actualizarProducto(producto.id, datos);
      else await registrarProducto(datos);
      location.href = "productos.html";
    } catch (error) {
      console.error("Error al guardar producto:", error);
      if (error.status === 409) avisar("Producto duplicado o categoría inactiva.");
      else if (error.status === 400) avisar("Verifica los datos ingresados.");
      else if (error.status === 403 || error.status === 401) avisar("Acceso denegado. Verifica tu sesión.");
      else if (subiendo) avisar("No se pudo confirmar la subida de la imagen. Verifica el archivo y la conexión.");
      else if (error.status === 404) avisar("El producto o categoría ya no está disponible.");
      else avisar("No se pudo confirmar el guardado. Revisa el inventario antes de reintentar.");
    } finally {
      ocupado = false;
      boton.disabled = false;
      selectorImagen.disabled = false;
      boton.textContent = editar ? "Guardar cambios" : "Guardar producto";
    }
  };
}

async function editarProductoReal() {
  const id = parametros.get("id");
  if (!id || !/^\d+$/.test(id) || Number(id) <= 0) return sinRegistro("productos");
  try {
    const producto = await obtenerProductoPorId(id);
    await formularioProducto(producto);
  } catch (error) {
    console.error("Error al consultar producto:", error);
    sinRegistro("productos");
    avisar("No se pudo recuperar el producto.");
  }
}

function formularioUsuario(usuario = {}) {
  const formulario = montarFormulario('<h2>' + (usuario.id ? "Datos de la cuenta" : "Nueva cuenta de administrador") +
    '</h2><div class="formulario">' + campo("Correo electrónico","correo","email",usuario.correo) +
    campo(usuario.id ? "Nueva contraseña" : "Contraseña","clave","password","",usuario.id ? "minlength=8" : "required minlength=8") +
    selector("Estado","estado",["Activo","Inactivo"],usuario.estado) + '</div>',"usuarios");
  formulario.classList.add("formulario-cuenta");
  formulario.onsubmit = async evento => {
    evento.preventDefault();
    const {correo, estado, clave} = datoFormulario(formulario);
    evento.submitter.disabled = true;
    try {
      await modificarAPI(usuario.id ? "/usuarios/" + usuario.id : "/usuarios", usuario.id ? "PUT" : "POST",
        {correo, activo: estado === "Activo", password: clave || null});
      location.href = "usuarios.html";
    } catch (error) {
      avisar(error.message);
    } finally {
      evento.submitter.disabled = false;
    }
  };
}

// ==========================================
// VENTAS REALES - SPRING BOOT
// ==========================================
function formularioVentaReal(venta = null, detalles = []) {
  const editar = venta !== null;
  const anteriores = new Map();
  for (const d of detalles) {
    const previo = anteriores.get(d.productoId);
    anteriores.set(d.productoId, {
      id: d.productoId, nombre: d.nombreProducto,
      precio: d.precioUnitario, cantidad: (previo?.cantidad || 0) + d.cantidad
    });
  }
  const productos = leerProductosAdmin().filter(p =>
    anteriores.has(p.id) || (p.activo && p.categoriaActiva && !p.eliminado && p.stock > 0)
  ).map(p => ({...p, disponible: p.activo && p.categoriaActiva && !p.eliminado,
    precio: anteriores.get(p.id)?.precio ?? p.precio,
    nombre: anteriores.get(p.id)?.nombre ?? p.nombre}));
  for (const anterior of anteriores.values()) {
    if (!productos.some(p => p.id === anterior.id)) {
      productos.push({...anterior, stock: 0, disponible: false});
    }
  }
  function limiteProducto(p) {
    return (anteriores.get(p.id)?.cantidad || 0) + (p.disponible ? p.stock : 0);
  }
  const metodos = ["Efectivo", "Yape", "Plin", "Tarjeta", "Otro"];
  const pagoInicial = metodos.find(m => m.toUpperCase() === venta?.metodoPago) || "Efectivo";
  const formulario = montarFormulario(
    '<section class="bloque-operacion"><h2>Datos de la venta</h2>' +
    selector("Método de pago", "pago", metodos, pagoInicial) +
    '</section><section class="bloque-operacion"><h2>Productos de la venta</h2>' +
    '<div class="lista-lineas"></div><button type="button" class="secundario" data-linea>Agregar producto</button></section>' +
    '<div id="vista-previa"></div><p class="mensaje">Total referencial. El servidor valida precios, stock disponible e IGV.</p>',
    "ventas", editar ? "Guardar cambios" : "Registrar venta");
  const lista = formulario.querySelector(".lista-lineas");
  const boton = formulario.querySelector(".acciones button");
  let ocupado = false;
  let resultadoIncierto = false;

  function obtenerLineas() {
    return Array.from(lista.querySelectorAll(".linea")).map(fila => {
      const producto = productos.find(p => p.id === Number(fila.querySelector("select").value));
      const cantidad = fila.querySelector("input").valueAsNumber;
      return producto && Number.isSafeInteger(cantidad) && cantidad > 0
        ? {id: producto.id, nombre: producto.nombre, precio: producto.precio, cantidad} : null;
    });
  }
  function actualizar() {
    const lineas = obtenerLineas().filter(Boolean);
    formulario.querySelector("#vista-previa").innerHTML = tablaLineas(lineas) +
      '<p><strong>Total estimado: ' + dinero(subtotal(lineas)) + '</strong></p>';
  }
  function agregarLinea(linea = {}) {
    const fila = document.createElement("div");
    fila.className = "linea";
    fila.innerHTML = '<label>Producto<select required><option value="">Seleccionar</option>' +
      productos.map(p => '<option value="' + p.id + '">' + escapar(p.nombre) +
        ' — ' + dinero(p.precio) + ' (máximo referencial: ' + limiteProducto(p) + ')</option>').join("") +
      '</select></label>' + campo("Cantidad", "cantidad", "number", linea.cantidad ?? 1, "required min=1 step=1") +
      '<button type="button" class="secundario peligro">Quitar</button>';
    fila.querySelector("button").onclick = () => { if (!ocupado) { fila.remove(); actualizar(); } };
    if (linea.id != null) fila.querySelector("select").value = String(linea.id);
    lista.append(fila);
    actualizar();
  }
  formulario.addEventListener("input", actualizar);
  formulario.querySelector("[data-linea]").onclick = () => { if (!ocupado) agregarLinea(); };
  if (editar) anteriores.forEach(linea => agregarLinea(linea));
  else agregarLinea();
  if (!productos.length) boton.disabled = true;

  formulario.onsubmit = async evento => {
    evento.preventDefault();
    if (ocupado || resultadoIncierto || !formulario.reportValidity()) return;
    const lineas = obtenerLineas();
    if (!lineas.length || lineas.some(l => !l)) return avisar("Agrega productos y cantidades válidas.");
    const cantidades = new Map();
    for (const linea of lineas) {
      const cantidad = (cantidades.get(linea.id) || 0) + linea.cantidad;
      if (!Number.isSafeInteger(cantidad) || cantidad > limiteProducto(productos.find(p => p.id === linea.id))) {
        return avisar("Stock insuficiente para " + linea.nombre + ".");
      }
      cantidades.set(linea.id, cantidad);
    }
    const datos = {
      metodoPago: formulario.elements.pago.value.toUpperCase(),
      detalles: Array.from(cantidades, ([productoId, cantidad]) => ({productoId, cantidad}))
    };
    if (!confirm((editar ? "¿Guardar cambios por un total estimado de " : "¿Registrar esta venta por un total estimado de ") + dinero(subtotal(lineas)) + "?")) return;
    ocupado = true;
    const controles = Array.from(formulario.querySelectorAll("input, select, button")).filter(c => !c.disabled);
    controles.forEach(c => c.disabled = true);
    boton.textContent = editar ? "Guardando..." : "Registrando...";
    try {
      const guardada = editar ? await actualizarVenta(venta.id, datos) : await registrarVenta(datos);
      resultadoIncierto = true; // No permitir otro envío tras el éxito.
      location.replace("detalle-venta.html?id=" + encodeURIComponent(guardada.id));
    } catch (error) {
      console.error("Error al guardar venta:", error);
      if (error.status === 409) avisar("Stock disponible insuficiente o producto no disponible. Actualiza la página.");
      else if (error.status === 400 || error.status === 404) avisar("Verifica los productos y cantidades.");
      else if (error.status === 401 || error.status === 403) avisar("Acceso denegado. Verifica tu sesión.");
      else {
        resultadoIncierto = true;
        avisar("No se pudo confirmar la venta. Revisa el historial antes de intentar otra vez.");
      }
    } finally {
      ocupado = false;
      controles.forEach(c => c.disabled = false);
      boton.disabled = resultadoIncierto;
      boton.textContent = resultadoIncierto ? "Revisar historial" : (editar ? "Guardar cambios" : "Registrar venta");
    }
  };
}

async function editarVentaReal() {
  const id = parametros.get("id");
  if (!id || !/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(id)) return sinRegistro("ventas");
  try {
    const [venta, detalles] = await Promise.all([obtenerVentaPorId(id), obtenerDetallesVenta(id)]);
    if (venta.origen !== "Presencial" || venta.pedidoId || venta.metodoPago === "MERCADO_PAGO") {
      sinRegistro("ventas");
      return avisar("Esta venta no se puede editar directamente.");
    }
    const precios = new Map();
    for (const d of detalles) {
      if (!Number.isSafeInteger(d.productoId) || (precios.has(d.productoId) && precios.get(d.productoId) !== d.precioUnitario)) {
        sinRegistro("ventas");
        return avisar("Los detalles de esta venta requieren revisión antes de editar.");
      }
      precios.set(d.productoId, d.precioUnitario);
    }
    if (!detalles.length) return sinRegistro("ventas");
    formularioVentaReal(venta, detalles);
  } catch (error) {
    console.error("Error al consultar venta:", error);
    sinRegistro("ventas");
    avisar("No se pudo recuperar la venta.");
  }
}

async function mostrarDetalleVentaReal() {
  const id = parametros.get("id");
  if (!id || !/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(id)) return sinRegistro("ventas");
  try {
    const [venta, detalles] = await Promise.all([obtenerVentaPorId(id), obtenerDetallesVenta(id)]);
    const datos = [["Código", venta.id], ["Fecha", new Date(venta.creadoEn).toLocaleString("es-PE", {timeZone: "America/Lima"})],
      ["Método de pago", venta.metodoPago], ["Origen", venta.origen]];
    const resumen = [["Subtotal sin IGV", venta.subtotalSinIgv], ["IGV (" + venta.tasaIgv + "%)", venta.igv], ["Delivery", venta.costoDelivery]];
    contenidoAdmin.innerHTML = '<section class="tarjeta"><h2>Información general</h2><dl class="rejilla datos-registro">' +
      datos.map(([titulo, valor]) => '<div><dt>' + titulo + '</dt><dd>' + escapar(valor || "—") + '</dd></div>').join("") +
      '</dl></section><section class="tarjeta resultados"><h2>Productos vendidos</h2>' +
      tabla(["Producto", "Cantidad", "Precio unitario", "Subtotal"], detalles.map(d => [escapar(d.nombreProducto), d.cantidad, dinero(d.precioUnitario), dinero(d.subtotal)])) +
      '<dl class="resumen-admin">' + resumen.map(([titulo, valor]) => '<div><dt>' + titulo + '</dt><dd>' + dinero(valor) + '</dd></div>').join("") +
      '<div class="total"><dt>Total</dt><dd>' + dinero(venta.total) + '</dd></div></dl>' +
      enlaceAdmin("ventas.html", "Volver al listado", "boton secundario") + '</section>';
  } catch (error) {
    console.error("Error al consultar venta:", error);
    sinRegistro("ventas");
    avisar("No se pudo recuperar la venta o sus detalles.");
  }
}

function formularioOperacion(clave, registro = {}) {
  if (clave === "ventas") return formularioVentaReal();
  const pedido = clave === "pedidos";
  const productos = leerDatos("productos");
  const camposPedido = pedido ? campo("Nombre del cliente","cliente","text",registro.cliente) +
    campo("Teléfono","telefono","tel",registro.telefono) + selector("Tipo de entrega","entrega",entregas,registro.entrega) +
    campo("Dirección de entrega","direccion","text",registro.direccion,"") : "";
  const formulario = montarFormulario('<section class="bloque-operacion"><h2>' + (pedido ? "Información del cliente" : "Datos de la venta") +
    '</h2><div class="campos">' + camposPedido + selector("Método de pago","pago",pagos,registro.pago) +
    '</div>' + (pedido ? '<label>Observaciones<textarea name="observaciones"></textarea></label>' : "") + '</section>' +
    '<section class="bloque-operacion"><h2>Productos ' + (pedido ? "del pedido" : "de la venta") +
    '</h2><div class="lista-lineas"></div><button class="secundario" type="button" data-linea>Agregar producto</button></section>' +
    '<div id="vista-previa"></div>', clave);
  const lista = formulario.querySelector(".lista-lineas");

  function obtenerLineas() {
    return Array.from(lista.querySelectorAll(".linea")).flatMap(fila => {
      const id = Number(fila.querySelector("select").value);
      const producto = productos.find(item => item.id === id) || registro.lineas?.find(item => item.id === id);
      const cantidad = fila.querySelector("input").valueAsNumber;
      return producto && cantidad > 0 ? [{id,nombre:producto.nombre,precio:producto.precio,cantidad}] : [];
    });
  }

  function actualizar() {
    const lineas = obtenerLineas();
    const entrega = formulario.elements.entrega?.value;
    if (pedido) formulario.elements.direccion.required = entrega === "Delivery";
    formulario.querySelector("#vista-previa").innerHTML = tablaLineas(lineas) +
      '<p><strong>Total ' + dinero(subtotal(lineas) + costoEntrega(entrega)) + '</strong></p>';
  }

  function agregarLinea(linea = {}) {
    const fila = document.createElement("div");
    fila.className = "linea";
    const disponibles = productos.some(item => item.id === linea.id) || !linea.id ? productos : [...productos,linea];
    fila.innerHTML = '<label>Producto<select required><option value="">Seleccionar</option>' +
      disponibles.map(item => '<option value="' + item.id + '"' + (item.id === linea.id ? ' selected' : '') + '>' +
        escapar(item.nombre) + '</option>').join("") + '</select></label>' +
      campo("Cantidad","cantidad","number",linea.cantidad ?? 1,"required min=1 step=1") +
      '<button class="secundario peligro" type="button">Quitar</button>';
    fila.querySelector("button").onclick = () => { fila.remove(); actualizar(); };
    lista.append(fila);
    actualizar();
  }

  formulario.addEventListener("input", actualizar);
  formulario.querySelector("[data-linea]").onclick = () => agregarLinea();
  (registro.lineas?.length ? registro.lineas : [{}]).forEach(agregarLinea);
  formulario.onsubmit = async evento => {
    evento.preventDefault();
    const lineas = obtenerLineas();
    if (!lineas.length) return avisar("Agrega al menos un producto.");
    evento.submitter.disabled = true;
    try {
      const datos = datosPedido(datoFormulario(formulario));
      datos.detalles = lineas.map(linea => ({productoId: linea.id, cantidad: linea.cantidad}));
      const pedido = await modificarAPI("/pedidos", "POST", datos);
      location.href = "detalle-pedido.html?id=" + encodeURIComponent(pedido.id);
    } catch (error) {
      avisar(error.message);
    } finally {
      evento.submitter.disabled = false;
    }
  };
}

async function mostrarDetallePedidoAdmin() {
  try {
    const id = encodeURIComponent(new URLSearchParams(location.search).get("id") || "");
    if (!id) return sinRegistro("pedidos");
    const [registro, detalles] = await Promise.all([
      consultarAPI("/pedidos/" + id), consultarAPI("/pedidos/" + id + "/detalles")
    ]);
    const pedido = normalizarPedido(registro);
    const datos = [["Código", pedido.numero || pedido.id], ["Fecha", pedido.fecha], ["Cliente", pedido.cliente],
      ["Teléfono", pedido.telefono], ["Método de pago", pedido.pago], ["Estado", pedido.estado],
      ["Entrega", pedido.entrega], ["Dirección", pedido.direccion], ["Observaciones", pedido.observaciones]];
    contenidoAdmin.innerHTML = '<section class="tarjeta"><h2>Información general</h2><dl class="rejilla datos-registro">' +
      datos.map(([titulo, valor]) => '<div><dt>' + titulo + '</dt><dd>' + escapar(valor || "—") + '</dd></div>').join("") +
      '</dl></section><section class="tarjeta resultados"><h2>Productos del pedido</h2>' + tablaLineas(normalizarLineas(detalles)) +
      '<p>Subtotal ' + dinero(pedido.subtotal) + ' · Delivery ' + dinero(pedido.costoDelivery) + '</p>' +
      '<p><strong>Total ' + dinero(pedido.total) + '</strong></p>' +
      enlaceAdmin("pedidos.html", "Volver al listado", "boton secundario") + '</section>';
  } catch (error) {
    sinRegistro("pedidos");
    avisar(error.message);
  }
}

function mostrarDatosTienda() {
  const tienda = leerDatos("tienda");
  const formulario = montarFormulario('<h2>Datos de la tienda</h2><div class="campos">' +
    campo("Nombre de la tienda","nombre","text",tienda.nombre) + campo("Dirección","direccion","text",tienda.direccion) +
    campo("Enlace de Google Maps","maps","url",tienda.maps,"") + campo("WhatsApp para pedidos","whatsapp","tel",tienda.whatsapp) +
    campo("Costo de delivery","costoDelivery","number",tienda.costoDelivery,"required min=0 step=0.01") +
    campo("Tasa de IGV (%)","tasaIgv","number",tienda.tasaIgv,"required min=0 max=100 step=0.01") +
    '</div><label>Imagen de la tienda<input name="imagen" type="file" accept="image/png,image/jpeg,image/webp"></label>',
    "panel","Guardar información");
  contenidoAdmin.classList.add("ficha-tienda");
  const foto = /^data:image\/(png|jpeg|webp);base64,/.test(tienda.imagen || "")
    ? tienda.imagen : "../../recursos/hero-minimarket-rosita.png";
  formulario.insertAdjacentHTML("beforeend", '<img class="foto-tienda" src="' + escapar(foto) + '" alt="Vista previa de la tienda">');
  const selectorImagen = formulario.elements.imagen;
  const vistaPrevia = formulario.querySelector(".foto-tienda");
  let imagenPreparada = Promise.resolve("");
  selectorImagen.onchange = async () => {
    const archivo = selectorImagen.files[0];
    const pendiente = prepararImagenTienda(archivo);
    imagenPreparada = pendiente;
    try {
      const seleccionada = await pendiente;
      if (imagenPreparada === pendiente) vistaPrevia.src = seleccionada || foto;
    } catch (error) {
      if (imagenPreparada === pendiente) {
        vistaPrevia.src = foto;
        avisar(error.message);
      }
    }
  };
  contenidoAdmin.insertAdjacentHTML("beforeend", '<aside class="tarjeta"><h2>Información publicada</h2><strong>' +
    escapar(tienda.nombre) + '</strong><p>' + escapar(tienda.direccion) + '</p><p>WhatsApp: ' + escapar(tienda.whatsapp) +
    '</p><a href="../tienda/inicio.html">Ver información en la tienda</a></aside>');
  formulario.onsubmit = async evento => {
    evento.preventDefault();
    const datos = datoFormulario(formulario);
    delete datos.imagen;
    const boton = formulario.querySelector(".acciones button");
    if (boton.disabled) return;
    boton.disabled = selectorImagen.disabled = true;
    try {
      const archivo = await imagenPreparada;
      datosAPI.tienda = await modificarAPI("/tienda", "PUT", {
        ...datos, imagen: archivo || tienda.imagen, costoDelivery: Number(datos.costoDelivery), tasaIgv: Number(datos.tasaIgv)
      });
      mostrarDatosTienda();
      avisar("Información publicada en la tienda.");
    } catch (error) {
      avisar(error.message);
    } finally {
      boton.disabled = selectorImagen.disabled = false;
    }
  };
}


// ==========================================
// LOGIN ADMINISTRATIVO REAL
// ==========================================

if (vistaAdmin === "login") {

    const formulario = montarFormulario(

        '<div>' +
        '<span class="etiqueta">ACCESO ADMINISTRATIVO</span>' +
        '<h2>Bienvenido de nuevo</h2>' +
        '<p class="mensaje">Ingresa tus credenciales administrativas.</p>' +
        '</div>' +

        campo("Correo electrónico", "correo", "email") +

        campo("Contraseña", "clave", "password", "", "required") +

        '<div>' +
        '<button class="secundario" type="button" data-clave>' +
        'Mostrar contraseña</button>' +
        '</div>',

        "../tienda/inicio",
        "Iniciar sesión"
    );

    mostrarClave(formulario);

    formulario.onsubmit = async evento => {

        evento.preventDefault();

        const correo = formulario.elements.correo.value.trim();
        const password = formulario.elements.clave.value;

        const boton = formulario.querySelector(
            ".acciones button"
        );

        if (!correo || !password) {

            avisar("Ingresa tu correo y contraseña.");
            return;
        }

        boton.disabled = true;
        boton.textContent = "Verificando...";

        try {

            // Autenticacion real con Spring Boot
            const respuesta = await iniciarSesionAdmin(
                correo,
                password
            );

            if (respuesta.exitoso && respuesta.rol === "ADMIN") {

                // Verificar que la sesion se mantiene
                const sesion = await consultarSesionAdmin();

                if (sesion.exitoso && sesion.rol === "ADMIN") {

                    formulario.reset();

                    location.replace("panel.html");
                    return;
                }
            }

            avisar("No se pudo iniciar sesión.");

        } catch (error) {

            if (error.status === 401) {

                avisar("Correo o contraseña incorrectos.");

            } else if (error.status === 403) {

                avisar("Acceso denegado. Intenta nuevamente.");

            } else {

                avisar("No se pudo conectar con el servidor.");

                console.error("Error de autenticación:", error);
            }

        } finally {

            formulario.elements.clave.value = "";

            boton.disabled = false;
            boton.textContent = "Iniciar sesión";
        }
    };
}

if (vistaAdmin === "tienda") mostrarDatosTienda();

const formulariosAdmin = {
  "agregar-producto": () => formularioProducto(),
  "editar-producto": () => editarProductoReal(),
  "agregar-usuario": () => formularioUsuario(),
  "editar-usuario": async () => {
    const id = new URLSearchParams(location.search).get("id");
    if (!/^\d+$/.test(id || "")) return sinRegistro("usuarios");
    try {
      const usuario = await consultarAPI("/usuarios/" + encodeURIComponent(id));
      formularioUsuario({...usuario, estado: usuario.activo ? "Activo" : "Inactivo"});
    } catch (error) {
      sinRegistro("usuarios");
      avisar(error.message);
    }
  },
  "agregar-venta": () => formularioVentaReal(),
  "editar-venta": () => editarVentaReal(),
  "detalle-venta": () => mostrarDetalleVentaReal(),
  "agregar-pedido": () => formularioOperacion("pedidos"),
  "form-pedido": () => formularioOperacion("pedidos"),
  "detalle-pedido": mostrarDetallePedidoAdmin
};
const configuracionFormulario = formulariosAdmin[vistaAdmin];
if (typeof configuracionFormulario === "function") configuracionFormulario();
