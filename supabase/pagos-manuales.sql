-- Ejecutar como propietario de la base después de revisar el esquema.
-- Conserva pedidos y pagos existentes, incluido el historial de Mercado Pago.
BEGIN;

ALTER TABLE public.pedidos DROP CONSTRAINT pedidos_metodo_pago_check;
ALTER TABLE public.pedidos ADD CONSTRAINT pedidos_metodo_pago_check CHECK
    (metodo_pago IN ('EFECTIVO','YAPE','PLIN','TARJETA','OTRO','MERCADO_PAGO','YAPE_QR','TRANSFERENCIA'));

CREATE TABLE public.destinos_pago_manual (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    metodo text NOT NULL CHECK (metodo IN ('YAPE_QR','TRANSFERENCIA')),
    titular text NOT NULL CHECK (length(btrim(titular)) BETWEEN 1 AND 120),
    banco text,
    cuenta text,
    cci text,
    qr bytea,
    activo boolean NOT NULL DEFAULT true,
    creado_en timestamptz NOT NULL DEFAULT now(),
    UNIQUE (id, metodo),
    CHECK ((metodo = 'YAPE_QR' AND qr IS NOT NULL AND octet_length(qr) BETWEEN 1 AND 2097152
            AND banco IS NULL AND cuenta IS NULL AND cci IS NULL)
        OR (metodo = 'TRANSFERENCIA' AND qr IS NULL AND banco IS NOT NULL
            AND length(btrim(banco)) BETWEEN 1 AND 80
            AND cuenta IS NOT NULL AND cuenta ~ '^[0-9]{6,24}$'
            AND (cci IS NULL OR cci ~ '^[0-9]{20}$')))
);
CREATE UNIQUE INDEX destino_yape_activo ON public.destinos_pago_manual (metodo)
    WHERE activo AND metodo = 'YAPE_QR';
CREATE UNIQUE INDEX destino_banco_activo ON public.destinos_pago_manual (lower(banco), cuenta)
    WHERE activo AND metodo = 'TRANSFERENCIA';

CREATE TABLE public.pedido_destinos_pago_manual (
    pedido_id uuid NOT NULL REFERENCES public.pedidos(id),
    destino_id uuid NOT NULL REFERENCES public.destinos_pago_manual(id),
    PRIMARY KEY (pedido_id, destino_id)
);

CREATE TABLE public.pagos_manuales (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    pedido_id uuid NOT NULL,
    destino_id uuid NOT NULL,
    metodo text NOT NULL,
    operacion text NOT NULL CHECK (operacion ~ '^[A-Z0-9]{4,32}$'),
    monto numeric NOT NULL CHECK (monto > 0 AND monto = round(monto, 2)),
    comprobante bytea NOT NULL CHECK (octet_length(comprobante) BETWEEN 1 AND 2097152),
    huella bytea NOT NULL CHECK (octet_length(huella)=32),
    estado text NOT NULL DEFAULT 'Pendiente' CHECK (estado IN ('Pendiente','Aprobado','Rechazado','Reembolsado')),
    registrado_en timestamptz NOT NULL DEFAULT clock_timestamp(),
    revisado_en timestamptz,
    revisado_por bigint REFERENCES public.admin_login(id),
    motivo text,
    devuelto_en timestamptz,
    devuelto_por bigint REFERENCES public.admin_login(id),
    operacion_devolucion text CHECK (operacion_devolucion ~ '^[A-Z0-9]{4,32}$'),
    FOREIGN KEY (pedido_id, destino_id) REFERENCES public.pedido_destinos_pago_manual(pedido_id, destino_id),
    FOREIGN KEY (destino_id, metodo) REFERENCES public.destinos_pago_manual(id, metodo),
    CHECK ((estado = 'Pendiente' AND revisado_en IS NULL AND revisado_por IS NULL AND motivo IS NULL)
        OR (estado IN ('Aprobado','Reembolsado') AND revisado_en IS NOT NULL AND revisado_por IS NOT NULL AND motivo IS NULL)
        OR (estado = 'Rechazado' AND revisado_en IS NOT NULL AND revisado_por IS NOT NULL
            AND motivo IS NOT NULL AND length(btrim(motivo)) BETWEEN 1 AND 300)),
    CHECK ((estado = 'Reembolsado' AND devuelto_en IS NOT NULL AND devuelto_por IS NOT NULL AND operacion_devolucion IS NOT NULL)
        OR (estado <> 'Reembolsado' AND devuelto_en IS NULL AND devuelto_por IS NULL AND operacion_devolucion IS NULL))
);
CREATE UNIQUE INDEX pago_manual_pedido_vigente ON public.pagos_manuales (pedido_id)
    WHERE estado IN ('Pendiente','Aprobado');
CREATE UNIQUE INDEX pago_manual_operacion_vigente ON public.pagos_manuales (metodo, operacion)
    WHERE estado IN ('Pendiente','Aprobado','Reembolsado');
CREATE UNIQUE INDEX pago_manual_comprobante_vigente ON public.pagos_manuales (huella)
    WHERE estado IN ('Pendiente','Aprobado','Reembolsado');
CREATE UNIQUE INDEX pago_manual_operacion_devolucion ON public.pagos_manuales (metodo, operacion_devolucion)
    WHERE operacion_devolucion IS NOT NULL;
CREATE INDEX pago_manual_historial ON public.pagos_manuales (pedido_id, registrado_en DESC);
CREATE INDEX pago_manual_revision ON public.pagos_manuales (estado, registrado_en DESC);

-- El backend JDBC usa su rol servidor. Sin acceso directo desde PostgREST.
ALTER TABLE public.destinos_pago_manual ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.pedido_destinos_pago_manual ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.pagos_manuales ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON public.destinos_pago_manual, public.pedido_destinos_pago_manual, public.pagos_manuales
    FROM PUBLIC, anon, authenticated;

COMMIT;
