-- Verificación/pago de la nómina de un empleado en un periodo concreto, para el
-- flujo del encargado: marcar "verificado" (revisado y confirmado) y luego "pagado".
-- Clave por (empleado, periodo). El pago requiere verificación previa (regla en la app).

create table verificacion_nomina (
    id                bigint      generated always as identity primary key,
    empleado_id       bigint      not null,
    periodo_inicio    date        not null,
    verificado_en     timestamptz,
    verificado_por_id bigint,
    pagado_en         timestamptz,
    pagado_por_id     bigint,
    constraint ux_verif_empleado_periodo unique (empleado_id, periodo_inicio)
);
