# MARKET SALES — PLAN MAESTRO

**Versión del documento: 1.35**  
**Última actualización: 2026-12-08**  
**Nombre permanente: MARKET_SALES_PLAN_MAESTRO.md**  
**Documento complementario: MARKET_SALES_ESTADO_APP.md**  
**Fuente canónica de ambos: NuskySoft/Market_Sales_Good, rama docs/maestros, directorio docs/**

## 1. Misión y decisiones vigentes

**Estado de candidata 07/12:** la rama `feature/v2.7-recibos-pdf` contiene la candidata 2.16, versionCode 20 y Room 23; último commit `206cf2bb1db4bf41663fad2f0432770f68dae8d4`. Listados ahora conserva el historial en Free y descuenta las cuotas de inscripción en gastos/resultados. `git diff --check` pasa. La compilación no pudo iniciarse porque el entorno no tiene red para descargar Gradle 9.5.0. No hay APK firmado ni aceptación Android; T13 sigue bloqueando la 1.0. El borrado de cuenta queda aplazado a versiones posteriores por decisión del usuario.


**Auditoría estática exhaustiva de la candidata 2.15 (07/12/2026):** revisado el commit `57c207a901d92aedb20b3ee3f1d699054163bc3a` (522 archivos versionados; 172 Kotlin/28.168 líneas). Se detectaron dos correcciones necesarias en T07/Listados: el historial de años anteriores estaba restringido a Premium aunque la matriz lo declara común, y el resultado restaba gastos sin incluir la cuota de inscripción del mercadillo. Ambas correcciones se incorporan a la candidata 2.16. La suscripción Premium y la eliminación de cuenta continúan ausentes y son P0 de 1.0. WhatsApp/preferencia de recibo y UMP/AdMob aparecen implementados; WhatsApp aún no está validado en la Release del usuario.


**Ajuste de ejecución solicitado el 07/12:** el usuario pide implementar en una sola candidata todas las modificaciones de app que estén suficientemente definidas, dejando para después únicamente las que dependan de datos, decisiones o recursos ausentes. Se agrupan T06, T07 y la recuperación de contraseña en la candidata 2.13 y se cierra con validación integrada; no se afirma que esté probada o publicada. La eliminación segura de cuenta, fecha/promoción, firma Release y otros bloqueos externos permanecen aplazados. Esta instrucción modifica la pausa entre bloques, no reduce controles P0 ni autoriza publicar Release o tocar datos reales.

**Metodología aprobada el 07/12:** continuar desarrollo por bloques completos en un chat Work, utilizando Codex cuando esté efectivamente disponible y configurado para trabajar sobre el repositorio. Priorizar terminar funcionalidades mínimas pendientes antes de regresión general. Secuencia inicial: T06 Inventario, T07 Listados y Estadísticas (separables), T09 recuperación de contraseña, T08 cierre de recibos, T10 publicidad/consentimiento y pulido imprescindible, T03 promoción aplazada a momento oportuno, T11 distribución/actualización; T05/T12 regresión general y aceptación de candidata después de cerrar funcionalidades, sin aplazar pruebas específicas de cada bloque ni controles críticos de seguridad. Web definitiva y lanzamiento después, Play en paralelo. Antes de cada bloque, leer ambos maestros y código real, comprobar rama/estado local y dependencias, acordar alcance y criterios cuando haya decisiones de producto pendientes; ejecutar cambios coherentes, compilar y probar si entorno disponible, informar limitaciones, no marcar como validado sin evidencia. Usuario valida bloque antes de avanzar. Sin ampliar alcance ni publicar Release o tocar datos reales sin autorización. Mantener documentos maestros actualizados y verificados.

Publicar una primera versión estable y segura de Market Sales antes de Navidad de 2026, aprovechando los mercadillos navideños. Objetivo de planificación: 16 de diciembre, propuesto, no comprometido. No esperar a Google Play: primera distribución directa desde la web propia mediante APK Release firmado y HTTPS. Google Play avanza en paralelo. Se sustituye el planteamiento anterior de lanzamiento exclusivamente mediante Play; no se cambian las reglas de negocio ya aprobadas.

Orden obligatorio aprobado por el usuario:
1. Terminar una aplicación estable.
2. Terminar la web definitiva.
3. Poner en producción la actividad comercial y la publicidad.
4. En paralelo, crear la nueva cuenta de desarrollador y avanzar hacia Google Play, sin bloquear 1–3.

Principios: no ampliar alcance sin autorización; no sacrificar seguridad, persistencia, precisión de las cuentas o privacidad por una fecha; no dar por hecho algo no probado. No contratar servicios, gastar dinero, activar anuncios de pago, cambiar precios ni publicar en producción sin autorización correspondiente. Distinguir publicidad dentro de la app (AdMob) de promoción comercial externa. No prometer resultados comerciales.

**Decisión del repaso del 07/12/2026 — Listados Premium avanzados:** las gráficas, comparativas entre mercadillos, exportación PDF/CSV y rentabilidad por artículo se dejan para versiones posteriores. En la 1.0 deben aparecer dentro de Listados como opciones Premium desactivadas con el texto «Próximamente».

**Decisión del repaso del 07/12/2026 — anuncios en Free:** el usuario confirma que los anuncios deben estar activos en Free desde la 1.0. Premium permanece sin anuncios. La confirmación no cambia por sí sola el tratamiento de Demo recogido previamente ni autoriza campañas publicitarias de pago. El usuario aclara el 07/12 que la integración de anuncios de la aplicación está hecha y activa desde el verano de 2024; la revisión de la rama actual confirma UMP, banners, intersticiales, exclusión de Premium e IDs de prueba/Release. No volver a registrar AdMob/UMP como funcionalidad pendiente salvo incidencia o regresión concreta.

**Decisión del usuario (07/12/2026) — eliminación de cuenta y datos:**
 se aplaza a una versión posterior a la 1.0. La función no se implementa en el alcance actual ni bloquea la primera producción. Revisar la obligación y el flujo de borrado antes de publicar en Google Play o cuando se recupere esta prioridad. Esta decisión sustituye la aprobación anterior de incluirla en 1.0.

**Decisión del repaso del 07/12/2026 — control de suscripción Premium:** el usuario confirma que el control de suscripción no se aplaza y forma parte de la versión 1.0 junto con Demo, Free y Premium. El código actual solo lee `esPremium` y carece del ciclo de suscripción/provisión. El alcance se basa en las reglas ya acordadas para mensual/anual, prueba única de 15 días, cancelación con acceso hasta fin de vigencia y reactivación. Proveedor, precios y condiciones de cobro siguen pendientes; no se activarán cargos sin autorización. La campaña promocional T03 permanece temporalmente aplazada y se trata por separado.

**Decisión del repaso del 07/12/2026 — punto 5:** el Inventario Premium se incluye en 1.0 con alcance mínimo: lista/búsqueda, entradas/ajustes y valoración con coste registrado. El historial independiente de movimientos y los avisos de stock mínimo se dejan para versiones posteriores. La candidata requiere validación Android antes de marcarse como probada.

**Decisión del repaso del 07/12/2026 — punto 4:** Operaciones del comerciante es imprescindible para la 1.0 y está completado/probado en entorno real según confirmación del usuario. La validación no se extiende a costes, stock o inventario.

**Decisión del repaso del 07/12/2026 — punto 3:** Mercadillos y catálogo son imprescindibles para la 1.0 y están completados/probados según confirmación del usuario, también en entorno real. El Estado de la app registra la validación general sin atribuir pruebas no comunicadas a cada subcaso.

**Decisión del repaso del 07/12/2026 — modalidades de lanzamiento:** el usuario confirma que Demo, Free y Premium, con el reparto establecido en `docs/MATRIZ_FREE_PREMIUM.md`, forman parte del alcance de la versión 1.0. Esta decisión de producto no certifica la validación técnica de cada modalidad y no resuelve el ciclo comercial de suscripción, la caducidad, la provisión administrativa ni los precios, que deben revisarse por separado.

**Criterio restrictivo de lanzamiento — confirmado por el usuario el 05/12/2026:** se aplaza a versiones posteriores todo lo que no sea estrictamente necesario para que la primera versión funcione de forma estable, segura y utilizable. Ante cada propuesta, demostrar su necesidad para el lanzamiento; si no es imprescindible, registrarla como mejora futura sin desarrollarla ahora. Aplicar también a la web y la preparación comercial. No confundir reducción de alcance con renuncia a seguridad, integridad de datos, obligaciones aplicables o pruebas esenciales. Mantener el orden de prioridades aprobado y no reabrir decisiones cerradas; concretar recortes de prestaciones previamente acordadas antes de modificar el código o la oferta pública.

**Norma arquitectónica obligatoria, reafirmada por el usuario el 06/12/2026 (P0):** toda alta, edición y baja de datos de negocio sincronizables se confirma primero en Room, dejando pendiente persistente; tras la confirmación local se solicita automáticamente la subida a Firebase si existe conectividad. Sin red o ante fallo no se pierde el pendiente; al recuperar conexión se reintenta automáticamente, sin reiniciar la app, pulsar botones ni exigir intervención o avisos rutinarios. Solo la confirmación del servidor permite marcar una revisión como sincronizada; preservar cambios concurrentes, aislamiento de cuentas y bajas. Demo, credenciales, preferencias exclusivamente locales y autoridad de suscripción no se convierten en datos de escritura remota por esta norma. La auditoría y prueba de todas las tablas y rutas de escritura es condición de lanzamiento, no una mejora posterior. No intervenir en Release hasta validar la transición.

**Decisión del usuario (08/12/2026) — revisión de Free antes de producción:** antes de publicar Market Sales 1.0, revisar si la modalidad Free debe tener límites más restrictivos. Presentar la propuesta concreta y sus efectos para que el usuario la apruebe. Hasta que se decida, conservar la matriz y límites actuales; no aplicar recortes por inferencia.

**Mejoras posteriores a 1.0 solicitadas por el usuario (08/12/2026):**
- **Multiempresa:** registrar como mejora futura Premium. Definir separación de empresas y datos, cambio entre empresas y alcance de perfiles antes de implementarla.
- **Integración con un TPV SumUp:** investigar la integración de cobros desde la app y documentar requisitos técnicos, comerciales y experiencia del pago. La modalidad Free/Premium y el alcance se decidirán antes de desarrollarla.
- **Conexión con tiendas online:** estudiar futuras integraciones con WooCommerce, Shopify, PrestaShop y otras plataformas. Antes de desarrollar, definir qué datos se vinculan (por ejemplo, catálogo, existencias o pedidos), el sentido y frecuencia de sincronización, autenticación, permisos y resolución de conflictos. No forma parte de 1.0.
- **Paquetes de idiomas descargables con precio adicional:** valorar idiomas como francés, alemán y ruso, entre otros. Antes de implementarlos, definir el catálogo, el precio y el modelo de compra, descarga y gestión de los permisos. No forma parte de 1.0.

Estas mejoras futuras no amplían el alcance de la 1.0. La revisión de restricciones Free sí es un paso previo a su publicación, sin que implique de antemano reducir límites.

## 2. Fases y dependencias

| ID | Entrega | Estado inicial | Criterio de cierre |
|---|---|---|---|
| G01 | Congelar alcance mínimo y resolver decisiones abiertas | En curso | Alcance del documento ESTADO_APP aceptado; pendientes ordenados; sin ampliaciones innecesarias |
| G02 | Aplicación estable | En curso | Todos los bloqueos P0 del estado app cerrados, módulos mínimos validados, APK firmado y aceptación del usuario |
| G03 | Web definitiva | Parcial | Contenido coherente con la versión real; descarga segura, actualización, capturas, textos legales y soporte |
| G04 | Lanzamiento web y promoción | Pendiente | Autorización del usuario, APK/web publicados y comprobados, campaña activa y comunicación veraz |
| G05 | Google Play (paralelo) | Bloqueado por nueva cuenta | Registro y verificación, pruebas requeridas, ficha y AAB firmados, aprobación, continuidad de datos |
| G06 | Control de suscripción Premium web | Pendiente de definición e implementación | Contratación y gestión autenticada desde la web; aprobar proveedor, precios, obligaciones y servidor antes de activar cobros; Google Play será un canal separado posterior |

### G01–G02. Desarrollo y estabilidad

La referencia de ejecución es MARKET_SALES_ESTADO_APP.md: contiene mínimos, estado, bloqueos, criterios de aceptación y siguiente paso. No inventar un porcentaje de avance a partir de archivos de código. El 06/12 el usuario aporta las reglas actuales de Firestore Release: lectura pública y escritura por cualquier autenticado sin aislamiento. Incidencia SEC-01 crítica, bloquea producción; el usuario confirma que utiliza Release habitualmente y rechaza expresamente cerrar el acceso a Firestore. Mantener el servicio y la sincronización de su instalación; preparar y probar con datos ficticios en Debug/emulador reglas compatibles y autoridad Premium, con despliegue coordinado y autorización antes de tocar Release. El 07/12, tras actualizar APK Release 2.7 preservando datos, validar sincronización y tres simulaciones mínimas, el usuario informa de funcionamiento correcto tras el paso de publicación de firestore.rules. Transición operativa positiva según usuario; falta evidencia independiente de versión activa y verificación exhaustiva de reglas. No repetir pruebas manuales redundantes; conservar comprobaciones automatizadas pendientes. No borrar datos ni interrumpir deliberadamente el servicio. No consta evidencia de acceso indebido efectivo. El usuario decide el 07/12 aplazar temporalmente T03 (promoción Premium Navidad), sin cancelar el compromiso ni su necesidad antes de anunciarla. Avanzar con T05 (regresión del núcleo, reutilizar pruebas ya superadas y centrarse en brechas reales de Demo/Free); después retomar T03 en momento oportuno. Cerrar primero seguridad y datos, luego funcionalidades mínimas y pruebas de producción. No hacer migraciones destructivas. No borrar datos para resolver errores. Mantener backups de código y conservar firma Release. Los recibos y sus envíos no deben bloquear una venta. No presentar como disponibles proveedores de correo no preparados.

**Recorte de alcance aprobado el 05/12/2026:** los únicos proveedores de envío directo de recibos por email para la primera versión serán Gmail y Outlook/Hotmail mediante OAuth. SMTP de dominio propio se aplaza a versiones posteriores; queda fuera del camino crítico. Retirada de SMTP programada el 06/12/2026 en la candidata 2.7 (T08; commit 8d896f40ad25e7b4b26e040cd91c2ef9b4e1c8c6), interfaz validada por el usuario el 06/12 (solo Gmail y Outlook/Hotmail); dos envíos consecutivos de recibo recibidos correctamente según usuario el 06/12; COR-01 no reproducida, posible error de destinatario no confirmado; proveedor y variante no identificados. Adaptar posteriormente la web, el manual y la promoción, sin anunciar SMTP. La generación de PDF y WhatsApp no cambian. Gmail está probado en Debug, no en producción. El 06/12 el usuario confirma que Outlook/Hotmail ya envía correos correctamente tras las correcciones de autenticación; COR-02 cerrada para el escenario probado. Pendientes validación Release, renovación y pruebas completas del módulo; no consta dispositivo/variante de la última prueba ni verificación específica del PDF adjunto.

### G03. Web definitiva

Repositorio: NuskySoft/marketsales-web. PR #3 «Rediseñar Market Sales para clientes» se integró en `main` (merge `85b766332ba2353e89c47dae89965fe94a22e03d`). El rediseño completo está visible en el dominio: portada, identidad visual, navegación, funciones, modalidades, guías, FAQ, privacidad y soporte. PR #4 se integró después (merge `aaf4d65b0ac164e83a84169f737ff7052cbcb050`), junto con ajustes de copy en `main`. En la revisión pública del 07/12 se ve el diseño de PR #3, pero algunas páginas aún muestran el texto anterior a los últimos ajustes. Por tanto, el rediseño está publicado; la publicación del último contenido de `main` no queda confirmada. El usuario mostró previamente que existe el script `~/scripts/deploy-marketsales.sh` en cPanel; no se ha ejecutado desde este entorno ni se ha verificado aquí su comportamiento. Siguiente paso: publicar la última versión de `main` con el procedimiento ya usado en cPanel y volver a revisar las páginas públicas.

| ID | Elemento | Estado actualizado |
|---|---|---|
| W01 | Portada, funciones, modalidades, FAQ, novedades y manual | Rediseñadas y reescritas para usuarios. Explican el ciclo de un mercadillo, ventas, catálogo, gastos/cuotas, arqueo, recibos por correo, sincronización, Demo/Free/Premium y guías. El contenido separa las funciones actuales de las opciones Premium «Próximamente» sin referencias a candidatas, compilaciones ni estados internos. |
| W02 | Diseño, móvil, accesibilidad y capturas reales | Nueva línea visual verde bosque, salvia, terracota y crema; navegación común y estilos adaptables. Portada usa ilustración vectorial original e icono real de la app; no se inventan capturas. Revisión visual pública en escritorio realizada; no se hizo una comprobación separada en viewport móvil. El usuario indicó que no dispone ahora de capturas reales de la app. |
| W03 | Privacidad y datos legales | Página de información sobre datos de la app reescrita con el tratamiento conocido. Para completar la política legal siguen faltando identidad/datos del responsable y canales oficiales para ejercer derechos; no se inventan. |
| W04 | Ayuda y soporte | Página reorganizada con guías, FAQ e instrucciones seguras para informar errores. Canal oficial de contacto pendiente. El borrado completo de cuenta sigue aplazado por decisión del usuario y no es requisito de la 1.0. |
| W05 | APK Release servido por HTTPS | Pendiente de APK 1.0 firmado y verificado, SHA-256, URL y pasos de instalación/actualización. No se inventa enlace de descarga. |
| W06 | SEO y enlaces | Sitemap actualizado para las 20 páginas públicas. Revisión estática de enlaces internos: cero rutas rotas. Portada, funciones, modalidades, manual y datos/privacidad se observaron en el dominio; los textos de los últimos commits de `main` aún no se reflejan todos en la revisión pública. |
| W07 | Despliegue final y comprobación | El rediseño de PR #3 está visible. Los ajustes de copy de PR #4 y posteriores permanecen en `main`, pero la versión pública comprobada todavía muestra algunos textos anteriores. Ejecutar el script de cPanel conocido y verificar después Inicio, Funciones y Guías; no afirmar que el último despliegue terminó hasta observarlo. |

La actualización abarca el diseño compartido, 20 páginas HTML, manual, preguntas, privacidad, soporte, sitemap y navegación. Las opciones de inventario y listados avanzados se muestran al usuario como Premium «Próximamente»; no se describen con términos de desarrollo. WhatsApp no se anuncia como disponible en la Release web mientras su validación en la versión estable no conste.

Control de suscripción y página de gestión: forman parte de la versión 1.0. La primera contratación y gestión de Premium se hará desde la web mediante página autenticada que muestre estado y periodo, permita gestionar renovación/cancelación y reactivar. Proveedor, precios, obligaciones comerciales, condiciones y backend siguen pendientes de definición y aprobación; por ello no se habilitan cobros ni se publican precios. Google Play se incorporará después como canal separado; una suscripción web no se convertirá automáticamente en suscripción de Play. Antes de esa transición se avisará a los usuarios de cancelación, vigencia restante y proceso para contratar en Play.

No afirmar que el sitio es un sistema fiscal de facturación ni que cumple VERI*FACTU sin validación específica. No publicar datos privados ni precios no aprobados. No activar rastreadores o formularios sin revisar privacidad. La contratación no es requisito para entregar un APK gratuito inicial.

### G04. Comercialización y publicidad
### G04. Comercialización y publicidad

Oferta de lanzamiento aceptada en principio: Premium gratuito durante Navidad, sin tarjeta ni renovación de pago automática; retorno automático a Free. Fecha exacta pendiente: se propuso hasta el 6 de enero de 2027 inclusive, no aprobada todavía. Separar promoción de la futura prueba comercial de 15 días. Confirmar condiciones antes de anunciarlas.

- Preparar propuesta de valor: registro de ventas, gastos, caja y catálogo de vendedores de mercadillos, también sin conexión.
- Preparar perfiles/canales de negocio, calendario orgánico, capturas, demostraciones y publicaciones. Coordinar con Dot solo cuando exista acceso y autorización aplicable. No afirmar delegación o ejecución sin evidencia.
- Definir público, mensajes, enlaces y medición de descargas, instalaciones, registros, uso, incidencias y conversiones cuando exista pago. No fabricar testimonios o cifras.
- Anuncios dentro de la aplicación: AdMob/UMP implementados y activos desde verano de 2024 según confirma el usuario; la rama actual contiene consentimiento, banners/intersticiales y exclusión de Premium. No reabrir este bloque sin una regresión concreta. La publicidad comercial de pago sigue requiriendo autorización expresa.
- Cualquier presupuesto de publicidad de pago requiere autorización expresa. Activar cobros solo tras acordar precio, proveedor, seguridad, obligaciones fiscales y condiciones. La gratuidad inicial no autoriza cobros futuros automáticos.

### G05. Google Play en paralelo

La cuenta anterior fue cerrada por inactividad el 8 de noviembre de 2026; el usuario actúa como particular. Crear nueva cuenta personal con autorización del coste, verificar identidad y requisitos que muestre Play Console, organizar participantes y canal cerrado (requisito de 12 participantes durante 14 días consecutivos si aplica), preparar ficha, privacidad, seguridad de datos, eliminación de cuenta y AAB. Revalidar reglas actuales cuando se ejecute. No confundir cierre de Play con cierre de Firebase. Mantener identificador de paquete y plan de firma compatible entre distribución web y futura Play App Signing; comprobarlo antes de publicar el APK. No depender de una fecha de aprobación de Google.

### G06. Control de suscripción Premium y contratación

El control de suscripción Premium forma parte de 1.0. Modelo acordado: mensual renovable, anual con descuento, prueba única de 15 días por cuenta registrada, cancelación que conserva Premium hasta fin de vigencia, sin permanencia y restauración al reactivar. La contratación y gestión inicial se realizará desde la web propia. Antes de cobrar, la web tendrá una página autenticada donde el usuario vea el estado y periodo, gestione renovación/cancelación y pueda reactivar.

Google Play se integrará en una fase posterior como canal separado. Una suscripción iniciada en la web no se transfiere automáticamente a Google Play; antes de cualquier transición se comunicará a los usuarios el fin de su suscripción web, la vigencia restante y el proceso para contratar en Play. No hacer cargos durante la transición ni dejar periodos de uso sin cubrir por error.

El código Android actual todavía no implementa el ciclo comercial ni provisión administrativa; usa `esPremium` como derecho remoto. Precios no acordados (10/100 EUR era ejemplo), proveedor de pago, servidor y condiciones comerciales siguen pendientes. Resolver y aprobar estos datos antes de habilitar compras; no aplazar la implementación del control de Premium en 1.0.
 
## 3. Calendario objetivo (no garantía)

| Fecha orientativa | Hito |
|---|---|
| 5–12 diciembre | Aplicación estable y validación Release |
| 13–15 diciembre | Web definitiva y comprobación de descarga |
| 16 diciembre | Objetivo de lanzamiento web, sujeto a aceptación |
| 16–24 diciembre | Difusión navideña y soporte |
| Desde el 5 diciembre | Preparación de Google Play en paralelo |

Si falla un criterio crítico, aplazar publicación, no ocultar el riesgo. No asumir fechas de aprobaciones externas. Revisar calendario con evidencia de avance.

## 4. Control de cambios y continuidad

Los dos documentos maestros conservan exactamente nombre, ruta y rama canónica. La versión interna es independiente de Android y de la web. Aumentar 1.0 → 1.1 → 1.2, etc., en cada actualización efectiva del documento correspondiente; aumentar mayor solo si se acuerda una revisión estructural. Actualizar fecha y una entrada de historial (decisión, cambio, evidencia y tarea siguiente). No crear archivos con sufijos de fecha o versión. No incrementar el documento que no cambió. Antes de editar, volver a leer ambos en su HEAD canónico para evitar sobreescribir cambios de otro chat; resolver conflictos sin perder decisiones. Guardar y verificar el commit y la nueva versión. Referenciar rama/commit de código afectado, no confundir documentación con código publicado. Si no hay acceso, declarar bloqueo y entregar cambios para su incorporación, no fingir actualización.

Fuentes base: docs/LANZAMIENTO_NAVIDAD_2026.md (decisión 05/12), docs/MATRIZ_FREE_PREMIUM.md, docs/IMPLEMENTACION_2_7.md, auditoría de repositorios del 05/12. Las notas históricas se conservan; este plan determina prioridades actuales y no sustituye especificaciones de negocio. Cualquier cambio de una decisión cerrada requiere aprobación.

## 5. Historial del documento

| Versión | Fecha | Cambio |
|---|---|---|
| 1.0 | 2026-12-05 | Creación del plan maestro permanente: prioridades aprobadas, lanzamiento web, campaña, Google Play paralelo y criterios de cierre. |
| 1.1 | 2026-12-05 | Política restrictiva de lanzamiento confirmada: aplazar lo no imprescindible, preservar requisitos críticos y prioridades. |
| 1.2 | 2026-12-05 | Alcance inicial de email limitado por decisión del usuario a Gmail y Outlook/Hotmail mediante OAuth; SMTP aplazado, adaptar web a prestaciones validadas. |
| 1.3 | 2026-12-06 | Retirada SMTP programada en candidata 2.7; queda validación Android y adecuación web posterior. |
| 1.4 | 2026-12-06 | Usuario confirma interfaz sin SMTP. Incidencia de correo no recibido tras actualizar; revalidación pendiente, sin cambio de prioridades. |
| 1.5 | 2026-12-06 | Dos envíos consecutivos de recibo correctos según usuario; COR-01 no reproducida, posible error de dirección no confirmado. Sin cambios de alcance ni prioridades; validaciones Release y Outlook pendientes. |
| 1.6 | 2026-12-06 | Usuario confirma funcionamiento de Outlook/Hotmail tras las correcciones OAuth; COR-02 cerrada en escenario probado. Ambos proveedores tienen pruebas funcionales positivas; validación Release y restantes pruebas pendientes. Sin cambios de alcance ni prioridades. |
| 1.7 | 2026-12-06 | SEC-01: reglas Firestore Release aportadas por usuario permiten lectura pública y escritura a cualquier autenticado; bloqueo crítico confirmado. Contención recomendada y revisión de reglas/código antes de producción. Sin cambios de alcance ni despliegue. |
| 1.8 | 2026-12-06 | Usuario confirma uso habitual de Release y rechaza cierre de Firestore. Sustituida recomendación de contención por transición compatible y probada en Debug/emulador, preservando acceso legítimo, datos y sincronización. SEC-01 sigue siendo crítica. |
| 1.9 | 2026-12-06 | Usuario reafirma como requisito P0 universal Room primero, subida automática con conexión y reintento transparente al reconectar. Auditoría y pruebas de todas las rutas de escritura obligatorias antes del lanzamiento. |
| 1.10 | 2026-12-07 | Transición de reglas Release realizada según confirmación funcional del usuario; pruebas mínimas positivas, pendiente evidencia independiente del despliegue y verificaciones automatizadas restantes. T04 validada funcionalmente. Avanzar a definición T03 sin ampliar alcance. |
| 1.11 | 2026-12-07 | Usuario aplaza temporalmente la promoción de Navidad; se prioriza T05, sin repetir pruebas funcionales ya superadas. T03 sigue pendiente antes de anunciar promoción. |
| 1.12 | 2026-12-07 | Se adopta desarrollo por bloques completos con Work/Codex, funcionalidades pendientes primero y regresión general después, conservando pruebas de cada bloque y controles P0. T03 sigue aplazada temporalmente. |
| 1.13 | 2026-12-07 | El usuario pide completar en una candidata única todas las modificaciones definidas de la app; se agrupan T06/T07 y recuperación de contraseña. Validación final integrada pendiente. Se mantienen bloqueos externos (borrado seguro de cuenta, fecha promocional, firma Release) y controles de producción. |
| 1.14 | 2026-12-07 | En el repaso conjunto, el usuario confirma que Demo, Free y Premium con el reparto de la matriz forman parte del alcance 1.0. Se registra como decisión de producto, sin declarar validación técnica completa ni resolver el ciclo comercial de suscripción/precios. |
| 1.15 | 2026-12-07 | El usuario confirma Mercadillos y catálogo como imprescindibles y completados/probados en entorno real. Se registra validación funcional general, sin inventar cobertura de subcasos concretos. |
| 1.16 | 2026-12-07 | El usuario confirma Operaciones del comerciante como imprescindible y completado/probado en entorno real. No se extiende a los bloques diferenciados de costes, stock o inventario. |
| 1.17 | 2026-12-07 | El usuario acuerda Inventario Premium mínimo para 1.0 y aplaza historial independiente y avisos de stock mínimo. La validación en Android queda pendiente. |
| 1.18 | 2026-12-07 | El usuario confirma que el control de suscripción Premium forma parte de 1.0. Se registra el ciclo ya acordado y que precios/proveedor/condiciones de cobro siguen pendientes; la campaña promocional aplazada se mantiene separada. |
| 1.19 | 2026-12-07 | El usuario confirma que Eliminar cuenta y datos es imprescindible para 1.0. Se fija la prioridad, sin dar por definidos los detalles del flujo o del alcance del borrado. |
| 1.20 | 2026-12-07 | El usuario confirma anuncios activos en Free desde 1.0 y Premium sin anuncios. Consentimiento/configuración Release pendiente; no se amplía esta decisión a Demo ni a campañas de pago. |
| 1.21 | 2026-12-07 | En Listados, se aplazan las gráficas, comparativas, exportaciones PDF/CSV y rentabilidad por artículo; se mostrarán en 1.0 como opciones Premium con el rótulo «Próximamente». |
| 1.22 | 2026-12-07 | Se actualiza el estado de la candidata GitHub a 2.15/versionCode 19/Room 23: Listados ya muestra las cuatro opciones Premium «Próximamente». Comprobaciones estáticas positivas; sin compilación Android, APK firmado ni aceptación. Siguen bloqueando el lanzamiento la suscripción (proveedor/precios/servidor), el borrado seguro y la firma/distribución Release. |
| 1.23 | 2026-12-07 | El usuario aclara que los anuncios de la app están implementados y activos desde verano de 2024. Revisión de la rama actual confirma integración UMP/AdMob, banners e intersticiales, exclusión Premium e IDs Debug/Release. Se retiran anuncios/consentimiento de los pendientes de implementación y validación de 1.0; no reabrir sin incidencia concreta. No se recompiló candidata 2.15. |
| 1.24 | 2026-12-07 | Auditoría estática del commit 57c207a: T07 requiere corregir el historial Free y el cálculo de resultado con cuotas de inscripción. T09 (borrado de cuenta) y T13 (suscripción Premium) siguen ausentes y bloquean 1.0; WhatsApp aún requiere validar Release, mientras AdMob/UMP están implementados. Sin cambios de código ni pruebas. Siguiente: arreglar T07 y continuar con los bloqueos P0. |
| 1.25 | 2026-12-07 | Se publica en la rama de desarrollo la candidata 2.16/versionCode 20 con las dos correcciones estáticas de T07/Listados. `git diff --check` pasa; la compilación no se pudo ejecutar porque el entorno no puede descargar Gradle 9.5.0. No APK, pruebas Android ni aceptación. T09/T13 siguen P0 sin implementación por dependencias de backend/proveedor y datos comerciales pendientes. |
| 1.26 | 2026-12-07 | El usuario aplaza el borrado completo de cuenta y datos a versiones posteriores; deja de bloquear la 1.0. T13/control de suscripción Premium pasa a ser el único bloque funcional pendiente. La candidata 2.16 requiere aún compilación, aceptación y entrega firmada. |
| 1.27 | 2026-12-07 | Revisión de la web en rama feature/web-1.0-content-review, commit 34e25aec: se corrigen estados obsoletos, se amplía el manual con Inventario/Listados y ciclo del mercadillo y se aclara la transición web→Google Play. No integrada ni desplegada. Capturas actuales, datos legales/soporte, APK firmado y página funcional de suscripción siguen pendientes; borrado de cuenta queda fuera de 1.0. |
| 1.28 | 2026-12-07 | Se corrige una frase contradictoria en G03: la gestión y contratación Premium desde web es alcance de 1.0, no una fase posterior. Se precisan los campos requeridos de la página y se mantiene pendiente definir/aprobar proveedor, precios, condiciones y backend antes de habilitar cobros. Google Play será canal separado posterior sin migración automática. |
| 1.29 | 2026-12-07 | La revisión web se integra en `main` mediante PR #1, merge `ba7a9a9`. No se publica en hosting: el acceso a cPanel requiere credenciales que el usuario no tiene localizadas; no se tocaron archivos. Siguiente: recuperar acceso, verificar document root, crear copia de seguridad y desplegar `public/`. |
| 1.30 | 2026-12-07 | LucusHost publica automáticamente al integrar en `main`. Se comprueba en el dominio la portada y los manuales Inventario/Listados. No se usó Terminal ni se borraron/alteraron archivos de alojamiento; no hace falta despliegue manual. Persisten capturas reales, datos legales/soporte, APK firmado y página funcional de suscripción. |
| 1.31 | 2026-12-07 | PR #2 integra enlaces directos a ciclo, Inventario y Listados en portada y menú global. La verificación pública con consulta de caché aún muestra el menú anterior; publicación de estos cambios no confirmada. Se corrige el supuesto de despliegue automático: mecanismo de LucusHost pendiente de comprobar. No se tocaron archivos del hosting. |
| 1.32 | 2026-12-07 | Se rehace la web para clientes: identidad visual nueva, navegación simplificada, explicaciones detalladas y guías coherentes; se retiran estados internos de desarrollo. PR #3 y #4 están integrados. El rediseño se ve en público, pero el último copy de main aún no aparece en algunas páginas; queda ejecutar y verificar la publicación desde cPanel. Se confirma revisión estática sin enlaces internos rotos. Capturas auténticas, datos legales/canal oficial, APK firmado y suscripción siguen pendientes. |
| 1.33 | 2026-12-08 | Se registran como trabajo posterior a 1.0 la gestión multiempresa Premium y la posible integración con TPV SumUp, pendiente de definir alcance y modalidad. Se añade como paso previo a producción revisar la restricción de Free; los límites actuales se mantienen hasta una decisión expresa. |
| 1.34 | 2026-12-08 | Se añade a las mejoras posteriores la conexión con tiendas online —WooCommerce, Shopify, PrestaShop y otras—. Se deja por definir qué datos compartir y cómo sincronizarlos; queda fuera de 1.0. |
| 1.35 | 2026-12-08 | Se añaden como mejora posterior los paquetes de idiomas descargables con precio adicional, con francés, alemán y ruso como ejemplos. Quedan por definir catálogo, precio y modelo de compra, descarga y permisos; fuera de 1.0. |
