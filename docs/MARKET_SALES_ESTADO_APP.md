# MARKET SALES — ESTADO DE LA APLICACIÓN

**Versión del documento: 1.12**  
**Última actualización: 2026-12-06**  
**Nombre permanente: MARKET_SALES_ESTADO_APP.md**  
**Complementario: MARKET_SALES_PLAN_MAESTRO.md**  
**Fuente canónica: NuskySoft/Market_Sales_Good, rama docs/maestros, directorio docs/**

## 1. Punto de partida verificable

- Android: repositorio NuskySoft/Market_Sales_Good, rama feature/v2.7-recibos-pdf. Último commit funcional localizado: 8d896f40ad25e7b4b26e040cd91c2ef9b4e1c8c6 (06/12/2026, retirada de SMTP y protección de la cola OAuth). El commit 02c39e8e4deecdcbe366c5711c9fc6622bdfac5c registra el plan navideño, sin cambios funcionales. master conserva 2.2. Respaldo 2.6: backup/v2.6-validada. No asumir que una versión local posterior está en GitHub: si existe, reconciliar antes de modificar código.
- Android versionName 2.7, versionCode 11, Room 23; minSdk 26, targetSdk 36. 172 archivos Kotlin principales y 16 archivos de pruebas localizados en auditoría del 05/12; el 06/12 se añadió una clase de prueba JVM. El número de archivos no demuestra estabilidad.
- Firebase Debug: market-sales-2168b; Release: market-sales-release. Existen configuraciones de ambas variantes. Consolas, reglas realmente desplegadas, índices, cuotas y firma Release no verificados.
- 2.6 aceptada por el usuario tras pruebas parciales. Gmail OAuth y envío real de recibos PDF confirmados anteriormente por el usuario en emulador para 2.7; autorización pública pendiente. Incidencia COR-01 (06/12): tras actualizar para retirar SMTP, el usuario informa de una prueba de correo no recibido. Se confirma que era un recibo al finalizar una venta. Dos pruebas consecutivas posteriores de envío y recepción correctas según usuario el 06/12. COR-01 cerrada como no reproducida; posible error al introducir destinatario, no confirmado. Proveedor, variante y estado de cola no identificados; no extrapolar a otros escenarios. SMTP: error de negociación TLS en Android (SSLHandshakeException); conexión desde Windows comprobada con excepción de revocación no disponible. No consta resultado de pruebas posteriores con servidor alternativo/587. Outlook: cliente Entra pendiente de activación. No afirmar que fallan todos los SMTP ni desactivar verificación TLS. Por decisión del 05/12/2026, SMTP se aplaza: la incidencia se conserva como antecedente y no bloquea la primera publicación. Retirada programada el 06/12/2026: interfaz con Gmail/Outlook, sin transporte SMTP; el usuario confirma el 06/12 que la pantalla actualizada solo muestra Gmail y Outlook/Hotmail. Dos envíos reales correctos según usuario; pruebas específicas de cola y migración pendientes. Código SMTP recuperable en historial Git.
- 16 comprobaciones SQLite ejecutadas durante 2.7 y pruebas Kotlin aisladas de fecha comunicadas como superadas; pruebas instrumentadas añadidas, ejecución integral no acreditada. El 06/12 se ejecutaron 29 comprobaciones SQLite de sentencias copiadas de migración/DAO y 13 comprobaciones JVM aisladas de la política Kotlin copiada; todas correctas. No equivalen a compilación Android/KSP ni pruebas instrumentadas. No se ha compilado Release en este entorno. El usuario ha ejecutado Debug en emulador. No exigir copia manual al cliente para actualizar; migración conservadora obligatoria.
- Fuentes técnicas: AGENTS.md, CHANGELOG.md, docs/MATRIZ_FREE_PREMIUM.md, docs/IMPLEMENTACION_2_4.md, docs/IMPLEMENTACION_2_6.md, docs/IMPLEMENTACION_2_7.md, docs/RECIBOS_2_6.md y revisión del 05/12. Las tablas de documentos históricos describen su versión de origen.

**Estado global: candidata de desarrollo, no autorizada para producción.** El alcance mínimo siguiente es una propuesta de cierre de lanzamiento basada en decisiones previas; los recortes de prestaciones acordadas se confirmarán con el usuario antes de ocultarlas o anunciarlas.

## 2. Reglas de negocio que no deben reabrirse

- Demo: sin cuenta, local, 1 mercadillo, 1 categoría propia + Sin categorizar protegida, 1 artículo y 10 tickets; venta en cualquier estado, gastos y arqueo; sin abonos, transferir saldo, borrar mercadillo, perfil/utilidades ni modificar configuración. Rótulo Demo permanente; registro/login disponibles; no trasladar datos Demo a cuenta.
- Free: 50 mercadillos por año de celebración (cancelados/bajas computan), uno por fecha, ventas manuales ilimitadas, 10 unidades positivas vendidas por catálogo por mercadillo, abonos no recuperan cupo. Sin límite de referencias por ticket ni de categorías/artículos fuera de Demo. Resúmenes y listados básicos, sincronización y configuración común. Restauración desde instalación vacía exclusiva Premium según acuerdo vigente; proteger historial y solicitar confirmación antes de cualquier reinicio irreversible.
- Premium: sin esos cupos, alta desde calendario, costes/stock, saldos guardados, datos de empresa, recibos PDF y funciones avanzadas según módulos disponibles. Sin anuncios. No modificar la matriz cerrada sin autorización.
- Venta confirmada no se pierde ni se duplica por correo, red o stock. Persistencia Room primero, sincronización después. Separación de propietarios, protección de datos históricos, abonos completos con método real y trazabilidad. Alta permitida hoy; no alta en pasado. Estados automáticos y estados definitivos respetados.
- Descenso a Free: conservar datos, bloquear nuevas funciones Premium; completar envíos ya autorizados; no nuevos PDF. Conservar históricos, futuros que tengan operaciones y los existentes por encima del cupo anual; duplicados futuros sin operaciones conservan el primero creado y dan baja lógica a posteriores según matriz. Reactivación recupera acceso; posible ajuste de stock tras Free. No cobrar automáticamente por acabar la promoción.
- Recibos: A4, datos de empresa y logo opcional, originales conservados, almacenamiento local, copia externa opcional; sin PDF en Firebase. WhatsApp requiere confirmación del usuario. No llamar factura fiscal al recibo.
- Publicidad Demo/Free con consentimiento y frecuencia limitada, nunca en venta, cobro, confirmación ni gastos. Español e inglés, tema/fuente/moneda comunes a registrados.

## 3. Alcance mínimo para primera producción

Leyenda: **I** = implementado en código, requiere aceptación final; **V** = validado en escenario concreto; **P** = parcial o pendiente de prueba; **N** = no implementado/no localizado; **B** = bloqueado por fallo o tercero. Prioridad P0 impide lanzamiento; P1 mínimo funcional propuesto antes del lanzamiento o recorte expreso; P2 posterior. No interpretar I como prueba superada.

| ID | Módulo / requisito | Estado | Mínimo y aceptación |
|---|---|---|---|
| A01 | Registro/login correo y Google, sesión/perfil | I | P0: registro, cierre, reapertura, cambio de cuenta, sin mezcla |
| A02 | Recuperación de contraseña | N/P | P0: verificar/implementar recuperación de acceso y mensajes de error |
| A03 | Demo, Free, Premium y límites | I/V parcial 2.6 | P0: validar cuotas, abonos, acceso y permisos reales |
| A04 | Calendario, altas, edición y estados | I | P0: hoy/futuro, cancelación, cambio día, múltiples mercados Premium, cierre |
| A05 | Categorías y catálogo | I | P0: alta/edición/baja, favoritos, categoría protegida |
| A06 | Ventas manuales y por catálogo, carrito y cobros | I | P0: efectivo/Bizum/tarjeta como registro, importes correctos, no doble ticket |
| A07 | Gastos, abonos, arqueos, resultado y saldos | I | P0: operaciones coherentes, efectivo real/esperado, transferencia Premium |
| A08 | Costes, stock y descuentos | I | P0: descuento/devolución correctos e idempotentes, cambios offline y conciliación |
| A09 | Inventario | N pantalla vacía | P1: existencias, entradas/ajustes trazables, valoración con costes conocidos; resto según aprobación |
| A10 | Listados básicos e informes Premium | N pantalla vacía | P1: listado de mercados y filtros por fechas, ventas/gastos/resultado, artículos vendidos, desglose básico; evitar llamar beneficio neto a un saldo |
| A11 | Empresa, PDF original, visor y consulta | I/V PDF enviado por Gmail | P0: PDF generado sin bloquear venta, abonos, histórico, usuario correcto, multipágina |
| A12 | Compartir PDF por WhatsApp y apps instaladas | P | P1: validar WhatsApp; valorar selector genérico de correo/compartición como alternativa, no afirmar implementado si no se verifica |
| A13 | Gmail OAuth | V Debug anterior; dos envíos posteriores correctos sin proveedor identificado; B verificación pública | P1: incluido en alcance de lanzamiento; habilitar Release y verificar OAuth público, autorización, envío y renovación antes de ofrecerlo |
| A14 | SMTP propio | Aplazado; retirada de interfaz validada por usuario 06/12; dos envíos posteriores correctos sin proveedor identificado; cola pendiente | P2 para reintroducción: ya retirados selección, configuración y transporte SMTP en código. Verificar que no existe fallback y que las solicitudes anteriores se conservan sin reenvío automático. Código histórico recuperable en Git; no continuar diagnóstico TLS ahora |
| A15 | Outlook/Hotmail | B autorización inicial Outlook no completada; diagnóstico pendiente | P1: incluido en alcance de lanzamiento; registrar Microsoft Entra, configurar cliente público y comprobar autorización, envío real y renovación |
| A16 | Cola de correo, copias PDF y restauración | I/P | P0 para canales ofrecidos: cola offline, reintento sin duplicados, incertidumbre manual, recuperación/exportación, pérdida de permisos |
| A17 | Room y migraciones | I/P | P0: actualizar conservando datos de versión anterior (Room 21→22→23); probar reinicio/cierre forzado |
| A18 | Sincronización/recuperación Firebase | I/P | P0: offline, dos dispositivos, cuenta ajena denegada, preservación de registros y coste controlado |
| A19 | Premium promocional con caducidad | N | P0: autoridad de servidor, fecha final, caducidad offline y descenso seguro sin Play |
| A20 | Seguridad de Firebase y Premium | B | P0: eliminar autoconcesión de plan, reglas verificadas y pruebas negativas |
| A21 | Eliminación de cuenta y datos | N/no localizada | P0: mecanismo seguro y verificable, reautenticación y tratamiento de datos locales/remotos |
| A22 | Publicidad y consentimiento | I/P | P1: verificar AdMob Release y privacidad; mantener desactivada si no está lista, con decisión expresa |
| A23 | Configuración y traducciones | I/P | P1: ES/EN, accesibilidad básica, tema/moneda/fuente, sin pantallas engañosas |
| A24 | Firma, APK Release, distribución y actualización web | N/P | P0: APK firmado, descarga HTTPS, integridad, actualización sin borrar datos, compatibilidad futura Play |
| A25 | Diagnóstico y pruebas de producción | P | P0: pruebas automatizadas y físicas, errores sin secretos, soporte, operación real simulada/comprobada |
| A26 | Contratación Premium | N | P2: no bloquea la campaña gratuita; no cobrar antes de implementar autorización y legal |
| A27 | Integraciones, multiempresa, colaboradores, módulos idioma, iOS y correo Market Sales de pago | N | P2: fuera de lanzamiento inicial |

**Criterio restrictivo confirmado el 05/12/2026:** conservar únicamente lo estrictamente necesario para el funcionamiento estable, seguro y utilizable de la primera versión. Antes de ejecutar cualquier tarea P1, justificar por qué es imprescindible; si no lo es, trasladarla a versiones posteriores, respetando la conformidad necesaria para recortar prestaciones previamente acordadas. No ampliar módulos existentes por perfeccionismo ni introducir variantes, automatizaciones o mejoras estéticas prescindibles. P0 de seguridad, integridad, privacidad y validación siguen siendo obligatorios. Esta decisión general no significa que se hayan aprobado recortes concretos de inventario o informes ni que se haya validado código. El recorte de SMTP sí queda aprobado expresamente el 05/12/2026: Gmail y Outlook/Hotmail mediante OAuth serán los únicos proveedores de envío directo por email del lanzamiento.

## 4. Cola de trabajo ordenada (prioridades y dependencias)

No cambiar el orden sin una dependencia técnica real o decisión del usuario. P0 siempre antes de publicación. Para trabajar en paralelo usar tareas separadas; no afirmar que se ejecutan sin evidencia. Cada tarea tiene ID fijo; mantener estado, resultado, rama/commit y prueba al actualizar.

| Orden / ID | Prioridad | Estado inicial | Trabajo y criterio verificable |
|---|---|---|---|
| 01 T01 | P0 | Pendiente | Confirmar rama/código local actual; reproducir build Debug; revisar discrepancias, resolver compilación y documentar commit. Si local tiene avances, incorporarlos sin perderlos. |
| 02 T02 | P0 | Bloqueado por reglas sin acceso | Proteger Firebase: inventario de colecciones, reglas de producción, identidad, propiedad y generación, negar cambios de plan desde cliente. Revisar UserRepository.updateUserPremium, AuthViewModel.upgradeToPremiumAndRestore, ConfigurationManager y SyncEngine.syncProfile; retirar caminos de autoconcesión en Release y separar permisos del perfil sincronizable. Probar accesos indebidos y alteración de plan con dos cuentas. |
| 03 T03 | P0 | Pendiente | Definir e implementar Premium Navidad: origen, fechas de vigencia, hora de servidor, caché local, expiración/renovación y política offline/reinicio. Solo administración autorizada controla concesión. UI informa fechas y modalidad. Probar caducidad durante venta, sin red, reloj manipulado, reinicio, reactivación y protección del historial. Fecha 06/01 inclusive propuesta no aprobada. |
| 04 T04 | P0 | Pendiente | Revisar coste y sincronización: SyncEngine descarga colecciones completas y WorkManager periódico 15 min; medir lecturas/escrituras reales, evitar descargas innecesarias y definir sincronización incremental o medida equivalente segura, preservar bajas y recuperación. Validar fallos de red y reintentos, concurrencia, límites y presupuesto. No contratar infraestructura sin autorización. |
| 05 T05 | P0 | Pendiente | Ejecutar regresión de núcleo A01–A08 y A17–A18, incluida fecha de hoy y Room 21→22→23. Corregir fallos reales con pruebas; no reescribir todo ni modificar acuerdos cerrados. Verificar recuperación y cambio de cuenta. |
| 06 T06 | P1 | Pendiente | Inventario mínimo: listado real, filtro/búsqueda, entradas y ajustes con coherencia en stock, valoración fiable. Historial avanzado/alertas y mejoras fuera del mínimo si el usuario acepta. Evitar dobles movimientos y pérdida de trazabilidad. |
| 07 T07 | P1 | Pendiente | Listados básicos Free y estadísticas Premium mínimas: intervalos, totales, resultado, métodos de pago, artículos más vendidos; distinguir ingresos/gastos/resultado de beneficio calculable. Gráficos, comparativas y exportaciones avanzadas pueden aplazarse con aprobación. |
| 08 T08 | P0/P1 | Parcial | Cerrar recibos: PDF y abono; compartir mediante canal funcional, cola/copia/reenvío. Alcance aprobado: retirada SMTP implementada el 06/12 (commit 8d896f40ad25e7b4b26e040cd91c2ef9b4e1c8c6); solo Gmail/Outlook. Room 23 añade provider a receipt_mail, PENDING anteriores sin proveedor pasan a ERROR revisable y SENDING a UNCERTAIN; se conservan filas, destinatario, remitente, ventas y PDF. Nuevas solicitudes vinculadas a proveedor/remitente, reenvío explícito y control de duplicados. 29 comprobaciones SQLite y 13 Kotlin aisladas correctas. Interfaz actualizada comprobada por usuario 06/12; no consta salida completa de compilación/KSP ni validación de migración/cola real. COR-01: primer recibo no recibido; dos pruebas consecutivas posteriores correctas según usuario (06/12). Cerrada como no reproducida; posible error de destinatario no confirmado. Proveedor y variante no identificados. Sin cambios de código; reabrir si reaparece. No convertir solicitudes automáticamente ni borrar PDF. Activar y validar Gmail Release y Outlook/Hotmail mediante OAuth, sin añadir proveedores. El 06/12 el usuario accede a Entra con cuenta personal; Nuevo registro bloqueado por ausencia de directorio (captura). El usuario completó el proceso de alta gratuita de Azure hasta la pantalla de bienvenida con 200 USD de crédito ofrecidos; nueva captura de Entra confirma Default Directory y formulario de registro accesible. Bloqueo de directorio superado. No consta cargo ni contratación de recursos de pago; continuidad del directorio tras periodo gratuito pendiente de comprobar. El 06/12 se confirma visualmente el registro Market Sales en Entra, tipo Usuarios de cuenta personal de Microsoft, client ID 2fdc5aac-982d-44a8-a43c-ada6e9d498d4 (identificador público). URI de redirección todavía sin configurar. Permisos de Microsoft Graph Mail.Send y User.Read delegados confirmados visualmente el 06/12, ambos sin requisito predeterminado de consentimiento administrativo; consentimiento individual pendiente. Código revisado en rama feature/v2.7-recibos-pdf: MicrosoftMail en ReceiptMail.kt implementa Device Code Flow, renovación y Graph sendMail; app/build.gradle.kts lee propiedad MS_MAIL_CLIENT_ID. No requiere URI de redirección ni secreto. El usuario confirma guardar y comprobar habilitación de flujos de clientes públicos en Entra el 06/12. Siguiente paso: incorporar el client ID público a la configuración Gradle local, compilar y probar autorización personal, envío y renovación; no alterar Gmail ni ventas. Primera prueba Android del 06/12: captura muestra Outlook seleccionado, Autorizar Outlook habilitado y mensaje «No se completó la autorización». Incidencia COR-02 abierta; determinar si se muestra código de dispositivo, si abre navegador y si falla antes o después del consentimiento. Obtener error OAuth saneado sin tokens ni códigos; no modificar Gmail ni ventas. No consta autenticación ni envío Outlook satisfactorio. Mantener WhatsApp y PDF; no anunciar compatibilidad sin probar. |
| 09 T09 | P0 | Pendiente | Recuperación de contraseña y eliminación segura de cuenta y datos, con reautenticación y coordinación de borrado remoto/local, sin resucitar registros por sincronización; enlace web de soporte/borrado. |
| 10 T10 | P1 | Pendiente | Pulir interfaz solo si impide uso, revisar ES/EN, estados, navegación, publicidad/consentimiento, eliminar accesos de prueba. Verificar anuncios fuera de cobro y Premium sin ads; sin gasto no autorizado. |
| 11 T11 | P0 | Pendiente | Preparar producción: verificar proyecto Release, Google login/firmas, reglas, cuotas, claves privadas fuera repo, compilar APK firmado. Resolver compatibilidad de clave/paquete futura Play. Verificar instalación y actualización desde web; metadatos de versión y SHA-256, flujo de actualización seguro sin instalar silenciosamente. |
| 12 T12 | P0 | Pendiente | Pruebas finales sobre APK Release: escenarios del apartado 5, dispositivos físicos y emulador, registro de incidencias, monitorización de errores y costes, documentación de versión. Usuario acepta candidata y autoriza publicación. |
| 13 T13 | P2 | Aplazado | Facturación web/Play, renovación, prueba 15 días, eventual reintroducción de SMTP y otros módulos; seguir PLAN_MAESTRO. |

T02–T04 pueden diseñarse conjuntamente; no implantar T03 antes de definir la autoridad y reglas de T02. T09 debe cerrarse aunque se trabaje en otra secuencia. Los canales externos no pueden bloquear T05 ni una venta. Los cambios de alcance P1 requieren conformidad del usuario; si se aplazan, actualizar web/marketing y ocultar funciones no listas.

## 5. Pruebas de aceptación (sobre candidata real)

Registrar versión Android/Room, variante, commit, dispositivo, datos de prueba, fecha, resultado observado y fallo. Sin evidencia, estado pendiente. Usar cuentas y datos ficticios; no exponer credenciales ni datos de clientes.

| ID | Escenario mínimo | Resultado esperado | Estado inicial |
|---|---|---|---|
| V01 | Instalar limpio y actualizar 2.6→2.7 (Room 21→22→23) o candidata real | No pérdida ni migración destructiva; recuentos/totales iguales | Pendiente |
| V02 | Demo: límites y registro | Cupos, avisos, datos separados; no transferir Demo | Parcial histórico |
| V03 | Free: cupos, catálogo, abonos y alta hoy | 10 unidades/mercado, 50/año, uno/día; manual ilimitada | Parcial histórico |
| V04 | Premium: dos mercados, catálogo y saldos | Permisos, cantidades, fechas, cierre correctos | Parcial histórico |
| V05 | Ventas/gastos/abonos con métodos distintos y arqueo | Importes y efectivo exactos; un ticket y movimiento por operación | Pendiente |
| V06 | Sin red, cerrar app, reiniciar, reconectar | Datos locales intactos, cola recuperable, sin duplicados | Pendiente |
| V07 | Dos cuentas y dos dispositivos, intentar acceso ajeno | Aislamiento, reglas remotas y conciliación segura | Pendiente |
| V08 | Recuperación Premium / decisión Free instalación vacía | Respeta permisos, sin borrado accidental ni resubida de generación antigua | Pendiente |
| V09 | Caducidad promoción, reloj y reinicio offline | Free automático según política, sin pérdida ni bloqueo de venta manual | Pendiente |
| V10 | Stock/ajustes/abonos y cálculo de informes | Totales comprobados con datos conocidos | Pendiente |
| V11 | PDF y envío, copia/visor y fallo de proveedor | Original correcto; venta no afectada; envío no duplicado; Gmail y Outlook/Hotmail comprobados; SMTP no disponible y solicitudes anteriores conservadas sin reenvío automático | Gmail Debug validado anteriormente; 29 SQLite y 13 Kotlin aisladas correctas el 06/12; interfaz sin SMTP validada por usuario; dos envíos consecutivos correctos según usuario, COR-01 no reproducida; proveedor/variante no identificados; validación restante pendiente |
| V12 | Contraseña olvidada y eliminar cuenta | Recuperar acceso, borrar lo procedente con confirmación y sin resurrección | Pendiente |
| V13 | Ads/consentimiento y navegación | No interrumpir venta; Premium sin anuncios; si ads desactivados, no solicitudes | Pendiente |
| V14 | APK firmado descargado e instalado/actualizado en físico | Firma válida, datos conservados, Release correcto, APK verificable | Pendiente |
| V15 | Consumo Firebase, logs y fallos | Lecturas medidas, umbrales/coste controlado, sin secretos en logs | Pendiente |

Comandos de referencia desde proyecto Android en Windows (ajustar a la variante y configuración reales): `.\gradlew.bat testDebugUnitTest`, `.\gradlew.bat connectedDebugAndroidTest`, `.\gradlew.bat assembleRelease`, `.\gradlew.bat signingReport`. Verificar salida real, no confundir advertencias con éxito. signingReport previo devolvió SHA-1 Debug correcta pero falló consultando Release; revisar keystore.properties privado sin subir secretos.

## 6. Decisiones pendientes y siguiente paso

- D01: confirmar fecha exacta de final de promoción y elegibilidad; propuesta: usuarios registrados hasta 6 de enero de 2027 inclusive, volver a Free el 7.
- D02: política de vigencia offline: duración de autorización, reinicios y protección de reloj, sin bloquear ventas manuales. Propuesta previa de pasar provisionalmente a Free sin verificar, pendiente de aprobación; considerar no perjudicar al comerciante durante una jornada válida.
- D03: confirmar mínimo de inventario/informes. En correo, decisión cerrada: excluir SMTP temporalmente y mantener Gmail y Outlook/Hotmail mediante OAuth. Si un proveedor incluido no puede validarse a tiempo, cualquier recorte adicional requiere aprobación del usuario.
- D04: precio y contratación posterior a campaña, coste/infraestructura y publicidad de pago: fuera de publicación gratuita inicial, pendientes.
- D05: verificar si existe versión local posterior a GitHub y actualizar referencia de código; no asumir que 2.7 es la instalada actual.

**Siguiente paso concreto: T01 y revisión de seguridad T02.** Comprobar la rama y versión local de Android Studio, preparar pruebas reproducibles y auditar reglas reales de Firebase; a continuación acordar política de promoción T03. La retirada SMTP se programó por petición expresa del usuario el 06/12 sin alterar el orden general. En la candidata actualizada el usuario ya verifica la retirada de SMTP en interfaz. COR-01 cerrada como no reproducida tras dos envíos consecutivos correctos confirmados por usuario; no dedicar más trabajo al fallo salvo recurrencia. Mantener pruebas pendientes T08/V11, incluido proveedor, variante Release y Outlook. No hay modificación de código en esta actuación. T01/T02 siguen siendo prioritarios. No comenzar a desarrollar módulos posteriores ignorando estos bloqueos.

## 7. Control documental

Leer ambos maestros antes de trabajar y antes de editar. Guardar siempre en docs/maestros con nombres fijos, subir versión interna, fecha e historial solo si cambia contenido. Cerrar tareas con evidencia, no por una promesa. Conservar trazabilidad de pruebas y fallos. Actualizar el plan maestro si el cambio altera hitos, alcance general, web, lanzamiento o comercialización. Actualizar este documento si altera estado Android, prioridades, reglas, incidencias, versiones o pruebas. Verificar commit. Si otro chat modificó el documento, integrar cambios antes de guardar. Mantener documentación del código en castellano.

## 8. Historial del documento

| Versión | Fecha | Cambio |
|---|---|---|
| 1.0 | 2026-12-05 | Estado inicial verificado en repositorio 2.7, alcance mínimo propuesto, cola de prioridades, pruebas y decisiones pendientes. No se ha modificado código funcional. |
| 1.1 | 2026-12-05 | Política restrictiva confirmada: revisar necesidad de P1 antes de ejecutar; no se modifican funcionalidades ni estados de pruebas. T01/T02 siguen siendo el siguiente paso. |
| 1.2 | 2026-12-05 | SMTP aplazado y retirada programática pendiente en T08; Gmail y Outlook/Hotmail incluidos. Actualizadas A13–A15, T08/T13, V11 y D03. Sin cambios de código ni pruebas nuevas; T01/T02 siguen siendo el siguiente paso. |
| 1.3 | 2026-12-06 | Retirada SMTP programada (commit 8d896f40ad25e7b4b26e040cd91c2ef9b4e1c8c6); Room 23 aditivo, solicitudes antiguas requieren revisión explícita, 29 comprobaciones SQLite y 13 Kotlin aisladas correctas. Falta compilar/probar Android y validar Gmail Release/Outlook. Siguiente T01/T02. |
| 1.4 | 2026-12-06 | Usuario valida retirada de SMTP de interfaz; COR-01: correo no recibido, causa y proveedor aún por identificar. Pendiente comprobar tipo de prueba y estado; no se modifica código ni se da por superada V11. |
| 1.5 | 2026-12-06 | COR-01 concretada: usuario confirma venta, elección de envío de recibo y destinatario introducido; correo no recibido. Proveedor, estado de cola y causa pendientes; sin cambios de código ni validación de envío. |
| 1.6 | 2026-12-06 | Usuario confirma dos envíos consecutivos de recibo correctos; COR-01 cerrada como no reproducida, posible error de destinatario no confirmado. Proveedor y variante no identificados. Sin cambios de código ni cierre global de V11; retomar T01/T02. |
| 1.7 | 2026-12-06 | A15/T08: intento de registro Microsoft Entra bloqueado por cuenta personal sin directorio; captura del usuario confirma aviso. Explorar alta gratuita Azure para directorio inicial; sin registro de aplicación, gasto ni cambios de código. Prioridades generales intactas. |
| 1.8 | 2026-12-06 | Alta gratuita Azure y acceso al formulario de registro Entra con Default Directory confirmados visualmente; bloqueo de directorio superado. Pendiente crear aplicación compatible con cuentas personales, verificar redirección Android, permisos y continuidad del directorio. Sin cambios de código; no consta contratación de recursos de pago. |
| 1.9 | 2026-12-06 | Registro Market Sales en Microsoft Entra confirmado por captura, compatible con cuentas personales Microsoft. Pendientes permisos delegados, redirección según código Android, configuración y pruebas de autenticación/envío. Sin modificaciones de código. |
| 1.10 | 2026-12-06 | Captura Entra confirma permisos delegados Microsoft Graph Mail.Send y User.Read configurados. Pendientes redirección, configuración Android, consentimiento individual y pruebas reales. Sin cambios de código. |
| 1.11 | 2026-12-06 | Código existente revisado: Device Code Flow y propiedad Gradle MS_MAIL_CLIENT_ID. Usuario confirma configuración de cliente público guardada. Sin URI ni secreto necesarios para este flujo. Pendiente activar compilación y probar Outlook; sin cambios de código. |
| 1.12 | 2026-12-06 | COR-02: primera prueba de autorización Outlook muestra «No se completó la autorización». Pendiente localizar fase y respuesta OAuth; no se ha modificado código ni validado envío. |
