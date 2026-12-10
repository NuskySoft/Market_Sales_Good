# Market Sales

## Versiones de la aplicación

- Usar dos números: MAYOR.MENOR (por ejemplo, 1.1, 1.2, 2.0).
- Cada entrega con correcciones o cambios pequeños aumenta MENOR en una unidad. Después de 1.9 sigue 1.10.
- Una entrega con cambios grandes aumenta MAYOR y reinicia MENOR a 0; no cambiar de nivel por acumular cambios pequeños.
- Aumentar versionCode en una unidad por cada entrega, también cuando cambia MAYOR.
- La fuente de la versión es defaultConfig en app/build.gradle.kts. La interfaz debe obtenerla de BuildConfig.VERSION_NAME, sin números duplicados.
- Registrar cada entrega en CHANGELOG.md con versión, fecha y cambios concretos.
- La versión 1.1 incluye la consulta de mercadillos cancelados validada por el usuario y la implantación de este sistema de versiones.
- La versión de Room es independiente: solo cambiarla cuando cambie el esquema de base de datos.

## Modalidades (acuerdos confirmados para 2.0)

- Seguir docs/MODALIDADES_2_0.md. Mantener Demo, gratuito y Premium como estados diferentes.
- Demo: local únicamente, 1 mercadillo, 1 categoría, 1 artículo y 10 tickets; no añadir contadores históricos.
- Demo permite ventas en cualquier estado, gastos y arqueo; no abonos, asignación de saldo, borrado del mercadillo, Utilidades, Perfil ni cambios de configuración.
- Aviso Demo fijo y acceso independiente a registro/login. Nunca transferir datos Demo a una cuenta, tampoco mediante Premium.
- Mantener datos al ascender gratuito a Premium, conservar sesión y guardar local antes de sincronizar. Restauración en instalación vacía exclusiva de Premium.
- No marcar como validadas las pruebas Android hasta que se hayan ejecutado. No tocar las ramas backup/.

## Correcciones y filosofía de negocio

- Antes de cambiar una regla de negocio: explicar comportamiento actual, ejemplo y propuesta; confirmar la intención con el usuario. No tratar todos los hallazgos de la auditoría como defectos demostrados.
- Regla F11 confirmada: en cuenta Premium, descontar las líneas PRODUCTO con artículo que controle stock, independientemente de la pestaña seleccionada. Los conceptos manuales no descuentan existencias. No ampliar el control de stock a gratuito o Demo.

- Regla F07 confirmada: una venta confirmada nunca se convierte en fallida por stock o red. Guardar la obligación de stock junto al ticket y aplicar descuento + confirmación en otra transacción, con reintentos persistentes y sin dobles descuentos. No recalcular ventas antiguas ni cambiar abonos.

## Lote 2.4 autorizado

- Las correcciones de esta ronda se entregan juntas como 2.4; no aumentar versión por cada hallazgo.
- Decisiones y comprobaciones actuales en docs/IMPLEMENTACION_2_4.md. No dar por validadas compilación, pruebas Android o reglas Firebase pendientes.
- Demo dispone de categoría protegida Sin categorizar adicional a su única categoría propia. No integrar WooCommerce ni leyenda de estados en este lote.
- Al comparar ediciones, conservar el lastModified del dispositivo de origen; movimientos de stock independientes se suman por identificador, no se descartan por fecha.
- Las versiones del esquema Room son independientes: esta candidata usa 20. Respaldo 2.3 conserva código, no datos del dispositivo; no hacer downgrade sobre Room 20.

## Documentación obligatoria del código (desde 2.5)

- Toda modificación nueva debe quedar documentada dentro de los propios archivos de código, en castellano, mediante comentarios explicativos y KDoc cuando corresponda.
- Documentar la responsabilidad de módulos, clases, funciones, parámetros, resultados y errores; explicar también las operaciones, cálculos, consultas, condiciones, decisiones de negocio y puntos de persistencia/sincronización que se incorporen o modifiquen.
- Actualizar los comentarios afectados al cambiar el comportamiento. No dejar implementaciones antiguas como bloques de dos o más líneas de código comentado; conservar los comentarios explicativos vigentes. No sustituir los comentarios internos por un manual externo.
- No considerar terminada una modificación si falta su documentación interna. Esta regla se aplica a todas las futuras entregas.

## Modalidades aprobadas para 2.6 y hoja de ruta

- Aplicar docs/MATRIZ_FREE_PREMIUM.md y docs/IMPLEMENTACION_2_6.md. Los 16 acuerdos generales están cerrados; no pedir confirmaciones intermedias de lo ya aprobado.
- Los cupos se verifican en transacciones Room; conservar operaciones confirmadas aunque se supere un cupo por ventas independientes sin conexión. No inventar fechas de alta de mercadillos antiguos.
- Room 21 requiere conservar una copia de la base anterior si se quiere volver a 2.5. No utilizar migraciones destructivas.
- Recibos PDF y envío, inventario completo, informes, facturación Premium, módulos de idiomas e integraciones se desarrollan en entregas posteriores, no en 2.6.

## Recibos 2.7

- Aplicar los requisitos cerrados de docs/RECIBOS_2_6.md y las limitaciones técnicas de docs/IMPLEMENTACION_2_7.md.
- Room 22: migración 21→22 aditiva, instantáneas y cola locales, indicador PDF en la cabecera. Nunca subir PDF, logotipos o secretos a Firebase; no contratar intermediarios de pago.
- Envío directo solo Gmail API y Microsoft Graph (Outlook/Hotmail); SMTP aplazado por decisión del usuario. Mantener el código histórico recuperable desde Git. Room 23 añade el proveedor a la cola; no reenviar automáticamente solicitudes anteriores sin proveedor identificado. Datos y tokens cifrados localmente. El correo adicional Market Sales se reserva a la fase comercial. La venta y el stock no dependen de renderizado, copias o correo.
- No afirmar compatibilidad con proveedores, compilación ni pruebas reales sin haberlas realizado. La configuración de Microsoft Entra es una condición de activación de Outlook/Hotmail.

- Gmail: Google Identity Services y Gmail API con gmail.send e identificación mínima de la cuenta. No introducir contraseñas de aplicación, no guardar tokens Google ni implantar OAuth de servidor en el APK. Los trabajos locales piden autorización sin interfaz; si Google exige consentimiento, conservar la solicitud y solicitar reconexión explícita.


## Documentos maestros permanentes — lectura obligatoria

Antes de iniciar cualquier tarea de Market Sales, leer completas las últimas versiones de:
- `docs/MARKET_SALES_PLAN_MAESTRO.md`
- `docs/MARKET_SALES_ESTADO_APP.md`

Fuente canónica única: repositorio `NuskySoft/Market_Sales_Good`, rama fija `docs/maestros`. Leer esa rama explícitamente aunque el trabajo se haga en otra rama o en el repositorio de la web. Las copias heredadas en otras ramas no son autoritativas. Si no hay acceso, indicar bloqueo y no inventar estado.

Respetar prioridades, decisiones aprobadas, alcance mínimo y siguiente tarea. Al concluir cualquier modificación, decisión, prueba o incidencia que afecte al contenido de uno o ambos maestros, volver a leer su HEAD, actualizar solo los afectados, mantener exactamente nombre/ruta/rama, incrementar la versión **interna** del documento, actualizar fecha e historial y registrar evidencia/commit, pendientes y siguiente paso. No crear duplicados con sufijos de versión ni sustituir documentos por resúmenes en el chat. Verificar el guardado en GitHub y comunicar la versión actual. No sobrescribir cambios concurrentes ni dar por validado lo que no se probó. Si el guardado falla, explicar y conservar el cambio propuesto. No confundir versión documental con versión de aplicación. Mantener las reglas de negocio cerradas y los comentarios de código en castellano.
