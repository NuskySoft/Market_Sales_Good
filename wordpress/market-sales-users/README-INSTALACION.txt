Market Sales — Gestión de usuarios 1.0.0

INSTALACIÓN
1. En WordPress: Plugins > Añadir plugin > Subir plugin. Seleccionar el ZIP, instalar y activar.
2. Mantener activos Market Sales Connect, Conexión Firebase y Suscripciones (0.2.5).
3. Market Sales > Gestión de usuarios. Elegir Real / Release o Pruebas / Debug; buscar correo exacto.
4. Registrar las solicitudes recibidas por correo. El historial es interno y no se envían mensajes automáticamente.

SEGURIDAD
Solo administradores por HTTPS; nonce para cada POST. Reutiliza configuración y credenciales privadas de los plugins existentes.
No se incluyen claves, no se crea infraestructura ni se modifica el estado de cobros. Se comprueba el proyecto y UID en cada acción.
La instalación habilita consultas y registro, NO borrado. No conceder permisos ni activar borrado de producción hasta pruebas integrales.
En wp-config.php, tras preparar una cuenta exclusivamente ficticia, autorizar SOLO ese UID en Debug:
define('MSC_USERS_TEST_DELETE_UID', 'UID_DE_CUENTA_FICTICIA');
Cuando se haya validado todo el proceso, con autorización explícita y credenciales administrativas de privilegio mínimo, se podrá habilitar Release:
define('MSC_USERS_LIVE_DELETE_PROJECT', 'ID_EXACTO_PROYECTO_RELEASE');
No usar una cuenta de cliente en las pruebas. Retirar constantes para desactivar escrituras.
Los permisos de Google necesarios para mutaciones incluyen firebaseauth.users.update y firebaseauth.users.delete y permisos Firestore de lectura, listado y eliminación. No ampliar permisos antes de la validación.

OPERATIVA
Registrar la solicitud, verificar identidad, cancelar renovaciones y revisar Stripe/Play, registros WordPress, trabajos pendientes, obligaciones de conservación y copias. El plugin NO realiza esas operaciones externas automáticamente. No marcar confirmaciones hasta completarlas.
Bloquear Auth y revocar sesiones. Esperar 65 min. Borrar lotes de máximo cinco documentos, con verificación de propietario, proyecto y precondición de versión. Las colecciones no inventariadas o subcolecciones inesperadas detienen el proceso: revisar esquema antes de continuar. Incluye registro msc_trial_claims; solo autorizar eliminación si se ha revisado su conservación. El perfil/Auth se eliminan al final con comprobaciones. No se envía confirmación automática al interesado.
Si ocurre error incierto o se interrumpe el proceso, reconciliar con personal técnico. No borrar opciones de bloqueo sin comprobar que no hay operación activa. No intentar eliminar de nuevo una cuenta Auth ya desaparecida.
Los expedientes se guardan como opciones no autoload. Al finalizar Firebase se retiran UID/correo del expediente; permanece referencia, estado y fechas. Definir plazo de supresión del registro y comprobar el resto de datos externos antes de cerrar solicitud.
Consultar docs/ELIMINACION_CUENTAS.md del repositorio para procedimiento completo.

PRUEBAS PENDIENTES
- Validar sintaxis PHP en servidor de pruebas, activación y menú, roles, nonce, conexión con ambos proyectos y búsqueda exacta.
- Cuenta ficticia A y cuenta ficticia B: registros en cada colección, confirmar aislamiento, bloqueo, revocación, lotes, sincronización desconectada, error de red, subcolección desconocida, final Auth y conservación externa.
- No se ha ejecutado ningún borrado real ni probado la conexión del nuevo plugin con Firebase. No activar eliminación real antes de completar estas pruebas.
