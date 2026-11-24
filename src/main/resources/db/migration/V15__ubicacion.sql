-- Portal RDP - Asistencia fase D. Geolocalizacion: zonas de trabajo (geocercas)
-- y registros de llegada (check-ins) del empleado con sus coordenadas.

-- Zona de trabajo: un circulo (centro + radio) donde se considera "en sitio".
create table sitio_trabajo (
    id             bigint      generated always as identity primary key,
    nombre         varchar(120) not null,
    latitud        double precision not null,
    longitud       double precision not null,
    radio_m        int         not null,
    activo         boolean     not null default true,
    creado_en      timestamptz not null default now(),
    actualizado_en timestamptz not null default now(),
    constraint ck_sitio_radio check (radio_m > 0)
);

-- Registro de llegada: el empleado marca su llegada con su ubicacion. Se guarda
-- la zona coincidente (si la hay) y la distancia a esa zona. Se puede anular.
create table registro_llegada (
    id               bigint      generated always as identity primary key,
    empleado_id      bigint      not null,
    llegada_en       timestamptz not null,
    fecha_laboral    date        not null,
    latitud          double precision not null,
    longitud         double precision not null,
    precision_m      int,
    sitio_id         bigint,
    zona_nombre      varchar(120),
    distancia_m      int,
    nota             varchar(300),
    anulado_en       timestamptz,
    anulado_por_id   bigint,
    motivo_anulacion varchar(300),
    creado_en        timestamptz not null default now(),
    constraint fk_llegada_empleado foreign key (empleado_id) references empleado (id),
    constraint fk_llegada_sitio foreign key (sitio_id) references sitio_trabajo (id),
    constraint fk_llegada_anulado_por foreign key (anulado_por_id) references usuario (id)
);

create index ix_llegada_empleado on registro_llegada (empleado_id, llegada_en desc);
create index ix_llegada_fecha on registro_llegada (fecha_laboral);
