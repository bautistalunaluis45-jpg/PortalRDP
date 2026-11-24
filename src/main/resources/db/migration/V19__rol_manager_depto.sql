-- Portal RDP - Nuevo rol MANAGER_DEPTO (manager de departamento). Se amplía el
-- check del rol de usuario. El MANAGER existente es el "manager global".

alter table usuario drop constraint ck_usuario_rol;
alter table usuario add constraint ck_usuario_rol
    check (rol in ('EMPLEADO', 'MANAGER', 'MANAGER_DEPTO', 'ADMIN'));
