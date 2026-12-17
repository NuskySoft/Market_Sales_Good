Market Sales — Gestión de usuarios 1.1.2

ACTUALIZACIÓN
Subir el ZIP desde Plugins > Añadir plugin > Subir plugin. Elegir reemplazar la versión existente 1.1.0. No desinstalar: el expediente registrado debe conservarse.
Abrir Market Sales > Gestión de usuarios, buscar correo@pruebas.com en Real / Release.
El único expediente autorizado para esta validación es el que ya existe para esa cuenta (asociado a proyecto, UID, correo e identificador de solicitud). No se habilita el borrado de otras cuentas.
Confirmar que es una cuenta ficticia propia, que no tiene cobros pendientes y que se revisaron las integraciones externas. Escribir la confirmación que aparece y pulsar Eliminar cuenta y todos sus datos de Firebase.

FLUJO AUTOMÁTICO
1. Bloqueo y revocación de sesiones, con comprobación posterior.
2. Espera mínima de 65 minutos desde la revocación.
3. Eliminación por lotes de máximo cinco documentos, con precondición de versión, propietario y proyecto. Se comprueba que no hay colecciones desconocidas ni subcolecciones inesperadas. Se reconoce la colección histórica configuraciones exclusivamente si contiene configuracion_global con las preferencias compartidas conocidas, sin referencias al usuario; nunca se elimina ni modifica ese documento. Si aparecen otros documentos, campos o colecciones se detiene el proceso y se identifica el motivo.
4. Segunda pasada de verificación, eliminación de Firebase Authentication al final y comprobación de ausencia de la cuenta.
5. Conservar referencia, estado y fechas; retirar UID y correo del expediente.
No es necesario pulsar más botones salvo que haya error. Los estados y la próxima ejecución se muestran en castellano. El progreso cuenta grupos de documentos, no número de documentos. Se podrán necesitar varios lotes y un periodo adicional tras los 65 minutos.
La tarea utiliza WordPress Cron; el sitio tiene DISABLE_WP_CRON=true, por lo que requiere que el cron del servidor invoque wp-cron.php. Se han visto otras tareas de WordPress programadas, pero no se ha verificado su ejecución para este plugin. La visita administrativa a la página permite recuperar una tarea vencida ya autorizada. En caso de error, la tarea se detiene y muestra la causa. Reanudar solo después de revisarla.

SEGURIDAD
La actualización preserva las solicitudes. No inicia una eliminación por sí sola. Se mantiene la barrera exacta de cuenta ficticia, no se necesitan constantes en wp-config.php. El usuario administrador debe confirmar que se trata de una cuenta de prueba bajo su control. El plugin usa credenciales y permisos existentes; si Google rechaza la operación, no se amplían permisos automáticamente.
Stripe, Google Play, registros WordPress y retención legal requieren revisión externa; la herramienta no cancela pagos ni borra sus datos automáticamente. No se debe confirmar una revisión no realizada. No se realiza una eliminación de cuentas ajenas.
Antes de autorizar cuentas reales, comprobar el caso de principio a fin, incluidos dispositivos offline, pagos, otras cuentas intactas y ausencia de recreación de datos. No está realizada la prueba integral ni la validación PHP en ejecución.
