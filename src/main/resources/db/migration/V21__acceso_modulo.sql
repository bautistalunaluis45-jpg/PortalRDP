-- Accesos por módulo y nivel (reemplaza al rol único del usuario).
-- Cada fila es una concesión independiente (usuario, modulo, nivel).
-- Ver docs/decisiones.md sección 3.

create table acceso_modulo (
    id         bigint      generated always as identity primary key,
    usuario_id bigint      not null,
    modulo     varchar(32) not null,
    nivel      varchar(20) not null,
    constraint uq_acceso_modulo unique (usuario_id, modulo, nivel),
    constraint fk_acceso_modulo_usuario foreign key (usuario_id) references usuario (id) on delete cascade,
    constraint ck_acceso_modulo_modulo check (modulo in ('PORTAL', 'ACCESO_REMOTO', 'ONTHECLOCK')),
    constraint ck_acceso_modulo_nivel check (nivel in ('EMPLEADO', 'ADMIN_DEPTO', 'ADMIN_GLOBAL')),
    -- PORTAL no admite nivel empleado.
    constraint ck_acceso_modulo_portal check (modulo <> 'PORTAL' or nivel <> 'EMPLEADO')
);

create index ix_acceso_modulo_usuario on acceso_modulo (usuario_id);

-- Migración del rol actual a concesiones (una sola vez, con los datos existentes).
-- Todos los roles usan Acceso remoto y OnTheClock como empleados.
insert into acceso_modulo (usuario_id, modulo, nivel)
select id, 'ACCESO_REMOTO', 'EMPLEADO' from usuario;

insert into acceso_modulo (usuario_id, modulo, nivel)
select id, 'ONTHECLOCK', 'EMPLEADO' from usuario;

-- Acceso remoto, admin global: ADMIN y MANAGER (manager global de RDP).
insert into acceso_modulo (usuario_id, modulo, nivel)
select id, 'ACCESO_REMOTO', 'ADMIN_GLOBAL' from usuario where rol in ('ADMIN', 'MANAGER');

-- Acceso remoto, admin de departamento: MANAGER_DEPTO.
insert into acceso_modulo (usuario_id, modulo, nivel)
select id, 'ACCESO_REMOTO', 'ADMIN_DEPTO' from usuario where rol = 'MANAGER_DEPTO';

-- OnTheClock, admin global: solo ADMIN (un manager de RDP no administra asistencia).
insert into acceso_modulo (usuario_id, modulo, nivel)
select id, 'ONTHECLOCK', 'ADMIN_GLOBAL' from usuario where rol = 'ADMIN';

-- Portal (administración), admin global: ADMIN.
insert into acceso_modulo (usuario_id, modulo, nivel)
select id, 'PORTAL', 'ADMIN_GLOBAL' from usuario where rol = 'ADMIN';
