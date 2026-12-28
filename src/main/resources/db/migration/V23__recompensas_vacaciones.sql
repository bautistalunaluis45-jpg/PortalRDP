-- Sistema de recompensas de OnTheClock: cada N horas trabajadas se regala 1 hora
-- de vacaciones. El saldo se lleva en un libro mayor (movimiento_vacaciones) en la
-- misma unidad que la asistencia: CENTESIMAS DE HORA (0.01 h). El canje es libre y
-- fraccionable (el empleado agrega las horas que quiera y guarda el resto).

-- Configuracion global (fila unica, editable por un administrador de OnTheClock).
-- centesimas_por_credito = cuantas centesimas trabajadas valen 1 credito de 1 hora
-- de vacaciones (4000 = 40 h trabajadas -> 1 h de vacaciones).
create table recompensa_config (
    id                      bigint primary key,
    centesimas_por_credito  integer     not null,
    activo                  boolean     not null default true,
    actualizado_en          timestamptz,
    actualizado_por_id      bigint,
    constraint ck_recompensa_config_id check (id = 1),
    constraint ck_recompensa_config_cent check (centesimas_por_credito > 0)
);

insert into recompensa_config (id, centesimas_por_credito, activo) values (1, 4000, true);

-- Contabilidad de acumulacion por empleado: marca de agua de creditos (horas) ya
-- otorgados. La acumulacion solo crece; si luego se anulan jornadas ya premiadas no
-- se retiran horas ya regaladas (evita saldos negativos sobre horas ya canjeadas).
create table recompensa_progreso (
    id                  bigint generated always as identity primary key,
    empleado_id         bigint      not null,
    creditos_otorgados  bigint      not null default 0,
    actualizado_en      timestamptz not null,
    constraint fk_recompensa_progreso_empleado foreign key (empleado_id) references empleado (id),
    constraint ux_recompensa_progreso_empleado unique (empleado_id),
    constraint ck_recompensa_progreso_creditos check (creditos_otorgados >= 0)
);

-- Libro mayor de vacaciones (nunca se borra; un movimiento se anula). centesimas en
-- positivo suman al saldo (ACUMULACION / AJUSTE) y en negativo lo restan (CANJE).
-- El saldo del empleado es la suma de las centesimas de sus movimientos no anulados.
create table movimiento_vacaciones (
    id              bigint generated always as identity primary key,
    empleado_id     bigint      not null,
    tipo            varchar(20) not null,
    centesimas      integer     not null,
    fecha_vacacion  date,
    nota            varchar(300),
    creado_en       timestamptz not null,
    creado_por_id   bigint,
    anulado_en      timestamptz,
    anulado_por_id  bigint,
    constraint fk_movimiento_vac_empleado foreign key (empleado_id) references empleado (id),
    constraint ck_movimiento_vac_tipo check (tipo in ('ACUMULACION', 'CANJE', 'AJUSTE'))
);

create index ix_movimiento_vac_empleado on movimiento_vacaciones (empleado_id);
