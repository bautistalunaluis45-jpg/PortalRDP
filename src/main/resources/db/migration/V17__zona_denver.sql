-- Portal RDP - El portal opera en la hora de Salt Lake City, Utah (America/Denver),
-- y la nomina se paga en USD. Se ajusta el valor por defecto de la zona horaria del
-- empleado y se migran las filas que aun tenian el valor anterior.

alter table empleado alter column zona_horaria set default 'America/Denver';

update empleado set zona_horaria = 'America/Denver' where zona_horaria = 'America/Mexico_City';
