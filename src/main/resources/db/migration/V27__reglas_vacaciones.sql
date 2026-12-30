-- Reglas de vacaciones por departamento o usuario: override del esquema global
-- (recompensa_config). esquema ACUMULACION = 1 h de vacaciones por cada N horas
-- trabajadas; ASIGNACION_FIJA = N dias al año (1 dia = 8 h), renovacion el 1 de
-- enero, use-it-or-lose-it. Precedencia: usuario > departamento > global.

create table regla_vacaciones (
    id                     bigint      generated always as identity primary key,
    ambito                 varchar(20) not null,
    referencia_id          bigint      not null,
    esquema                varchar(20) not null,
    centesimas_por_credito int,
    dias_por_anio          int,
    actualizado_en         timestamptz not null default now(),
    actualizado_por_id     bigint,
    constraint ux_regla_ambito unique (ambito, referencia_id),
    constraint ck_regla_ambito  check (ambito  in ('DEPARTAMENTO', 'USUARIO')),
    constraint ck_regla_esquema check (esquema in ('ACUMULACION', 'ASIGNACION_FIJA'))
);

-- Idempotencia del otorgamiento anual de la asignacion fija: ultimo año ya otorgado.
alter table recompensa_progreso add column ultimo_anio_asignado int;
