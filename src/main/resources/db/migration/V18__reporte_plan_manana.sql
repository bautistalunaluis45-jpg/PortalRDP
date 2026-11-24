-- Portal RDP - El reporte diario pasa a tener dos campos: "que hice hoy"
-- (contenido, obligatorio) y "que hare manana" (plan_manana, opcional). Cada campo
-- guarda sus puntos (bullets) separados por saltos de linea.

alter table reporte_diario   add column plan_manana text;
alter table revision_reporte add column plan_manana text;
