# Escaneo pasivo con ZAP

Inicia el [stack aislado](../../e2e/README.md#segundo-stack-sin-playwright).
Desde la raíz, ejecuta [`Desarrollo/security/zap/run.sh`](run.sh); al terminar,
desmonta el stack de pruebas como indica esa guía.

El escaneo visita el frontend de desarrollo (4292) y el API (8092), donde
incluye el endpoint de salud y peticiones GET públicas. No cubre operaciones
autenticadas y por sí solo no acredita CP-RNF03-03. Consulta los informes HTML
y JSON en [evidencias](../../../Documentacion/pruebas/evidencias-no-funcionales/README.md)
aunque el script devuelva un código distinto de cero: el código 2 indica avisos.
