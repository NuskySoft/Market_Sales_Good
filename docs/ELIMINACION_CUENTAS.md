# Procedimiento de eliminación de cuentas — Market Sales

Estado: preparado, pendiente de validación integral en emuladores o proyecto de pruebas. No ejecutar contra usuarios reales hasta aprobar esa validación y desplegar una versión con los accesos legales.

## Solicitud y verificación
- Política: https://marketsalesapp.es/privacidad-market-sales/
- Solicitud externa: https://marketsalesapp.es/eliminar-cuenta-market-sales/
- Contacto: lanuskysoftware@gmail.com.
- Registrar recepción, referencia del caso y plazo RGPD; identificar el proyecto Firebase y el UID correcto. Verificar control de la cuenta por un mecanismo de identidad fiable; no pedir contraseñas ni códigos. La mera coincidencia de remitente no sustituye la verificación.
- No condicionar la solicitud a que el interesado cancele Premium. Gestionar la cancelación y evitar nuevos cobros. Informar acerca de datos locales/exportados y conservación legal. No registrar credenciales ni datos de negocio innecesarios.

## Administración (solo personal autorizado)

Instalar firebase-admin en un entorno administrativo controlado, con Node compatible y dependencias revisadas. Usar ambos emuladores (Auth y Firestore) para la prueba; comprobar explícitamente los proyectos y credenciales. Para producción, utilizar Application Default Credentials autorizadas y de privilegio mínimo; no subir claves al repositorio.

Ejemplo (sustituir los valores; no copiar literalmente a producción):

```sh
node tools/account-deletion.mjs --project PROJECT --uid UID --email EMAIL
```

La primera fase es solo inspección. Revisar recuentos, titularidad y esquema desplegado; si hay nuevas colecciones, almacenamiento, integraciones o subcolecciones, detenerse y ampliar el procedimiento. Revisar también procesos asíncronos, copias, exportaciones y datos externos.

Antes de mutar: comprobar suscripción, renovar/cancelar según la solicitud y confirmar que no quedan cargos futuros ni operaciones pendientes (Stripe/Google Play según canal). No borrar indiscriminadamente facturas ni registros sujetos a conservación legal.

Para cada fase de escritura se requieren los indicadores manuales `--identity-verified --billing-cleared --confirm PROJECT/UID`. En producción se requiere además el entorno deliberado `MS_ALLOW_ACCOUNT_ADMIN=yes`. Ejecutar SIEMPRE primero `--phase freeze` con los mismos parámetros; comprobar que Auth quedó deshabilitado y que se revocaron los tokens. Registrar la hora de revocación del caso y esperar al menos 65 minutos desde aquella revocación. No reutilizar la fecha de otro bloqueo. Después, volver a comprobar el estado de facturación y procesos pendientes y ejecutar `--phase purge` con las mismas salvaguardas. No efectuar la purga si se detectan escrituras administrativas pendientes. Si hay error, dejar la cuenta bloqueada y revisar antes de reintentar.

El script elimina las colecciones conocidas por propietario, los documentos directos de usuario y, al final, Firebase Auth. Comprueba los recuentos cero y la inexistencia del usuario. No elimina automáticamente datos externos ni afirma una eliminación global.

## WordPress, Stripe, Google Play y terceros

Revisar el UID exacto en los plugins Market Sales Stripe y Market Sales Subscriptions, tanto en el ámbito real como en pruebas si procede. Revisar las opciones de checkout y trial (claves msc_stripe_checkout_ y msc_stripe_trial_ con hash de UID y ámbito), historial por sesión/suscripción, eventos y las tablas con el prefijo configurado msc_entitlement_live_v1, msc_entitlement_remote_v2 y, si existe, msc_entitlement_events. Comprobar que no hay renovaciones, sesiones abiertas ni webhooks que puedan volver a aprovisionar la cuenta; no borrar registros de otros usuarios ni eventos globales. Verificar que la versión desplegada no recrea un perfil eliminado. Eliminar o minimizar datos de vinculación no necesarios; conservar únicamente los exigidos por obligaciones legales, fiscales o reclamaciones durante su plazo aplicable, con acceso restringido. Revisar el procesador de pagos y las demás integraciones aplicables; no eliminar facturas legalmente exigibles. No hay automatización de esta parte en el script.

Informar de las copias fuera del servicio: las exportaciones y recibos enviados no se eliminan remotamente; los dispositivos offline pueden conservar datos locales. Indicar que, tras guardar información necesaria, borre los datos de la app o la desinstale en cada dispositivo, teniendo en cuenta otras cuentas locales sin sincronizar. Revisar si hay copias de seguridad del servicio y su caducidad; no prometer eliminación inmediata de ellas. Comunicar el resultado y cualquier excepción de conservación; cerrar el caso solo tras verificar todos los sistemas.

## Criterios de aceptación antes del merge y publicación
- Compilar variantes web y Play, probar español e inglés, Free, Premium y demo. Verificar enlaces en Configuración y Perfil; solicitud externa accesible sin cuenta ni app.
- En emuladores crear dos cuentas A y B con registros en todas las colecciones conocidas; probar inspección, UID/email incorrectos, proyecto equivocado, falta de confirmación, fase prematura, subcolección inesperada y reintento tras error. Probar revocación, expiración e intento de sincronización de un dispositivo offline de A, y confirmar que B no cambia.
- En entorno de pruebas verificar flujo completo de suscripción y cancelación, ausencia de cobros futuros, webhooks y limpieza de registros externos; sin cargos reales.
- Verificar eliminación de Auth y datos asociados y que no se recrean tras una sincronización; validar copias locales, exportaciones y conservación legal.
- Documentar resultado y fecha, revisar cambios, fusionar y compilar AAB Play firmado. Declarar URLs de privacidad y eliminación en Play Console y completar Seguridad de los datos conforme a la implementación real.

No se ha ejecutado ninguna eliminación real ni se han desplegado cambios de Firebase o Android.
