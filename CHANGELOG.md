# 2.27 — 20-12-2026 — consulta de mercadillos cerrados

- Restaura la apertura del arqueo y resultado de mercadillos cerrados desde el calendario: la reconciliación de ventas se omite sin excepción para estados finales de cuentas registradas.
- Conserva la propiedad, las restricciones Free/Premium, los importes y datos históricos; no cambia Room ni Firebase.
- Añade una prueba instrumentada de regresión de lectura y conservación de registro, recibo y líneas.
- versionCode 31. Pendientes compilación Release y validación Android; no publicar antes de aceptación.

# 2.26 — 18-12-2026 — actualización segura web

- Detección automática de versiones estables firmadas, descarga verificada e instalación asistida solo desde el calendario.
- Canal Play separado sin descargador ni permiso de instalación; no cambia Room ni firma.
- versionCode 30. Pendiente compilación Release y validación Android.

# 2.25 — 18-12-2026 — identificador legible de recibos

- Los nuevos recibos usan el formato compacto «RC» + hora local HHmmss + sufijo de idioma (por ejemplo, RC214735-ES), en lugar de exponer un UUID en el IdRecibo.
- Se comprueba la clave primaria local y se avanza un segundo si el código ya existe. No se altera el historial ni los identificadores de recibos anteriores.
- No cambia el esquema Room.
- versionCode 29. Compilación y prueba de un recibo nuevo pendientes.

# 2.24 — 18-12-2026 — corrección de recibos PDF

- Identifica explícitamente el número como «IdRecibo» en el encabezado del PDF, conservando el identificador único completo.
- Muestra el nombre del mercadillo con la etiqueta «Mercadillo», separado de los datos de empresa.
- versionCode 28. Room permanece sin cambios.
- Compilación y prueba de impresión pendientes.

# 2.19 — 14-12-2026 — avisos de vencimiento Premium

- Al detectar en Firestore una suscripción cancelada al final del periodo y con Premium vigente, programa avisos locales tres días antes y el último día, a las 10:00 hora local cuando sea posible.
- Ambos avisos incluyen acceso directo al portal web para renovar/reactivar.
- Cada aviso vuelve a comprobar en Firestore el estado Premium, la cancelación y la fecha exacta de vencimiento; la reactivación o un cambio de periodo invalida los avisos pendientes.
- Añade permiso Android 13+ para notificaciones; se solicita cuando existe una cancelación programada.
- La sincronización de metadatos de Stripe con Firestore se realiza desde webhooks firmados; no modifica el derecho Premium ni activa cobros.
- Corrige el worker para usar cuerpo de función compatible con retornos anticipados, propaga la cancelación de coroutine y controla la posible revocación del permiso al enviar; elimina la comprobación de versión redundante para minSdk 26.
- versionCode 23; Room permanece en 23. Pendiente compilación y prueba Android real de cancelación, avisos y reactivación.

# 2.18 — 10-12-2026 — modalidades Free y Premium

- Cupos de catálogo activo, exclusión de categoría protegida y cómputo de líneas de venta, no unidades.
- Favoritos, precio de catálogo en carrito y cierre anticipado exclusivos de Premium; descarte de carritos y arqueo Free simplificado.
- Historial Free restringido en calendario y Listados; suspensión de envíos y generación PDF al perder Premium, reautorización manual y recuperación de planificación futura.
- Actualiza textos ES/EN y pruebas de política; versionCode 22, Room 23. Pendiente compilación, pruebas Android y revisión de rutas alternativas y cuotas multidispositivo.

# 2.17 — 08-12-2026 — límites Free de mercadillos

- Reduce de 50 a 35 el máximo de mercadillos Free por año natural de celebración.
- Free no puede crear un mercadillo con fecha de hoy, tampoco reprogramar uno futuro para hoy; Premium mantiene esa posibilidad.
- Mantiene la fecha de hoy permitida para Premium, un mercadillo por fecha y el cupo anual para Free; el resto de reglas no cambia.
- Añade mensajes localizados en español e inglés.
- versionCode 21; Room permanece en 23. Pendientes compilación y aceptación Android.

# 2.16 — 07-12-2026 — correcciones de Listados

- Free puede consultar desde «Listados» los mercadillos de cualquier año; el filtro «Este año/Todos los años» continúa disponible para Premium.
- Los gastos y resultados de las tarjetas individuales y del resumen Premium incluyen la cuota de inscripción del mercadillo, con redondeo monetario a dos decimales.
- versionCode 20; Room permanece en 23. Pendiente compilación y aceptación Android.

# 2.15 — 07-12-2026 — opciones futuras en Listados

- Añade en «Listados» las opciones Premium Gráficas, Comparativas entre mercadillos, Exportar PDF/CSV y Rentabilidad por artículo, visibles como «Próximamente» y sin acción.
- Actualiza traducciones española e inglesa.
- versionCode 19; Room permanece en 23. Pendiente compilación y aceptación Android.
- Corrige los verificadores locales para cubrir varias entidades Room en un mismo archivo y evita un falso positivo al revisar el PDF bilingüe.

# 2.14 — 07-12-2026 — actualización del permiso Premium en asignación de saldo

- La pantalla de asignación de saldo observa el estado Premium y espera a que el plan se resuelva antes de mostrar las opciones; refleja al instante los cambios de modalidad mientras permanece abierta.
- versionCode 18; Room permanece en 23. Pendientes compilación y prueba Android.

# 2.13 — 07-12-2026 — listados e informes y recuperación de contraseña

- Implementa el listado de mercadillos para cuentas registradas Free y Premium.
- Añade en Premium informes por año actual o historial completo: número de mercadillos, ventas netas, gastos, resultado, ventas por método de pago y diez artículos más vendidos con abonos restados.
- Añade acceso a «Listados» en el menú lateral y recuperación de contraseña por correo desde el acceso, con respuesta genérica para no revelar si existe la cuenta.
- Inventario, compartir recibos por WhatsApp y la preferencia de pregunta posventa quedan incluidos desde la candidata anterior.
- versionCode 17; Room permanece en 23. Pendientes compilación y aceptación en Android.

# 2.12 — 07-12-2026 — acceso al Inventario

- Añade «Inventario» al menú lateral, junto a «Artículos», con su icono localizado.
- Demo muestra el aviso de acceso para usuarios registrados; las cuentas Free siguen protegidas por la ruta Premium y Premium abre la pantalla.
- versionCode 16; Room permanece en 23. Compilación y prueba de navegación pendientes.

# 2.11 — 07-12-2026 — inventario mínimo Premium

- Sustituye la pantalla vacía de Inventario por un listado de artículos con control de existencias y búsqueda por nombre.
- Muestra unidades, coste total conocido calculado con el coste unitario registrado y avisa cuántos artículos no tienen coste para no incluirlos en la valoración.
- Añade entradas de unidades y ajustes por recuento físico. El ajuste aplica primero las ventas locales pendientes dentro de una transacción Room, evitando que el recuento se descuente otra vez; después se solicita la sincronización persistente.
- versionCode 15; Room permanece en 23. Compilación y prueba en dispositivo pendientes.

# 2.10 — 07-12-2026 — paleta de marca y splash

- Sustituye la paleta rosa ciruela por tonos pastel de terracota, salvia, miel y crema tomados del icono actual.
- Actualiza los temas claro y oscuro, los colores Android XML y los colores de las barras del sistema.
- El splash Compose y el splash nativo Android 12+ usan el arte del icono de Market Sales y fondos coordinados con la paleta.
- versionCode 14; Room permanece en 23. Compilación y revisión visual en Android pendientes.

# 2.9 — 07-12-2026 — corrección visual de ajustes de recibos

- Corrige la disposición del texto, el interruptor y la explicación de la preferencia posventa para evitar que el título se estreche letra por letra y se solape.
- versionCode 13; actualización de 2.8. No cambia Room ni las reglas de negocio.
- Compilación y comprobación visual en Android pendientes.

# 2.8 — 07-12-2026 — compartir recibos por WhatsApp y preferencia posventa

- Se permite abrir el intercambio del PDF por WhatsApp o WhatsApp Business aunque Market Sales no detecte conexión; el usuario elige el chat y confirma el envío desde WhatsApp.
- En Ajustes, el interruptor explica que activado pregunta si se desea enviar el recibo al terminar cada venta y desactivado suprime esa pregunta.
- versionCode 12; actualización de 2.7. Compilación y pruebas de dispositivo pendientes; no marcar como Release validada hasta completarlas.

# 2.7 — 27-11-2026 — recibos PDF (candidata para pruebas)

- 06-12-2026: se retira la opción y el transporte directo SMTP, conservando su implementación en Git. Solo Gmail OAuth y Outlook/Hotmail mediante Microsoft Graph; WhatsApp y PDF intactos. Room 23: migración aditiva 22→23 para vincular cada solicitud a su proveedor y remitente. Las solicitudes anteriores sin proveedor requieren revisión expresa; no se borran ni se cambian automáticamente de cuenta. Pruebas Android pendientes.

- Diagnóstico de conexión SMTP: en la comprobación inicial, mostrar clases de excepción y código SMTP sin exponer credenciales; para fallos de conexión SSL realizar una comprobación independiente TCP/TLS/saludo 220 desde Android, sin autenticar ni enviar correo. No se modifica la confianza TLS ni el transporte Gmail.

- Configuración SMTP: el botón Comprobar y guardar permanece disponible salvo durante una operación en curso; las validaciones se muestran al pulsar con un mensaje específico. Usuario SMTP opcional. No se altera el transporte ni la autorización Gmail.

- Gmail OAuth y envío real de recibos confirmados por el usuario en emulador. Se sustituye el texto de prueba por confirmación profesional de configuración, común a todos los proveedores y dirigida únicamente a la propia cuenta. Verificación pública de Google pendiente.

- Gmail sustituye SMTP/contraseña de aplicación por Google Identity Services + Gmail API, selección de cuenta independiente de Firebase, permiso de envío mínimo y reobtención de tokens desde Android. Configuración de Google Cloud y pruebas reales pendientes. Sin migración Room.

- Corrección SMTP durante pruebas: preparación MIME explícita compatible con Android, diagnóstico por fase sin secretos, selección 465 SSL/TLS o 587 STARTTLS para Gmail y emparejamiento de puertos habituales en SMTP manual. No se ha comprobado el envío real.

- Corrección durante pruebas de aceptación: alta directa de mercadillos en la fecha de hoy, comparación por día civil en zona Europe/Madrid y validación única de cupos en Room; reprogramar a hoy activa inmediatamente el mercadillo. Sin cambios de esquema ni de límites Free/Demo.

- Recibos Premium con instantánea local transaccional, PDF A4 y abonos con referencia al original; Free/Demo sin PDF.
- Visor interno, logotipo opcional local, aviso de empresa, preferencia de solicitud por dispositivo y consulta/reenvío desde ventas.
- SMTP TLS (Gmail con contraseña de aplicación y otros proveedores), integración Microsoft Graph preparada para Outlook/Hotmail, pendiente de registrar cliente público y validar.
- Cola local por cuenta/dispositivo, reintentos controlados con WorkManager, WhatsApp mediante compartición explícita, sin infraestructura de correo de pago.
- Copia externa voluntaria mediante SAF y exportación/recuperación manual; ningún archivo PDF ni logotipo en Firebase.
- Room 22, migración 21→22 aditiva y metadato de elegibilidad PDF sincronizado; 16 comprobaciones SQLite ejecutadas. Pruebas instrumentadas añadidas, no ejecutadas; compilación Android pendiente.
- Correo Market Sales con suplemento reservado para fase comercial. Ver docs/IMPLEMENTACION_2_7.md.

# 2.6 — 27-11-2026 — adaptación de modalidades

- Aceptada por el usuario tras pruebas parciales en Android Studio, incluido el alta rápida Premium desde calendario. Respaldo `backup/v2.6-validada`. No implica ejecución de todas las pruebas técnicas pendientes.

- Free: 10 unidades positivas de catálogo por mercadillo, venta manual ilimitada y abonos sin recuperar cupo. Premium sin límite de catálogo.
- Free: 50 mercadillos por año natural de celebración, incluyendo cancelados y eliminados, y uno activo por día; Premium sin esos límites y alta rápida desde calendario.
- Configuración básica y actualización manual disponibles para cuentas registradas. Inventario, empresa y saldos reservados a Premium. Arqueo y cierre común, incluidos arqueos pendientes tras perder Premium.
- Conservación de costes, stock y datos históricos al bajar a Free. Conciliación de planificación futura sin borrar operaciones y protección de grupos antiguos con fecha de alta desconocida.
- Anuncios de pantalla completa fuera de los flujos de venta, cobro y gastos. Demo mantiene sus reglas.
- Room 20 → 21 mediante migración aditiva; versionCode 10, versionName 2.6. Documentación interna en castellano.
- Consultas SQLite nuevas y política Kotlin aislada comprobadas; compilación, ejecución Android y pruebas Firebase pendientes. Ver docs/IMPLEMENTACION_2_6.md.

# 2.5 — 27-11-2026 — limpieza y documentación interna

- Base: 2.4 aceptada por el usuario; respaldo `backup/v2.4-validada`.
- Limpieza de implementaciones comentadas y documentación en castellano dentro de los archivos Kotlin y Gradle. Se conservan los comentarios explicativos.
- No se cambia deliberadamente la lógica, dependencias, esquema Room ni reglas de negocio. versionCode 9, versionName 2.5.
- Compilación y pruebas de ejecución Android pendientes de validar.

# 2.4 — 27-11-2026 — candidata para pruebas

- Lote conjunto de correcciones de sincronización local/Firebase, separación de cuentas y empresa, bajas de catálogo, categoría protegida, saldos múltiples y asignación transaccional.
- Abonos por método real de devolución con recibo propio y stock persistente; movimientos de stock entre dispositivos.
- Fechas comparables, importes de dos decimales, estados automáticos y migración Room 19→20 sin borrado de la base actual.
- Restauración Premium reservada y reinicio con confirmación adicional y tarea persistente; la compra comercial de Premium continúa pendiente.
- Firma privada y anuncios por variante. Preferencias visuales locales por dispositivo.
- SQLite y revisión de consultas ejecutados; compilación Android/Firebase pendientes. Detalle y aceptación: docs/IMPLEMENTACION_2_4.md.

# Historial de versiones

## 2.3 — 2026-11-25

- F07: guarda movimientos pendientes de stock en la misma transacción que el ticket y sus líneas. Un fallo posterior no invalida la venta.
- Aplica cada descuento y su confirmación en una transacción independiente; reintenta en segundo plano y al abrir la app, también sin conexión.
- Serializa subidas de artículos y confirma únicamente el estado enviado para no perder descuentos que entren durante una subida.
- Room 18 → 19: añade la tabla de movimientos sin borrar datos ni reprocesar ventas antiguas. No admite volver a una base de datos anterior borrándola.
- Incluye pruebas instrumentadas de recuperación, concurrencia y migración; pendientes de ejecutar en Android.
- F11 de la versión 2.2 validada por el usuario.


## 2.2 — 2026-11-25

- F11: al confirmar una venta Premium, descuenta los productos con control de stock independientemente de la pestaña seleccionada.
- Mantiene las reglas de Premium, artículo con control de stock y conceptos manuales sin movimiento de existencias.
- Cambio de negocio confirmado por el usuario. Prueba manual pendiente: stock 10, vender 2 y finalizar desde Manual o Productos debe dejar 8.
- No modifica todavía la transacción integral de stock (F07), la lógica de abonos ni el esquema Room.


## 2.1 — 2026-11-25

- F03: corrige contarPorUsuario de MercadilloDao para contar mercadillos del propietario, en lugar de categorías.
- Añade prueba Room con cantidades distintas de categorías y mercadillos y aislamiento entre propietarios.
- La Demo 2.0 ha sido probada por el usuario e incorporada a master; respaldo backup/v2.0-validada.
- Room permanece en 18; no se cambia el esquema ni se modifican datos existentes.


## 2.0 — 2026-11-25

- Separa Demo local, cuenta gratuita y Premium; conserva cuentas y sesión persistente.
- Demo: 1 mercadillo, 1 categoría, 1 artículo y 10 tickets; permite ventas en cualquier estado, gastos y arqueo.
- Bloquea abonos, borrado del mercadillo, asignación de saldo, Perfil, Utilidades y cambios de configuración en Demo.
- Añade aviso fijo y acceso a registro/login; confirma que los datos Demo no se trasladan a las cuentas.
- Excluye Demo de sincronización y recuperación, y conserva el derecho Premium de restauración en instalaciones vacías.
- Guarda límite de tickets, cabecera y líneas en una transacción local, con identificadores únicos y subida en segundo plano.
- Room continúa en versión 18; no se eliminan ni reasignan datos de cuentas.


## 1.2 — 2026-11-25

- Completa claves de traducción en español e inglés para Utilidades, Perfil, empresa y pagos.
- Aplica el idioma seleccionado en el menú lateral, mensajes de acceso y sincronización, descripciones de estados y etiquetas de accesibilidad.
- Corrige dos avisos en inglés dentro del diccionario español.
- Añade comprobación automática de claves, duplicados, parámetros y argumentos de idioma.
- Incorpora revisión funcional y técnica de módulos, funciones incompletas y mejoras propuestas.


## 1.1 — 2026-11-25

- Permite consultar desde el calendario los datos de mercadillos cancelados en modo de solo lectura. Corrección validada por el usuario en Android Studio.
- Configuración muestra la versión real de la aplicación mediante BuildConfig.VERSION_NAME.
- Se establece la numeración MAYOR.MENOR y el incremento de versionCode por entrega.

## 1.0 — Versión anterior

- Versión de partida anterior a la implantación de este historial.
