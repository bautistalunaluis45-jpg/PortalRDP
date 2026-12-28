-- Tarifas retroactivas por hora (USD). vigente_desde = primera fecha trabajada de cada empleado.
-- Idempotente: reemplaza cualquier tarifa HORA previa de estos empleados.
BEGIN;

CREATE TEMP TABLE tarifa_plan (codigo text, usd int) ON COMMIT DROP;
INSERT INTO tarifa_plan (codigo, usd) VALUES
  ('10',10),('12',6),('15',6),('19',6),('20',6),('22',8),('23',6),
  ('24',6),('25',10),('26',6),('30',6),('42',6),('43',6),('45',7),
  ('46',7),('49',6),('53',6),('55',6),('61',4),('62',6),('63',6);

DELETE FROM tarifa_empleado
 WHERE tipo='HORA'
   AND empleado_id IN (SELECT id FROM empleado WHERE codigo IN (SELECT codigo FROM tarifa_plan));

INSERT INTO tarifa_empleado (empleado_id, tipo, monto_centavos, vigente_desde, creado_por_id, creado_en)
SELECT e.id, 'HORA', p.usd*100,
       COALESCE((SELECT min(rt.fecha_laboral) FROM registro_tiempo rt WHERE rt.empleado_id=e.id), e.fecha_alta),
       7, now()
FROM tarifa_plan p JOIN empleado e ON e.codigo = p.codigo;

COMMIT;
