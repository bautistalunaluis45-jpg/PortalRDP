-- Portal RDP - Modulo de asistencia (fase A). Fichaje de entrada/salida del empleado,
-- independiente de las sesiones RDP. Primer paso del portal de empleados integral.
--
-- "empleado" es el perfil laboral de un usuario del portal (relacion 1:1). Se
-- provisiona automaticamente la primera vez que el usuario ficha, para no obligar
-- a un alta previa. Aqui viviran mas adelante tarifa, limite diario, etc.

create table empleado (
    id                bigint generated always as identity primary key,
    usuario_id        bigint      not null unique,
    codigo            varchar(30) unique,
    zona_horaria      varchar(60) not null default 'America/Mexico_City',
    limite_diario_min int,
    fecha_alta        date        not null,
    activo            boolean     not null default true,
    constraint fk_empleado_usuario foreign key (usuario_id) references usuario (id)
);

-- Un registro de tiempo es una jornada: entrada y (luego) salida. La jornada
-- "abierta" tiene salida_en nulo. fecha_laboral se calcula con la zona horaria del
-- empleado al momento de la entrada, para poder agrupar por dia local sin ambiguedad.
create table registro_tiempo (
    id             bigint      generated always as identity primary key,
    empleado_id    bigint      not null,
    entrada_en     timestamptz not null,
    salida_en      timestamptz,
    fecha_laboral  date        not null,
    origen         varchar(20) not null default 'EMPLEADO',
    creado_en      timestamptz not null default now(),
    actualizado_en timestamptz not null default now(),
    constraint fk_registro_empleado foreign key (empleado_id) references empleado (id),
    constraint ck_registro_origen check (origen in ('EMPLEADO', 'ADMIN')),
    constraint ck_registro_salida check (salida_en is null or salida_en >= entrada_en)
);

create index ix_registro_empleado_fecha on registro_tiempo (empleado_id, fecha_laboral);

-- Garantia a nivel de base de datos: a lo sumo una jornada abierta por empleado.
create unique index ux_registro_abierto on registro_tiempo (empleado_id) where salida_en is null;
