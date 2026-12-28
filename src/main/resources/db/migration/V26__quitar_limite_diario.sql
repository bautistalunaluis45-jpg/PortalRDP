-- Portal RDP - El "limite diario de minutos" (empleado.limite_diario_min) nunca se
-- aplico en ninguna parte del codigo (campo muerto). Se retira para no inducir a error:
-- no existe un tope de horas por dia en el fichaje.

alter table empleado drop column if exists limite_diario_min;
