-- Suscripciones pasa a ser un módulo propio y gana credenciales y auto-renovación.

-- 1) Ampliar los módulos permitidos en acceso_modulo. FINANZAS ya existía en el
--    enum (V24) pero faltaba en el check; se añade también SUSCRIPCIONES.
alter table acceso_modulo drop constraint ck_acceso_modulo_modulo;
alter table acceso_modulo add constraint ck_acceso_modulo_modulo
    check (modulo in ('PORTAL', 'ACCESO_REMOTO', 'ONTHECLOCK', 'FINANZAS', 'SUSCRIPCIONES'));

-- 2) Credenciales de la suscripción y renovación automática.
--    La contraseña se guarda CIFRADA (AES-GCM) igual que las credenciales de PC.
alter table suscripcion add column correo varchar(200);
alter table suscripcion add column credencial_cifrada bytea;
alter table suscripcion add column renovacion_automatica boolean not null default false;

-- 3) Quién tiene acceso a las credenciales de cada suscripción (usuarios del portal).
create table suscripcion_acceso (
    id             bigint generated always as identity primary key,
    suscripcion_id bigint not null references suscripcion (id) on delete cascade,
    usuario_id     bigint not null references usuario (id) on delete cascade,
    constraint uq_suscripcion_acceso unique (suscripcion_id, usuario_id)
);

create index ix_suscripcion_acceso_susc on suscripcion_acceso (suscripcion_id);
create index ix_suscripcion_acceso_user on suscripcion_acceso (usuario_id);
