=== Market Sales — Artesanos Fundadores ===
Stable tag: 1.0.0
Requires PHP: 7.4

Instalación
- ZIP: subir como plugin en WordPress y activar. Aparece Market Sales > Probadores y promociones.
- La instalación no concede derechos, no crea suscripciones, no envía correo y no activa la campaña. Ambos entornos empiezan pausados.
- Requiere Market Sales Suscripciones 0.2.5 o superior, Market Sales Stripe y Gestión de usuarios con sus APIs internas de la versión 1.3.0. Las credenciales y los permisos existentes se reutilizan sin copiarlos. El entorno Real depende del control de producción del plugin de suscripciones.
- No activar en Release hasta validar Debug y revisar la integración futura con Google Play Billing.

Funcionamiento
1. El formulario Fluent Forms 3 aporta solicitudes por correo, mediante lectura de su tabla. Se importan hasta 100 por pasada, automáticamente o mediante botón.
2. Las solicitudes se deduplican por correo en cada entorno. La dirección del ejemplo anterior está excluida de Release.
3. En Debug se añaden manualmente cuentas ficticias; el UID debe estar previamente autorizado en Suscripciones de prueba.
4. Aprobar solo solicitudes reales y autorizadas; no se crean cuentas. Activar la fase de pruebas habilita un derecho renovable de siete días en Firebase para cada cuenta verificada, mientras siga abierta. Se renueva antes de caducar.
5. Validar participación real (no se exigen reseñas ni compras). El botón Registrar lanzamiento oficial fija el inicio en ese momento y tres meses calendario de vigencia común, con ajuste de fin de mes en la zona horaria de WordPress. No se adelanta automáticamente por la mera existencia del proyecto Release.
6. La tarea cambia a los participantes validados de pruebas a producción. Los no validados pierden solo los derechos de esta campaña. Pasada la fecha de caducidad, la concesión vence mediante el trabajo existente de Suscripciones y la comprobación de la campaña.
7. Si la cuenta todavía no existe, tiene correo sin verificar o no tiene perfil Firebase, queda en espera; no se concede Premium a una dirección sin control de la cuenta.
8. En el caso de registro tardío el vencimiento es el mismo que para el resto (no tres meses desde su registro).
9. Se protegen los derechos externos y cualquier expediente de facturación Stripe conocido, incluso histórico. Si existe una compra legítima o un estado desconocido, requiere revisión; nunca se cancela una suscripción. Un intento no confirmado se verifica por lectura y NO se reenvía.
10. No se actualiza la prueba comercial de 15 días ni se usa Stripe para conceder la promoción. La opción de contratación web puede no estar disponible mientras se disfruta de Premium promocional; revisar Play Billing antes de ofrecer compras en esa edición.
11. Pausar detiene nuevas concesiones y renovaciones de la campaña; no revoca de golpe derechos ya otorgados. Si se retira una cuenta, la revocación del derecho propio requiere que la automatización esté activa; en caso contrario vence según la vigencia ya concedida.

Protección y privacidad
- Solo administradores mediante HTTPS; cambios POST con nonce y confirmación; serialización por entorno y UID; coincidencia exacta de correo verificado, proyecto y titular; no se publican correos.
- Se reutiliza el marcador y auditoría del plugin de Suscripciones para demostrar qué derecho pertenece a la campaña. No se altera un derecho de otro origen.
- La tabla es privada de WordPress. No se almacenan correos en GitHub. No se añaden datos a Google Play automáticamente.
- Las solicitudes originales permanecen en Fluent Forms; revisar su retención y la política de privacidad. Cuando una persona solicite borrado, retirar y depurar su registro de campaña y eliminar los formularios correspondientes según el procedimiento autorizado. La supresión de la cuenta Firebase y la de datos de formularios no quedan sustituidas por este plugin. Se reconoce un expediente de Firebase ya eliminado por Gestión de usuarios.
- No borrar el plugin ni sus tablas durante una campaña activa sin comprobar la caducidad de todos sus derechos.

Validación antes de producción
- Instalar inicialmente pausado. Comprobar menú, formulario y ausencia de escrituras remotas.
- Crear cuenta ficticia Debug con correo verificado. Autorizar UID explícitamente en Suscripciones Debug y solicitar/autorizar en la nueva sección. Iniciar pruebas; comprobar marcador y caducidad en Firebase, estado Premium en Android y ausencia de Stripe.
- Validar participación, registrar un lanzamiento simulado en Debug, verificar fecha fin (tres meses desde el inicio) y que el marcador cambia una sola vez. Probar reintentos, cuenta no validada, cuenta sin verificar, correo duplicado, cuenta con Premium ajeno, cuenta retirada, cuenta en borrado y dos cuentas distintas.
- Verificar revocación y caducidad mediante los mecanismos de Suscripciones con cuenta ficticia; nunca modificar usuarios reales para ensayar.
- Comprobar cron del servidor. WP-Cron depende de tráfico, por lo que un cron de sistema fiable y la sincronización de Android son necesarios para que el estado se actualice a tiempo.
- Revisión final de protección de compras, eliminación de datos, reglas Firebase y consistencia del canal Play; no publicar la oferta hasta aprobar la prueba de extremo a extremo.
