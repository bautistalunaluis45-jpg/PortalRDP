-- Historial escalonado Ramon(45) y Omar(49). Saltos alineados a limites de periodo quincenal.
BEGIN;

DELETE FROM tarifa_empleado
 WHERE tipo='HORA' AND empleado_id IN (SELECT id FROM empleado WHERE codigo IN ('45','49'));

-- Ramon: 5 (inicio) -> 6 (2026-05-04) -> 7 (2026-11-30)
INSERT INTO tarifa_empleado (empleado_id, tipo, monto_centavos, vigente_desde, creado_por_id, creado_en)
SELECT e.id, 'HORA', 500, (SELECT min(fecha_laboral) FROM registro_tiempo WHERE empleado_id=e.id), 7, now()
FROM empleado e WHERE e.codigo='45';
INSERT INTO tarifa_empleado (empleado_id, tipo, monto_centavos, vigente_desde, creado_por_id, creado_en)
SELECT e.id, 'HORA', 600, DATE '2026-05-04', 7, now() FROM empleado e WHERE e.codigo='45';
INSERT INTO tarifa_empleado (empleado_id, tipo, monto_centavos, vigente_desde, creado_por_id, creado_en)
SELECT e.id, 'HORA', 700, DATE '2026-11-30', 7, now() FROM empleado e WHERE e.codigo='45';

-- Omar: 4 (inicio) -> 6 (2026-05-04), sin 7
INSERT INTO tarifa_empleado (empleado_id, tipo, monto_centavos, vigente_desde, creado_por_id, creado_en)
SELECT e.id, 'HORA', 400, (SELECT min(fecha_laboral) FROM registro_tiempo WHERE empleado_id=e.id), 7, now()
FROM empleado e WHERE e.codigo='49';
INSERT INTO tarifa_empleado (empleado_id, tipo, monto_centavos, vigente_desde, creado_por_id, creado_en)
SELECT e.id, 'HORA', 600, DATE '2026-05-04', 7, now() FROM empleado e WHERE e.codigo='49';

COMMIT;
