
function obtenerFechaRegistro(registro) {

    if (registro.creadoEn) {

        return new Intl.DateTimeFormat("sv-SE", {
            timeZone: "America/Lima",
            year: "numeric",
            month: "2-digit",
            day: "2-digit"
        }).format(new Date(registro.creadoEn));
    }

    return registro.fecha || "";
}

function agrupar(registros, clave) {

    const grupos = new Map();

    registros.forEach(registro => {

        const nombre = clave === "fecha"
            ? obtenerFechaRegistro(registro)
            : String(registro[clave] ?? "");

        const grupo = grupos.get(nombre) || {
            cantidad: 0,
            total: 0
        };

        grupo.cantidad++;
        grupo.total += totalRegistro(registro);

        grupos.set(nombre, grupo);
    });

    return [...grupos].sort(
        ([primero], [segundo]) =>
            primero.localeCompare(segundo)
    );
}

function mostrarIndicadores(clave) {
  contenidoAdmin.innerHTML = '<section class="tarjeta"><h2>Filtrar estadísticas</h2><form class="filtros">' +
    fechas() + '<div class="acciones"><button>Aplicar filtros</button><button type="reset" class="secundario">Limpiar</button></div>' +
    '</form></section><div class="resultados" id="resultados"></div>';
  const formulario = contenidoAdmin.querySelector("form");
  function renderizar() {
    const registros = filtrarFechas(leerDatos(clave),datoFormulario(formulario));
    const grupos = agrupar(registros,"fecha");
    const ventas = clave === "ventas";
    const magnitud = ventas ? "total" : "cantidad";
    const maximo = Math.max(1,...grupos.map(([,grupo]) => grupo[magnitud]));
    const total = registros.reduce((suma,registro) => suma + totalRegistro(registro),0);
    const estados = clave === "pedidos" ? '<section class="tarjeta resultados"><h2>Pedidos por estado</h2>' +
      tabla(["Estado","Cantidad"],estadosPedido.map(estado => [estado, registros.filter(pedido => pedido.estado === estado).length])) + '</section>' : "";
    const grafico = grupos.map(([fecha,grupo]) => '<div class="barra-grafico"><strong>' +
      (ventas ? dinero(grupo.total) : grupo.cantidad) + '</strong><div class="columna-grafico"><i style="--altura:' +
      (grupo[magnitud] / maximo * 100) + '%"></i></div><span>' + escapar(fecha) + '</span></div>').join("");
    contenidoAdmin.querySelector("#resultados").innerHTML = '<section class="rejilla">' +
      tarjetaIndicador(ventas ? "Total vendido" : "Importe de pedidos", dinero(total)) +
      tarjetaIndicador(ventas ? "Ventas realizadas" : "Pedidos registrados", registros.length) +
      tarjetaIndicador("Importe promedio", dinero(registros.length ? total / registros.length : 0)) +
      '</section><section class="tarjeta resultados"><h2>' + (ventas ? "Ventas" : "Pedidos") +
      ' por día</h2><div class="grafico" aria-hidden="true">' + grafico + '</div>' + tabla(["Fecha","Cantidad","Total"],grupos.map(([fecha,grupo]) =>
      [escapar(fecha),grupo.cantidad,dinero(grupo.total)])) + '</section>' + estados;
  }
  formulario.onsubmit = evento => { evento.preventDefault(); renderizar(); };
  formulario.onreset = () => setTimeout(renderizar, 0);
  renderizar();
}

function descargarReporte(clave, registros, formato) {
const encabezado = clave === "ventas"
    ? [
        "Código",
        "Fecha",
        "Método de pago",
        "Origen",
        "Subtotal sin IGV (S/)",
        "IGV (S/)",
        "Delivery (S/)",
        "Total (S/)"
    ]
    : [
        "Código",
        "Fecha",
        "Cliente",
        "Pago",
        "Estado",
        "Total (S/)"
    ];

const filas = registros.map(registro => {

    if (clave === "ventas") {

        return [
            registro.id,
            obtenerFechaRegistro(registro),
            registro.metodoPago,
            registro.origen,
            registro.subtotalSinIgv,
            registro.igv,
            registro.costoDelivery,
            registro.total
        ];
    }

    return [
        registro.numero || registro.id,
        obtenerFechaRegistro(registro),
        registro.cliente || "",
        registro.pago,
        registro.estado,
        totalRegistro(registro)
    ];
});
  const contenido = formato === "csv"
    ? [encabezado,...filas].map(fila => fila.map(valor => {
      const texto = String(valor);
      return '"' + (typeof valor === "string" && /^[=+\-@\t\r]/.test(texto) ? "'" : "") + texto.replaceAll('"','""') + '"';
    }).join(",")).join("\r\n")
    : '<?xml version="1.0" encoding="UTF-8"?><?mso-application progid="Excel.Sheet"?>' +
      '<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet" xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">' +
      '<Worksheet ss:Name="Reporte"><Table>' + [encabezado,...filas].map(fila =>
        '<Row>' + fila.map(valor => '<Cell><Data ss:Type="' + (Number.isFinite(valor) ? "Number" : "String") + '">' +
          escapar(valor).replace(/[\u0000-\u0008\u000b\u000c\u000e-\u001f]/g, "").replaceAll("&#39;","&apos;") +
          '</Data></Cell>').join("") + '</Row>').join("") + '</Table></Worksheet></Workbook>';
  const tipo = formato === "csv" ? "text/csv" : "application/vnd.ms-excel";
  const url = URL.createObjectURL(new Blob(["\uFEFF",contenido],{type:tipo}));
  const enlace = document.createElement("a");
  enlace.href = url;
  enlace.download = clave + "." + formato;
  enlace.click();
  setTimeout(() => URL.revokeObjectURL(url),1000);
}

function mostrarReportes() {
  const tipos = [["ventas","Ventas presenciales"],["pedidos","Historial de pedidos"]];
  contenidoAdmin.innerHTML = '<div class="rejilla">' + tipos.map(([clave,titulo]) =>
    '<form class="tarjeta formulario" data-clave="' + clave + '"><div>' + iconoAdmin(clave) + '<h2>' + titulo +
    '</h2><p class="mensaje">Selecciona un rango para descargar el reporte.</p></div><div class="campos">' + fechas() +
    '</div><div class="acciones"><button name="formato" value="csv">Descargar CSV</button><button name="formato" value="xml" class="secundario">Descargar Excel (.xml)</button></div></form>'
  ).join("") + '</div>';
  contenidoAdmin.querySelectorAll("form").forEach(formulario => formulario.onsubmit = evento => {
    evento.preventDefault();
    const clave = formulario.dataset.clave;
    const registros = filtrarFechas(leerDatos(clave),datoFormulario(formulario));
    if (!registros.length) return avisar("No hay registros en ese rango.");
    descargarReporte(clave,registros,evento.submitter?.value || "csv");
  });
}

if (vistaAdmin === "dashboard-ventas") mostrarIndicadores("ventas");
if (vistaAdmin === "dashboard-pedidos") mostrarIndicadores("pedidos");
if (vistaAdmin === "reportes") mostrarReportes();
