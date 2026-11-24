-- Portal RDP - Asistencia fase B (administracion). Anulacion de jornadas e
-- historial de correcciones, para que el admin pueda fichar por un empleado,
-- crear registros manuales, corregir y anular, dejando rastro.

-- Anulacion (void) de una jornada: no se borra, se marca anulada con motivo y autor.
alter table registro_tiempo
    add column anulado_en       timestamptz,
    add column anulado_por_id   bigint,
    add column motivo_anulacion varchar(300),
    add constraint fk_registro_anulado_por foreign key (anulado_por_id) references usuario (id);

-- Una jornada anulada ya no cuenta como "abierta": el indice de unicidad de jornada
-- abierta por empleado debe ignorarlas. Se recrea con esa condicion.
drop index if exists ux_registro_abierto;
create unique index ux_registro_abierto on registro_tiempo (empleado_id)
    where salida_en is null and anulado_en is null;

-- Historial de correcciones: cada vez que un admin ajusta entrada/salida de una
-- jornada se guarda el antes y el despues, con motivo y autor (solo insercion).
create table correccion_registro (
    id               bigint      generated always as identity primary key,
    registro_id      bigint      not null,
    corregido_por_id bigint      not null,
    entrada_anterior timestamptz not null,
    salida_anterior  timestamptz,
    entrada_nueva    timestamptz not null,
    salida_nueva     timestamptz,
    motivo           varchar(300) not null,
    creado_en        timestamptz not null default now(),
    constraint fk_correccion_registro foreign key (registro_id) references registro_tiempo (id),
    constraint fk_correccion_usuario foreign key (corregido_por_id) references usuario (id)
);

create index ix_correccion_registro on correccion_registro (registro_id, creado_en desc);
