-- Retiro del rol único del usuario: la autorización pasa a basarse en las
-- concesiones por módulo (tabla acceso_modulo, V21), ya pobladas a partir del rol.
-- Se elimina la columna y su restricción (el check cae con la columna).
alter table usuario drop column rol;
