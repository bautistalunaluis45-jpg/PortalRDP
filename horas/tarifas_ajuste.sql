-- Ajuste de tarifas: Ramon(45) y Omar(49) 6->7 desde 2026-11-30; Jose Carlos(61) 4->3.5 retroactivo.
BEGIN;

DELETE FROM tarifa_empleado
 WHERE tipo='HORA' AND empleado_id IN (SELECT id FROM empleado WHERE codigo IN ('45','49','61'));

-- Ramon y Omar: tramo historico 6 USD desde su primera fecha trabajada
INSERT INTO tarifa_empleado (empleado_id, tipo, monto_centavos, vigente_desde, creado_por_id, creado_en)
SELECT e.id, 'HORA', 600,
       (SELECT min(fecha_laboral) FROM registro_tiempo WHERE empleado_id=e.id), 7, now()
FROM empleado e WHERE e.codigo IN ('45','49');

-- Ramon y Omar: tramo nuevo 7 USD desde 2026-11-30
INSERT INTO tarifa_empleado (empleado_id, tipo, monto_centavos, vigente_desde, creado_por_id, creado_en)
SELECT e.id, 'HORA', 700, DATE '2026-11-30', 7, now()
FROM empleado e WHERE e.codigo IN ('45','49');

-- Jose Carlos: 3.5 USD retroactivo desde su primera fecha trabajada
INSERT INTO tarifa_empleado (empleado_id, tipo, monto_centavos, vigente_desde, creado_por_id, creado_en)
SELECT e.id, 'HORA', 350,
       (SELECT min(fecha_laboral) FROM registro_tiempo WHERE empleado_id=e.id), 7, now()
FROM empleado e WHERE e.codigo='61';

COMMIT;
