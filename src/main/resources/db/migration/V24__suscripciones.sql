-- Suscripciones y licencias de software de la empresa (módulo Finanzas). Permite
-- registrar el gasto recurrente y, para las licencias por asiento, cuántos asientos
-- se compraron vs se usan, para detectar licencias de más. Los montos se guardan en
-- CENTAVOS y por CICLO de facturación; la analítica los normaliza a mensual.
create table suscripcion (
    id                       bigint generated always as identity primary key,
    nombre                   varchar(120) not null,
    proveedor                varchar(120),
    categoria                varchar(60),
    modelo_costo             varchar(20)  not null,   -- MONTO_FIJO | POR_ASIENTO
    ciclo                    varchar(20)  not null,   -- MENSUAL | TRIMESTRAL | ANUAL
    monto_centavos           bigint       not null default 0,  -- para MONTO_FIJO (importe por ciclo)
    precio_asiento_centavos  bigint       not null default 0,  -- para POR_ASIENTO (por asiento y ciclo)
    asientos_comprados       integer      not null default 0,
    asientos_usados          integer      not null default 0,
    moneda                   varchar(3)   not null default 'USD',
    fecha_inicio             date,
    fecha_renovacion         date,
    activa                   boolean      not null default true,
    nota                     varchar(300),
    creado_en                timestamptz  not null,
    actualizado_en           timestamptz  not null,
    creado_por_id            bigint,
    constraint ck_suscripcion_modelo check (modelo_costo in ('MONTO_FIJO', 'POR_ASIENTO')),
    constraint ck_suscripcion_ciclo check (ciclo in ('MENSUAL', 'TRIMESTRAL', 'ANUAL')),
    constraint ck_suscripcion_asientos check (asientos_comprados >= 0 and asientos_usados >= 0),
    constraint ck_suscripcion_montos check (monto_centavos >= 0 and precio_asiento_centavos >= 0)
);

create index ix_suscripcion_activa on suscripcion (activa);
