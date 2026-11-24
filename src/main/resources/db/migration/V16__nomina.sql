-- Portal RDP - Asistencia fase E. Nomina: tarifas por empleado, periodos de pago
-- de 14 dias y su cierre inmutable con el detalle por empleado.

-- Tarifa vigente de un empleado desde una fecha. Se guarda el historial (no se
-- edita una tarifa pasada; se agrega una nueva con otra fecha de vigencia).
create table tarifa_empleado (
    id            bigint      generated always as identity primary key,
    empleado_id   bigint      not null,
    tipo          varchar(20) not null,
    monto_centavos bigint     not null,
    vigente_desde date        not null,
    creado_por_id bigint,
    creado_en     timestamptz not null default now(),
    constraint fk_tarifa_empleado foreign key (empleado_id) references empleado (id),
    constraint fk_tarifa_creado_por foreign key (creado_por_id) references usuario (id),
    constraint ck_tarifa_tipo check (tipo in ('HORA', 'QUINCENA')),
    constraint ck_tarifa_monto check (monto_centavos > 0)
);

create index ix_tarifa_empleado on tarifa_empleado (empleado_id, vigente_desde desc);

-- Cierre de un periodo de nomina. Inmutable una vez creado (un cierre por periodo).
create table cierre_periodo (
    id             bigint      generated always as identity primary key,
    periodo_inicio date        not null unique,
    periodo_fin    date        not null,
    total_minutos  int         not null,
    moneda         varchar(8)  not null,
    cerrado_por_id bigint,
    cerrado_en     timestamptz not null default now(),
    constraint fk_cierre_por foreign key (cerrado_por_id) references usuario (id)
);

-- Pago congelado de cada empleado en un cierre.
create table cierre_periodo_pago (
    id             bigint generated always as identity primary key,
    cierre_id      bigint not null,
    empleado_id    bigint not null,
    monto_centavos bigint not null,
    constraint fk_cpp_cierre foreign key (cierre_id) references cierre_periodo (id),
    constraint fk_cpp_empleado foreign key (empleado_id) references empleado (id)
);

create index ix_cpp_cierre on cierre_periodo_pago (cierre_id);
