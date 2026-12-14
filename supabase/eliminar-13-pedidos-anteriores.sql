-- false muestra una vista previa. true ejecuta el borrado.
DO $$
DECLARE
    ejecutar_borrado boolean := false;
    ids uuid[];
    pedidos_borrados integer;
    ventas_desvinculadas integer;
    tiene_destinos boolean;
BEGIN
    SELECT COALESCE(array_agg(objetivo.id), ARRAY[]::uuid[]) INTO ids
    FROM (
        SELECT p.id FROM public.pedidos p
        WHERE p.metodo_pago IN ('YAPE', 'PLIN', 'TARJETA')
          AND p.numero IN (
    'ROS-14644fea-fa88-40c8-8c72-76a9e3804c50',
    'ROS-0155dba4-a05a-4142-b938-a987ba4f619e',
    'ROS-abf6648e-85d8-42ed-a7e5-fe599a58e334',
    'ROS-d67e46f5-ef54-4a9a-b4a4-6d6ae21088f4',
    'ROS-904c6f8e-efca-4206-a258-d5a1f65ac04d',
    'ROS-a2ab04d0-35bd-4fff-8839-d3a4a0af5dc9',
    'ROS-4fae7d0e-a846-4c60-a2b4-2811d9a748b6',
    'ROS-02194a23-5619-4917-a5ec-75274b04c7af',
    'ROS-81eb2629-16b7-4c32-8943-8826b86e4755',
    'ROS-271ef9f6-82a6-40a8-9aa6-7b815eadab98',
    'ROS-94cfc15c-a5f2-47ca-8a28-1f758876a430',
    'ROS-19a62d16-3dfb-4468-9453-b2c293fc739f',
    'ROS-da6dd248-418b-4308-aa97-89463dbf8733'
          )
        FOR UPDATE OF p
    ) objetivo;

    IF cardinality(ids) <> 13 THEN
        RAISE EXCEPTION 'Se esperaban 13 pedidos y se encontraron %. Se cancela la operaci?n.', cardinality(ids);
    END IF;
    IF EXISTS (SELECT 1 FROM public.pagos p WHERE p.pedido_id = ANY(ids)) THEN
        RAISE EXCEPTION 'Hay pagos asociados. Se cancela la operaci?n para conservarlos.';
    END IF;
    IF to_regclass('public.pedido_destinos_pago_manual') IS NOT NULL THEN
        EXECUTE 'SELECT EXISTS (SELECT 1 FROM public.pedido_destinos_pago_manual
            WHERE pedido_id = ANY($1))' INTO tiene_destinos USING ids;
        IF tiene_destinos THEN
            RAISE EXCEPTION 'Hay destinos de pago manual asociados. Se cancela la operaci?n.';
        END IF;
    END IF;

    IF NOT ejecutar_borrado THEN
        SELECT count(*) INTO ventas_desvinculadas FROM public.ventas WHERE pedido_id = ANY(ids);
        RAISE NOTICE 'Vista previa: % pedidos. Ventas que se desvincular?an: %. Borrados: 0.',
            cardinality(ids), ventas_desvinculadas;
        RETURN;
    END IF;

    UPDATE public.ventas SET pedido_id = NULL WHERE pedido_id = ANY(ids);
    GET DIAGNOSTICS ventas_desvinculadas = ROW_COUNT;
    DELETE FROM public.pedido_detalles WHERE pedido_id = ANY(ids);
    DELETE FROM public.pedidos WHERE id = ANY(ids);
    GET DIAGNOSTICS pedidos_borrados = ROW_COUNT;

    IF pedidos_borrados <> 13 THEN
        RAISE EXCEPTION 'Se esperaban 13 pedidos y se borraron %. Se revierte la operaci?n.', pedidos_borrados;
    END IF;
    RAISE NOTICE 'Pedidos borrados: %. Ventas conservadas y desvinculadas: %.',
        pedidos_borrados, ventas_desvinculadas;
END $$;
