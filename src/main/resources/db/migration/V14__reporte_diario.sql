-- Portal RDP - Asistencia fase C. Reporte diario del empleado: un resumen de lo
-- trabajado ese dia. Un reporte por empleado y dia (se edita, no se duplica). Cada
-- guardado deja una revision, para conservar el historial de versiones.

create table reporte_diario (
    id             bigint      generated always as identity primary key,
    empleado_id    bigint      not null,
    fecha_laboral  date        not null,
    contenido      text        not null,
    creado_en      timestamptz not null default now(),
    actualizado_en timestamptz not null default now(),
    constraint fk_reporte_empleado foreign key (empleado_id) references empleado (id),
    constraint ux_reporte_empleado_fecha unique (empleado_id, fecha_laboral)
);

create index ix_reporte_empleado on reporte_diario (empleado_id, fecha_laboral desc);

create table revision_reporte (
    id          bigint      generated always as identity primary key,
    reporte_id  bigint      not null,
    contenido   text        not null,
    guardado_en timestamptz not null default now(),
    constraint fk_revision_reporte foreign key (reporte_id) references reporte_diario (id)
);

create index ix_revision_reporte on revision_reporte (reporte_id, guardado_en desc);
