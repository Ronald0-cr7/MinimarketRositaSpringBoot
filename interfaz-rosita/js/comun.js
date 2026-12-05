// Escapa el texto de formularios antes de mostrarlo en nuevas vistas.
function escapar(valor = "") {
  return String(valor ?? "").replace(/[&<>"']/g, signo => ({
    "&":"&amp;", "<":"&lt;", ">":"&gt;", '"':"&quot;", "'":"&#39;"
  })[signo]);
}

const moneda = new Intl.NumberFormat("es-PE", {style: "currency", currency: "PEN"});
const dinero = valor => moneda.format(valor);
const parametros = new URLSearchParams(location.search);

function avisar(texto) {
  const aviso = document.querySelector("#aviso");
  aviso.textContent = texto;
  clearTimeout(avisar.temporizador);
  avisar.temporizador = setTimeout(() => aviso.textContent = "", 4200);
}

function opciones(valores, elegido) {
  return valores.map(valor => '<option' + (valor === elegido ? ' selected' : '') + '>' + escapar(valor) + '</option>').join("");
}

function campo(titulo, nombre, tipo = "text", valor = "", atributos = "required") {
  return '<label>' + titulo + '<input name="' + nombre + '" type="' + tipo + '" value="' + escapar(valor) + '" ' + atributos + '></label>';
}

function selector(titulo, nombre, valores, valor) {
  return '<label>' + titulo + '<select name="' + nombre + '">' + opciones(valores, valor) + '</select></label>';
}

function tabla(columnas, filas, vacio = "No hay registros para mostrar.") {
  if (!filas.length) return '<p class="mensaje">' + escapar(vacio) + '</p>';
  return '<div class="desplazable" tabindex="0" role="region" aria-label="Tabla de resultados"><table><thead><tr>' +
    columnas.map(columna => '<th scope="col">' + columna + '</th>').join("") + '</tr></thead><tbody>' +
    filas.map(fila => '<tr>' + fila.map(celda => '<td>' + celda + '</td>').join("") + '</tr>').join("") +
    '</tbody></table></div>';
}

function tablaLineas(lineas) {
  return tabla(["Producto","Cantidad","Precio unitario","Subtotal"], lineas.map(linea => [
    escapar(linea.nombre), linea.cantidad, dinero(linea.precio), dinero(linea.precio * linea.cantidad)
  ]));
}

function datoFormulario(formulario) {
  return Object.fromEntries(new FormData(formulario));
}

function abrirDialogo(titulo, cuerpo, imprimir = false) {
  const ventana = document.createElement("dialog");
  ventana.setAttribute("aria-label", titulo);
  ventana.innerHTML = '<h2>' + escapar(titulo) + '</h2>' + cuerpo +
    '<form class="acciones" method="dialog">' + (imprimir ? '<button type="button" class="secundario">Imprimir voucher</button>' : "") +
    '<button>Cerrar</button></form>';
  document.body.append(ventana);
  ventana.querySelector('[type="button"]')?.addEventListener("click", () => window.print());
  ventana.addEventListener("close", () => ventana.remove(), {once:true});
  ventana.showModal();
}

function mostrarClave(formulario) {
  const clave = formulario.querySelector('[name="clave"]');
  formulario.querySelector('[data-clave]')?.addEventListener("click", evento => {
    const visible = clave.type === "password";
    clave.type = visible ? "text" : "password";
    evento.currentTarget.textContent = visible ? "Ocultar contraseña" : "Mostrar contraseña";
  });
}