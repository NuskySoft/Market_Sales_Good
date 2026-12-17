# Market Sales en Google Play

Preparación del 17 de diciembre de 2026. La ficha y las pruebas están pendientes de envío a Google. Base revisada en master, versión 2.22 (26), es.nuskysoftware.marketsales, minSdk 26 y targetSdk 36.

## Ficha en español (España)

**Nombre**  
Market Sales

**Descripción breve**  
Registra ventas y gastos y cuadra la caja del mercadillo incluso sin conexión.

**Descripción completa**

¿Te cuadra la caja al recoger el puesto? Market Sales nació de esa pregunta en nuestro propio puesto de artesanía. Guarda las cuentas de cada mercadillo, feria o puesto ambulante en tu móvil.

ANTES DE ABRIR

Consulta tus próximas fechas y anota cuánto efectivo llevas para dar cambio.

MIENTRAS VENDES

Introduce el importe y una descripción o elige artículos del catálogo. Registra cómo te han pagado, en efectivo, con tarjeta o por Bizum. Si pagas un gasto, indica si el dinero sale de la caja o de tu bolsillo.

AL RECOGER

Revisa lo vendido por forma de pago y compara el efectivo que has contado con el que debería quedar. Los pagos con tarjeta y Bizum suman en ventas sin aumentar el efectivo del cajón.

INCLUSO SIN COBERTURA

Registra ventas y gastos y haz el arqueo sin internet. Con tu cuenta, los cambios se guardan en el móvil y se sincronizan automáticamente cuando vuelve la conexión. La demo sin registro guarda sus datos solo en el dispositivo.

GRATIS Y PREMIUM

La versión gratuita incluye anuncios y límites de uso. Con Premium puedes gestionar el inventario, contar por billetes y monedas, reservar cambio para otro mercadillo y recuperar datos sincronizados al cambiar de móvil.

Market Sales registra los cobros. Para recibir pagos con tarjeta o por Bizum utilizas tus medios habituales.

## Configuración propuesta

- Aplicación gratuita, categoría Empresa, idioma es-ES, con anuncios. Sitio https://marketsalesapp.es/. Soporte público confirmado: lanuskysoftware@gmail.com. Mercado inicial pendiente de confirmar.
- Preparar icono PNG de 512 × 512 y gráfico de 1024 × 500. Capturas reales con datos de prueba en este orden sugerido: arqueo, calendario, venta manual, catálogo, gastos y resumen por forma de pago.
- Texto sugerido para el gráfico: «¿Te cuadra la caja?». Subtítulo: «Tu mercadillo, con o sin conexión».
- Revisar la ficha contra la compilación final antes de enviarla.

## Compilaciones desde la raíz en Windows

- APK web con Stripe, sin cambios en el proceso habitual: `gradlew.bat :app:assembleRelease`.
- AAB para probar Play: `gradlew.bat -PmarketSalesChannel=play :app:bundleRelease`.
- Ejecutar por separado. El parámetro afecta a toda la invocación. No guardarlo en gradle.properties. Un bundleRelease sin parámetro genera la edición web y no se debe enviar a Play.
- El AAB de pruebas se genera en app/build/outputs/bundle/release/. No confundirlo con una versión aprobada para producción. Verificar el canal obtenido en el perfil con cuenta Free y Premium antes de distribuir.
- Ambas ediciones comparten paquete, datos y versión. No se instalan en paralelo en el mismo perfil Android. Validar firma y secuencia de versiones antes de actualizar entre canales.

## Antes de subir el paquete

- [ ] En NuskySoft comprobar la verificación de dispositivo y el estado de la ficha. Evitar duplicados.
- [ ] Validar en un dispositivo el perfil y las notificaciones de vencimiento de ambas ediciones. La edición Play de pruebas reconoce Premium sin redirigir a Stripe. Falta integrar Play Billing y validar los derechos en servidor antes de ofrecer compras. Evitar doble suscripción entre canales.
- [ ] Revisar los borradores de WordPress 55 (privacidad) y 56 (eliminación de cuenta). Publicar la política de privacidad real y enlazarla desde la app. Probar la solicitud de eliminación de cuenta y datos dentro y fuera de la aplicación. Documentar la conservación de datos y el efecto sobre la suscripción. El control de consentimiento de anuncios no sustituye estos pasos.
- [ ] Inventariar Firebase Auth, Firestore, AdMob, UMP y correo opcional. Revisar datos recogidos y compartidos, fines, cifrado, tratamiento local y borrado. Completar en consola Seguridad de los datos, acceso para revisión, anuncios, público, clasificación y demás declaraciones según la compilación real.
- [ ] Comprobar el certificado de la APK web y usar la misma clave de firma de aplicación en Play si se mantienen paquete y actualizaciones cruzadas. Diferenciar clave de subida y clave de firma. No guardar claves, contraseñas ni credenciales de revisión en Git.
- [ ] Reservar un versionCode superior a todos los distribuidos. Generar el AAB de la variante Play en el equipo de firma. Usar el comando Play indicado arriba. Verificar el paquete y la firma antes de subir. Comprobar huellas de firma en Firebase y Google.
- [ ] Ensayar actualización desde la APK web sin desinstalar. Verificar cuenta, saldo, ventas pendientes y acceso Premium. Probar también una instalación limpia.

## Guion para la prueba cerrada

Usar datos ficticios. Registrar versión, modelo, Android, fecha, resultado observado y comentarios sin datos personales. No hacer cargos reales ni pulsar anuncios.

1. Probar la demo sin cuenta. Después iniciar sesión con una cuenta de prueba y preparar con antelación un mercadillo con 100 € de cambio.
2. En modo avión, registrar 185 € en efectivo, 75 € en Bizum y 60 € en tarjeta. Combinar ventas manuales y por artículo.
3. Registrar 15 € de gastos pagados desde caja. Verificar 320 € vendidos y 270 € de efectivo esperado. Contar 260 € y comprobar que faltan 10 €. Corregir a 270 € y cerrar.
4. Recuperar la conexión. Comprobar sincronización automática, cierre y ausencia de movimientos duplicados tras reiniciar.
5. Con Premium, reservar el cambio para otra fecha y recuperar los datos en otro dispositivo tras sincronizar. Revisar que Free no ofrece funciones exclusivas.
6. Comprobar la política de privacidad y los dos mecanismos de eliminación con una cuenta desechable. Revisar el resultado en el servidor.

Para la cuenta personal nueva, mantener al menos 12 participantes inscritos de forma continua en la prueba cerrada durante 14 días. Los usuarios internos no cuentan por el mero hecho de estar en la prueba interna. Registrar participación real, problemas, correcciones y repetición de pruebas para la solicitud de producción.

## Referencias oficiales

- [Pruebas cerradas](https://support.google.com/googleplay/android-developer/answer/14151465?hl=es)
- [Firma de aplicaciones](https://support.google.com/googleplay/android-developer/answer/9842756?hl=es)
- [Pagos](https://support.google.com/googleplay/android-developer/answer/10281818?hl=es)
- [Eliminación de cuentas](https://support.google.com/googleplay/android-developer/answer/13327111?hl=es)
- [Recursos gráficos](https://support.google.com/googleplay/android-developer/answer/9866151?hl=es)
