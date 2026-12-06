const contenidoAdmin = document.querySelector("#contenido");
const vistaAdmin = contenidoAdmin.dataset.vista;
const modulos = [
  ["productos","Inventario","Productos, categorías y existencias"],
  ["ventas","Ventas","Registro e historial de ventas presenciales"],
  ["pedidos","Pedidos","Seguimiento de pedidos de clientes"],
  ["pagos-manuales","Pagos manuales","Revisión de comprobantes y configuración de Yape y transferencias"],
  ["dashboard-ventas","Dashboard de ventas","Indicadores de ventas presenciales"],
  ["dashboard-pedidos","Dashboard de pedidos","Indicadores y estados de pedidos"],
  ["reportes","Reportes","Descargas por rango de fechas"],
  ["usuarios","Usuarios","Cuentas de administrador"],
  ["tienda","Información de la tienda","Dirección y datos publicados"]
];
const nombresRegistro = {productos:"producto", ventas:"venta", pedidos:"pedido", usuarios:"usuario"};
const iconosAdmin = {
  panel:"⌂", productos:"▦", ventas:"◈", pedidos:"☷", "dashboard-ventas":"▥",
  "dashboard-pedidos":"▤", reportes:"▧", usuarios:"♙", tienda:"◇", "pagos-manuales":"◈"
};
const botonMenu = document.querySelector(".boton-menu");
if (botonMenu) {
  const lateral = botonMenu.closest(".lateral");
  lateral.dataset.menu = "cerrado";
  botonMenu.onclick = () => {
    const abierto = lateral.dataset.menu === "abierto";
    lateral.dataset.menu = abierto ? "cerrado" : "abierto";
    botonMenu.setAttribute("aria-expanded", String(!abierto));
  };
  const modulo = ({producto:"productos",venta:"ventas",pedido:"pedidos",usuario:"usuarios"})[vistaAdmin.split("-").at(-1)];
  lateral.querySelectorAll("nav a").forEach(enlace => {
    const ruta = enlace.getAttribute("href").replace(".html","");
    enlace.insertAdjacentHTML("afterbegin", iconoAdmin(ruta));
    if (modulo === ruta) enlace.setAttribute("aria-current","location");
  });
}

function iconoAdmin(ruta) {
  return '<span class="icono-menu" aria-hidden="true">' + iconosAdmin[ruta] + '</span>';
}

function tarjetaIndicador(titulo, valor) {
  return '<div class="tarjeta indicador"><span>' + titulo + '</span><strong>' + valor + '</strong></div>';
}

function enlaceAdmin(url, texto, clase = "") {
  return '<a class="' + clase + '" href="' + url + '">' + texto + '</a>';
}

function totalRegistro(registro) {
  if (registro.total !== undefined) return Number(registro.total);
  return subtotal(registro.lineas) + costoEntrega(registro.entrega);
}

function fechas() {
  return campo("Desde","desde","date","","") + campo("Hasta","hasta","date","","");
}

function filtrarFechas(registros, {desde, hasta}) {
  return registros.filter(registro => {
    const fecha = registro.creadoEn
      ? new Intl.DateTimeFormat("sv-SE", {
          timeZone: "America/Lima", year: "numeric", month: "2-digit", day: "2-digit"
        }).format(new Date(registro.creadoEn))
      : registro.fecha;
    return (!desde || fecha >= desde) && (!hasta || fecha <= hasta);
  });
}

function accionesRegistro(clave, registro) {

  if (clave === "ventas") {

    const id = encodeURIComponent(registro.id);

    const modificable =
      registro.origen === "Presencial" &&
      !registro.pedidoId &&
      registro.metodoPago !== "MERCADO_PAGO";

    const detalle = enlaceAdmin(
      "detalle-venta.html?id=" + id,
      "Ver detalle"
    );

    const editar = modificable
      ? enlaceAdmin(
          "editar-venta.html?id=" + id,
          "Editar"
        )
      : "";

    const eliminar = modificable
      ? '<button type="button" class="secundario peligro" ' +
        'data-eliminar="' + escapar(registro.id) + '">' +
        'Eliminar</button>'
      : "";

    return '<div class="acciones">' +
      detalle + editar + eliminar + '</div>';
  }

  if (clave === "pedidos") {
    const transiciones = {
      Pendiente: [["confirmar", "Confirmar"], ["cancelar", "Cancelar"]],
      Confirmado: [["atender", "Atender"], ["cancelar", "Cancelar"]]
    };
    return '<div class="acciones">' + enlaceAdmin("detalle-pedido.html?id=" + encodeURIComponent(registro.id), "Ver detalle") +
      (transiciones[registro.estado] || []).map(([accion, texto]) =>
        '<button type="button" class="secundario" data-pedido="' + escapar(registro.id) +
        '" data-transicion="' + accion + '">' + texto + '</button>').join("") + '</div>';
  }
  const tipo = nombresRegistro[clave];
  if (clave === "usuarios") {
    const id = encodeURIComponent(registro.id);
    const propia = registro.correo.toLowerCase() === correoAdminActual?.toLowerCase();
    return '<div class="acciones">' + enlaceAdmin("editar-usuario.html?id=" + id, "Editar") +
      (propia ? "" : '<button type="button" class="secundario peligro" data-eliminar="' + id + '">Eliminar</button>') + '</div>';
  }
  const editar = clave === "pedidos" ? "" :
    enlaceAdmin(
      "editar-" + tipo + ".html?id=" + registro.id,
      "Editar"
    );

  const detalle = ["pedidos", "ventas"].includes(clave)
    ? enlaceAdmin(
        "detalle-" + tipo + ".html?id=" + registro.id,
        "Ver detalle"
      )
    : "";

  return '<div class="acciones">' + detalle + editar +
    '<button type="button" class="secundario peligro" ' +
    'data-eliminar="' + registro.id + '">Eliminar</button></div>';
}

const columnasAdmin = {
  productos: ["Producto","Categoría","Precio","Stock","Mínimo","Vencimiento","Disponibilidad","Catálogo","Acciones"],
  ventas: ["Código","Fecha","Subtotal sin IGV","IGV","Total","Método de pago","Origen","Acciones"],
  pedidos: ["Pedido","Cliente","Entrega","Pago","Total","Fecha","Estado","Acciones"],
  usuarios: ["ID","Correo electrónico","Estado","Acciones"]
};

function publicadoEnCatalogo(registro) {
  return registro.activo && registro.categoriaActiva && !registro.eliminado;
}

function botonCatalogo(registro) {
  const bloqueado = !registro.activo && !registro.categoriaActiva;
  const texto = registro.activo ? "Ocultar" : "Publicar";
  const estado = publicadoEnCatalogo(registro) ? "Publicado" :
    (!registro.categoriaActiva ? "Oculto: categoría inactiva" : "Oculto");
  return '<span class="estado">' + escapar(estado) + '</span> ' +
    '<button class="secundario" type="button" data-visible="' + registro.id + '"' +
    (bloqueado ? ' disabled title="Activa primero la categoría"' : '') +
    '>' + texto + '</button>';
}

function filaRegistro(clave, registro) {
  const estado = texto => '<span class="estado">' + escapar(texto) + '</span>';
  const acciones = accionesRegistro(clave, registro);
  if (clave === "productos") return [
    escapar(registro.nombre), escapar(registro.categoria), dinero(registro.precio), registro.stock,
    registro.minimo, escapar(registro.vencimiento || "—"),
    estado(registro.stock === 0 ? "Agotado" : registro.stock <= registro.minimo ? "Stock bajo" : "Disponible"),
    botonCatalogo(registro), acciones
  ];
  if (clave === "usuarios") return [registro.id, escapar(registro.correo), estado(registro.estado), acciones];
  if (clave === "ventas") {
    const fecha = new Date(registro.creadoEn).toLocaleString("es-PE", {
      timeZone: "America/Lima"
    });
    return [escapar(registro.id.slice(0, 8).toUpperCase()), escapar(fecha),
      dinero(registro.subtotalSinIgv), dinero(registro.igv), dinero(registro.total),
      escapar(registro.metodoPago), escapar(registro.origen), acciones];
  }
  const total = totalRegistro(registro);
  return [escapar(registro.numero || registro.id), escapar(registro.cliente), escapar(registro.entrega),
    escapar(registro.pago), dinero(total), escapar(registro.fecha), estado(registro.estado), acciones];
}

async function abrirCategorias(renderizar) {

  const ventana = document.createElement("dialog");

  ventana.innerHTML = `
    <div class="formulario">

      <h2>Gestión de categorías</h2>

      <form id="form-categoria">

        <input type="hidden" name="id">

        ${campo("Nombre de categoría", "nombre")}

        ${campo("Descripción", "descripcion", "text", "", "")}

        <div class="acciones">

          <button type="submit" id="guardar-categoria">
            Registrar categoría
          </button>

          <button type="button" class="secundario" id="limpiar-categoria">
            Limpiar
          </button>

        </div>

      </form>

      <h3>Categorías registradas</h3>

      <div id="lista-categorias">
        <p>Cargando categorías...</p>
      </div>

      <div class="acciones">
        <button type="button" class="secundario" id="cerrar-categorias">
          Cerrar
        </button>
      </div>

    </div>
  `;

  document.body.append(ventana);

  const formulario = ventana.querySelector("#form-categoria");
  const listado = ventana.querySelector("#lista-categorias");
  const botonGuardar = ventana.querySelector("#guardar-categoria");

  let categoriasAdmin = [];
  let ocupado = false;

  // Mostrar mensajes de error
  function mostrarError(error) {

    console.error("Error de categorías:", error);

    if (error.status === 409) {
      avisar("Ya existe una categoría con ese nombre.");
    } else if (error.status === 400) {
      avisar("Verifica los datos ingresados.");
    } else if (error.status === 403) {
      avisar("No tienes autorización para esta operación.");
    } else {
      avisar("No se pudo completar la operación.");
    }
  }

  // Listar todas las categorías
  async function listarCategorias() {

    categoriasAdmin = await obtenerCategoriasAdmin();

    categoriasAdmin.sort((a, b) => a.id - b.id);

    listado.innerHTML = tabla(
      ["ID", "Nombre", "Descripción", "Estado", "Acciones"],

      categoriasAdmin.map(categoria => [

        categoria.id,

        escapar(categoria.nombre),

        escapar(categoria.descripcion || "—"),

        '<span class="estado">' +
          (categoria.activo ? "Activa" : "Inactiva") +
        '</span>',

        `<div class="acciones">

          <button type="button"
                  class="secundario"
                  data-editar-categoria="${categoria.id}">
            Editar
          </button>

          <button type="button"
                  class="secundario"
                  data-estado-categoria="${categoria.id}">
            ${categoria.activo ? "Desactivar" : "Activar"}
          </button>

        </div>`

      ])
    );
  }

  // Actualizar datos y filtros del inventario
  async function actualizarInventario() {

    const cargado = await cargarInventarioReal();

    if (!cargado) {
      avisar("Cambio guardado, pero no se pudo actualizar el inventario.");
      return;
    }

    const filtro = contenidoAdmin.querySelector('[name="categoria"]');

    if (filtro) {

      const seleccion = filtro.value;

      filtro.replaceChildren(new Option("Todas", "Todas"));

      leerDatos("categorias").forEach(nombre => {
        filtro.add(new Option(nombre, nombre));
      });

      const existe = Array.from(filtro.options)
        .some(opcion => opcion.value === seleccion);

      filtro.value = existe ? seleccion : "Todas";
    }

    renderizar();
  }

  // Limpiar formulario
  function limpiarFormulario() {

    formulario.reset();

    formulario.elements.id.value = "";

    botonGuardar.textContent = "Registrar categoría";
  }

  ventana.querySelector("#limpiar-categoria").onclick = () => {
    if (!ocupado) limpiarFormulario();
  };

  // Registrar o actualizar
  formulario.onsubmit = async evento => {

    evento.preventDefault();

    if (ocupado) return;

    const id = formulario.elements.id.value;

    const datos = {
      nombre: formulario.elements.nombre.value.trim(),
      descripcion: formulario.elements.descripcion.value.trim() || null
    };

    if (!datos.nombre) {
      return avisar("Ingresa el nombre de la categoría.");
    }

    ocupado = true;
    botonGuardar.disabled = true;

    try {

      if (id) {

        await actualizarCategoria(id, datos);

        avisar("Categoría actualizada correctamente.");

      } else {

        await registrarCategoria(datos);

        avisar("Categoría registrada correctamente.");
      }

      limpiarFormulario();

      await listarCategorias();

      await actualizarInventario();

    } catch (error) {

      mostrarError(error);

    } finally {

      ocupado = false;
      botonGuardar.disabled = false;
    }
  };

  // Editar, activar o desactivar
  listado.onclick = async evento => {

    if (ocupado) return;

    const botonEditar = evento.target.closest("[data-editar-categoria]");

    const botonEstado = evento.target.closest("[data-estado-categoria]");

    if (!botonEditar && !botonEstado) return;

    ocupado = true;

    try {

      if (botonEditar) {

        const categoria = await obtenerCategoriaPorId(
          botonEditar.dataset.editarCategoria
        );

        formulario.elements.id.value = categoria.id;

        formulario.elements.nombre.value = categoria.nombre;

        formulario.elements.descripcion.value =
          categoria.descripcion || "";

        botonGuardar.textContent = "Guardar cambios";

        formulario.elements.nombre.focus();
      }

      if (botonEstado) {

        const id = Number(botonEstado.dataset.estadoCategoria);

        const categoria = categoriasAdmin.find(c => c.id === id);

        if (!categoria) return;

        const nuevoEstado = !categoria.activo;

        const accion = nuevoEstado ? "activar" : "desactivar";

        if (!confirm(`¿Deseas ${accion} la categoría "${categoria.nombre}"?`)) {
          return;
        }

        await cambiarEstadoCategoria(id, nuevoEstado);

        await listarCategorias();

        await actualizarInventario();

        avisar(
          nuevoEstado
            ? "Categoría activada correctamente."
            : "Categoría desactivada correctamente."
        );
      }

    } catch (error) {

      mostrarError(error);

    } finally {

      ocupado = false;
    }
  };

  // Cerrar ventana
  ventana.querySelector("#cerrar-categorias").onclick = () => {

    if (!ocupado) ventana.close();
  };

  ventana.oncancel = evento => {
    if (ocupado) evento.preventDefault();
  };

  ventana.onclose = () => ventana.remove();

  ventana.showModal();

  try {

    await listarCategorias();

  } catch (error) {

    listado.textContent = "No se pudieron cargar las categorías.";

    mostrarError(error);
  }
}


function abrirInventario(accion, renderizar) {

  // Gestion de categorias mediante Spring Boot
  if (accion === "categorias") {

    abrirCategorias(renderizar);

    return;
  }

  // Los movimientos se implementaran en el modulo de inventario
  if (accion === "movimiento") {

    avisar("El registro de movimientos todavía no está implementado.");

    return;
  }
}


function mostrarListado(clave) {
  const inventario = clave === "productos";
  const filtros = inventario ? campo("Buscar producto","buscar","search","","") +
    selector("Categoría","categoria",["Todas",...leerDatos("categorias")]) +
    selector("Catálogo","visible",["Todos","Publicados","Ocultos"]) +
    selector("Existencias","existencias",["Todas","Stock bajo","Agotados"]) :
    (clave === "usuarios" ? campo("Buscar correo","buscar","search","","") : fechas());
  const extras = inventario ? '<button type="button" class="secundario" data-inventario="categorias">Categorías</button>' +
    '<button type="button" class="secundario" data-inventario="movimiento">Registrar movimiento</button>' : "";
  const tituloListado = {productos:"Existencias",ventas:"Historial de ventas",pedidos:"Pedidos de clientes",usuarios:"Cuentas de administrador"};
  const accesoDashboard = ["ventas","pedidos"].includes(clave)
    ? enlaceAdmin("dashboard-" + clave + ".html","Ver indicadores","boton secundario") : "";
  contenidoAdmin.innerHTML = (inventario ? '<div class="rejilla encabezado" id="resumen-inventario"></div>' : "") +
    '<div class="encabezado acciones">' +
    enlaceAdmin("agregar-" + nombresRegistro[clave] + ".html","Nuevo " + nombresRegistro[clave],"boton") + extras +
    accesoDashboard + '</div><section class="tarjeta"><h2>' +
    (["ventas","pedidos"].includes(clave) ? "Filtrar por fechas" : "Filtros") +
    '</h2><form class="filtros">' + filtros + '<div class="acciones"><button>Filtrar</button>' +
    '<button class="secundario" type="reset">Limpiar filtros</button></div></form></section>' +
    '<section class="tarjeta resultados"><h2>' + tituloListado[clave] + '</h2><div id="resultados"></div></section>';

  const formulario = contenidoAdmin.querySelector("form");
  const resultados = contenidoAdmin.querySelector("#resultados");
  function renderizar() {
    const filtros = datoFormulario(formulario);
    let registros = filtrarFechas(leerDatos(clave), filtros);
    if (inventario) {
      const hoy = fechaActual();
      const limite = new Date(hoy + "T00:00:00Z");
      limite.setUTCDate(limite.getUTCDate() + 30);
      const vencen = registros.filter(item => item.vencimiento && item.vencimiento >= hoy && item.vencimiento <= limite.toISOString().slice(0,10));
      contenidoAdmin.querySelector("#resumen-inventario").innerHTML =
        tarjetaIndicador("Productos registrados", registros.length) +
        tarjetaIndicador("Vencen en 30 días", vencen.length) +
        tarjetaIndicador("Stock bajo o agotado", registros.filter(item => item.stock <= item.minimo).length);
    }
    const texto = (filtros.buscar || "").trim().toLowerCase();
    registros = registros.filter(registro => (registro.nombre || registro.correo || "").toLowerCase().includes(texto));
    if (inventario) registros = registros.filter(registro =>
      (filtros.categoria === "Todas" || registro.categoria === filtros.categoria) &&
      (filtros.visible === "Todos" || Boolean(publicadoEnCatalogo(registro)) === (filtros.visible === "Publicados")) &&
      (filtros.existencias === "Todas" || (filtros.existencias === "Agotados" ? registro.stock === 0 : registro.stock > 0 && registro.stock <= registro.minimo)));
    resultados.innerHTML = tabla(columnasAdmin[clave], registros.map(registro => filaRegistro(clave, registro)));
  }

  formulario.onsubmit = evento => { evento.preventDefault(); renderizar(); };
  formulario.onreset = () => setTimeout(renderizar, 0);
  contenidoAdmin.querySelectorAll("[data-inventario]").forEach(boton => {
    boton.onclick = () => abrirInventario(boton.dataset.inventario, renderizar);
  });
  let operacionProductoEnCurso = false;
  let operacionVentaEnCurso = false;

  resultados.onclick = async evento => {
    const boton = evento.target.closest("[data-eliminar],[data-visible],[data-transicion]");
    if (!boton) return;

    if (clave === "usuarios") {
      const usuario = datosAPI.usuarios.find(item => String(item.id) === boton.dataset.eliminar);
      if (!usuario || boton.disabled || !confirm(`¿Eliminar la cuenta ${usuario.correo}?`)) return;
      boton.disabled = true;
      try {
        await modificarAPI("/usuarios/" + encodeURIComponent(usuario.id), "DELETE");
        datosAPI.usuarios = datosAPI.usuarios.filter(item => item.id !== usuario.id);
        renderizar();
        avisar("Cuenta eliminada.");
      } catch (error) {
        avisar(error.message);
      } finally {
        boton.disabled = false;
      }
      return;
    }

    // Los productos se modifican exclusivamente mediante Spring Boot.
    if (inventario) {
      if (operacionProductoEnCurso) return;

      const eliminar = boton.hasAttribute("data-eliminar");
      const id = Number(eliminar ? boton.dataset.eliminar : boton.dataset.visible);
      const registro = leerProductosAdmin().find(item => item.id === id);
      if (!registro) return;

      const nuevoEstado = !registro.activo;
      if (!eliminar && nuevoEstado && !registro.categoriaActiva) {
        avisar("Activa primero la categoría del producto.");
        return;
      }

      const accion = eliminar ? "eliminar" : nuevoEstado ? "publicar" : "ocultar";
      if (!confirm(`¿Deseas ${accion} el producto "${registro.nombre}"?`)) return;

      operacionProductoEnCurso = true;
      boton.disabled = true;
      try {
        if (eliminar) {
          await eliminarProducto(id);
        } else {
          await cambiarEstadoProducto(id, nuevoEstado);
        }

        const cargado = await cargarInventarioReal();
        if (!cargado) {
          resultados.textContent = "Cambio guardado. Actualiza la página para recuperar el inventario.";
          avisar("Cambio guardado, pero no se pudo recargar el inventario.");
          return;
        }

        renderizar();
        avisar(eliminar ? "Producto eliminado correctamente." :
          nuevoEstado ? "Producto publicado correctamente." : "Producto ocultado correctamente.");
      } catch (error) {
        console.error("Error de productos:", error);
        if (error.status === 403 || error.status === 401) {
          avisar("No tienes autorización o tu sesión ha expirado.");
        } else if (error.status === 409) {
          avisar("No se puede realizar el cambio por el estado actual del producto o su categoría.");
        } else if (error.status === 404) {
          avisar("El producto ya no está disponible. Actualiza la página.");
        } else {
          avisar("No se pudo completar la operación. Verifica el inventario antes de reintentar.");
        }
      } finally {
        operacionProductoEnCurso = false;
        boton.disabled = false;
      }
      return;
    }

   // ELIMINAR VENTAS MEDIANTE SPRING BOOT

if (clave === "ventas") {

  if (operacionVentaEnCurso) return;

  if (!boton.hasAttribute("data-eliminar")) return;

  const id = boton.dataset.eliminar;

  const venta = leerVentasAdmin().find(
    item => item.id === id
  );

  if (!venta) return;

  if (venta.origen !== "Presencial" ||
      venta.pedidoId ||
      venta.metodoPago === "MERCADO_PAGO") {

    avisar("Esta venta no se puede eliminar directamente.");
    return;
  }

  const codigo = id.slice(0, 8).toUpperCase();

  if (!confirm(
    `¿Deseas eliminar la venta ${codigo}?\n` +
    `Total: ${dinero(venta.total)}\n\n` +
    `Los productos regresarán al inventario.\n` +
    `Esta operación no se puede deshacer.`
  )) return;

  operacionVentaEnCurso = true;
  boton.disabled = true;

  try {

    await eliminarVenta(id);

    const ventasCargadas = await cargarVentasReales();

    const inventarioCargado = await cargarInventarioReal();

    if (!ventasCargadas) {

      resultados.textContent =
        "Venta eliminada. Actualiza la página.";

      avisar("Venta eliminada, pero no se pudo recargar el historial.");

      return;
    }

    renderizar();

    if (!inventarioCargado) {

      avisar("Venta eliminada. Actualiza la página para consultar el inventario.");

      return;
    }

    avisar("Venta eliminada y stock recuperado correctamente.");

  } catch (error) {

    console.error("Error al eliminar venta:", error);

    if (error.status === 401 || error.status === 403) {

      avisar("No tienes autorización o tu sesión ha expirado.");

    } else if (error.status === 409) {

      avisar("Esta venta no se puede eliminar.");

    } else if (error.status === 404) {

      avisar("La venta ya no existe. Actualiza la página.");

    } else {

      avisar("No se pudo confirmar la operación. Actualiza el historial antes de reintentar.");

    }

  } finally {

    operacionVentaEnCurso = false;
    boton.disabled = false;

  }

  return;
}

    if (!boton.dataset.transicion || boton.disabled) return;
    const {pedido, transicion} = boton.dataset;
    if (transicion === "cancelar") {
      const registro = datosAPI.pedidos.find(item => item.id === pedido);
      const mensaje = registro?.metodoPago === "MERCADO_PAGO"
        ? "¿Cancelar el pedido? Si Mercado Pago ya acreditó el pago, se solicitará el reembolso."
        : "¿Cancelar este pedido?";
      if (!confirm(mensaje)) return;
    }
    boton.disabled = true;
    try {
      const actualizado = normalizarPedido(await modificarAPI(
        "/pedidos/" + encodeURIComponent(pedido) + "/" + transicion, "PATCH"));
      datosAPI.pedidos = datosAPI.pedidos.map(item => item.id === pedido ? actualizado : item);
      renderizar();
      avisar("Estado actualizado.");
    } catch (error) {
      if (error.status === 409) {
        await cargarPedidosAdmin().catch(console.error);
        renderizar();
      }
      avisar(error.message);
    } finally {
      boton.disabled = false;
    }
  };
  renderizar();
}

if (vistaAdmin === "panel") {
  contenidoAdmin.innerHTML = '<section class="rejilla">' +
    tarjetaIndicador("Productos", leerDatos("productos").length) +
    tarjetaIndicador("Pedidos pendientes", leerDatos("pedidos").filter(p => p.estado === "Pendiente").length) +
    tarjetaIndicador("Ventas presenciales", dinero(leerDatos("ventas").reduce((total, venta) => total + venta.total, 0))) +
    '</section><div class="rejilla modulos">' + modulos.map(([ruta,titulo,descripcion]) =>
    '<a class="tarjeta" href="' + ruta + '.html">' + iconoAdmin(ruta) + '<h2>' + titulo + '</h2><p>' + descripcion + '</p></a>').join("") + '</div>';
}
if (Object.hasOwn(columnasAdmin,vistaAdmin)) mostrarListado(vistaAdmin);
