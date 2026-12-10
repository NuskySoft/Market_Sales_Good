# Market Sales — lanzamiento Navidad 2026

Decisión del usuario, 5 de diciembre de 2026: lanzamiento inicial mediante la web propia antes de Navidad, sin esperar a Google Play. Orden de prioridades confirmado:

1. Terminar una versión estable de la aplicación.
2. Hacer la web definitiva.
3. Poner en producción la actividad comercial y la publicidad.
4. En paralelo, crear una nueva cuenta de desarrollador y avanzar hacia la publicación en Google Play. Su aprobación no bloquea el lanzamiento web.

## 1. Aplicación estable
Base verificable: feature/v2.7-recibos-pdf, commit 041d1e9968c6bd043de0663365330eb82471d927. No reabrir funcionalidades ya aceptadas salvo regresión comprobada. Cerrar el alcance mínimo de inventario/listados, eliminar u ocultar pantallas incompletas y validar los canales de recibos realmente disponibles. No bloquear la venta por errores de correo, PDF o red.
- Validar ventas, gastos, abonos, arqueos, fechas y estados, modalidades, stock, persistencia Room, sincronización y recuperación con dos cuentas/dispositivos y sin cobertura.
- Verificar seguridad, reglas desplegadas y coste de Firebase de producción; ninguna cuenta cliente debe poder otorgarse Premium ni acceder a datos ajenos.
- Campaña Premium gratuita de Navidad aceptada en principio. Control de vigencia independiente de Google Play, autorización de confianza del servidor y comprobación offline con política explícita; retorno automático a Free, sin perder datos y sin cobros automáticos. Mantener Demo independiente. Fecha exacta de fin, condiciones de vigencia offline y eventual contratación posterior pendientes de acordar; el 6 de enero inclusive fue una propuesta, no una fecha confirmada.
- Compilar y firmar APK Release, comprobar Firebase y credenciales Release, pruebas en dispositivo físico y procedimiento de actualización sin desinstalar ni perder datos. Conservar claves y estudiar compatibilidad de firma con futura distribución Play.
- No desarrollar Google Play Billing como condición del lanzamiento web. No presentar una modalidad de pago como disponible hasta tener contratación, validación y condiciones operativas.

## 2. Web definitiva
Partir de NuskySoft/marketsales-web. Adaptar contenido, manual, modalidades y capturas reales a la versión que se publique. Política de privacidad, aviso legal, condiciones de la promoción, soporte, mecanismo de eliminación de cuenta y datos, descarga HTTPS del APK firmado con versión y guía de instalación/actualización. No publicar precios, enlaces de descarga o prestaciones no confirmados.

## 3. Producción y comercialización
Publicar APK y web solo después de superar los requisitos de estabilidad, seguridad y privacidad. Comunicar claramente la promoción gratuita y su finalización. Preparar captación de vendedores, artesanos y mercadillos, contenidos y difusión orgánica. Publicidad de pago y cualquier gasto requieren autorización; verificar AdMob/consentimiento si se habilitan anuncios dentro de la aplicación. La contratación de pago se activará únicamente tras resolver su mecanismo, precios y obligaciones comerciales aplicables; no cargar a usuarios automáticamente al acabar la campaña.

## En paralelo: Google Play
Crear cuenta personal de desarrollador (la anterior se cerró por inactividad), completar verificaciones y preparar pruebas, ficha, firma y publicación. Coordinar identidad de paquete y firma de APK web y futura distribución Play para evitar problemas de actualización. No supeditar la campaña navideña a los plazos de revisión. Registro con coste sujeto a autorización del usuario.

## Control
Objetivo: lanzamiento antes del 25 de diciembre de 2026; no es una fecha garantizada. No ampliar alcance con multiempresa, colaboradores, integraciones de tiendas, idiomas adicionales o correo propio de pago. Esta nota fija prioridades, no supone implementación funcional ni validación de Release. Consultar docs/MATRIZ_FREE_PREMIUM.md e IMPLEMENTACION_2_7.md para decisiones funcionales y limitaciones.
