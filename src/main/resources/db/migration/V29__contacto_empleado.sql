-- Datos de contacto y pago de cada empleado (apartado "Contactos", solo admin).
-- El número de cuenta se guarda CIFRADO (AES-GCM, bytea) como las credenciales;
-- la clave de cifrado vive fuera de la base.

create table contacto_empleado (
    id                    bigint      generated always as identity primary key,
    empleado_id           bigint      not null unique,
    pais                  varchar(80),
    nombre_legal          varchar(120),
    apellido              varchar(120),
    numero_cuenta_cifrado bytea,
    direccion             varchar(300),
    cumpleanos            date,
    info_pago             varchar(300),
    actualizado_en        timestamptz not null default now(),
    actualizado_por_id    bigint,
    constraint fk_contacto_empleado foreign key (empleado_id) references empleado (id)
);
