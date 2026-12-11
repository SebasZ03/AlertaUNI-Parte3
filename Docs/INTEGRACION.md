# AlertaUNI · Integración del 11 de diciembre de 2026

La rama local `codex/integracion-parte3` parte de `main` en `ee7aa3b`. Se aplicó el código de publicación de `0476964` excluyendo los ajustes del IDE. Se integraron muros y cursos de `984eb5e`, comentarios de `37b3512` y notificaciones de `bf04dee`. La última rama ya contenía los cambios del muro.

## Lectura de los documentos

1. El [enunciado](CONT3%202026B%20IDNP_PROY03_ENUNCIADO.pdf) fija las funciones, los cuatro entregables y los 19 criterios. La [distribución](DISTRIBUCION_PARTE_3.md) asigna responsables y pruebas.
2. [Configuración](CONFIGURACION.md) y [ambiente de pruebas](AMBIENTE_PRUEBAS.md) distinguen el servicio compartido de un entorno nuevo. Evitar repetir migraciones iniciales sobre el servicio existente.
3. [Contratos](CONTRATOS.md) y [esquema](BASE_DATOS.md) definen la identidad, autorización, UUID y eventos. El PNG original es histórico. El diagrama Mermaid incluye PostgreSQL y las tablas locales de Room.
4. Las guías [comunes](INTEGRANTES/00_LEER_PRIMERO.md), de [publicación](INTEGRANTES/01_PUBLICACION.md), [muros](INTEGRANTES/02_MUROS_Y_CURSOS.md), [comentarios](INTEGRANTES/03_COMENTARIOS.md) y [FCM](INTEGRANTES/04_NOTIFICACIONES.md) describen los contratos entre módulos. [Estado y pruebas](ESTADO_Y_PRUEBAS.md) documenta el punto de partida.

## Evidencia obtenida

- Android con JDK 17. Compilación debug y 45 pruebas JVM aprobadas, incluida la prueba de ejemplo. Cubren cursos, detalle, filtros, fusión, estado del muro y deduplicación de notificaciones.
- Backend. Pasaron 16 pruebas de HTTP, acceso al proceso de despacho y formato del resumen. No envían mensajes.
- SQLite en memoria. La migración desde la tabla de notificaciones de v2 conservó un registro y produjo las columnas e índices de la versión 3 generada por Room.
- Supabase compartido. Las consultas anónimas al muro y al perfil recibieron HTTP 401. Se autenticaron las dos cuentas de pruebas del integrante 1 y se consultaron perfiles, cursos y muros. El docente vio 2 cursos y 6 anuncios, el estudiante 4 cursos y 6 anuncios. Se cerraron las dos sesiones de prueba. No se publicaron datos.

## Ensayo pendiente en orden de ejecución

Cada fila requiere evidencia funcional con el APK integrado. Registrar dispositivo, usuario, versión, pasos, hora y resultado sin incluir claves ni tokens.

| Criterios | Demostración | Resultado esperado |
|---|---|---|
| 14, 2, 4, 6 | Entrar con las dos cuentas obligatorias y abrir cursos | Muro autorizado tras login, orden descendente y matrículas correctas |
| 1, 7 | Publicar uno público y uno privado con un tercero fuera de la audiencia | Solo los autorizados reciben la tarjeta, sin recargar el muro. El tercero tampoco accede por ID |
| 3, 5, 15 | Abrir el mismo anuncio desde ambos perfiles y comentar | La consulta de comentarios empieza al entrar, con mensajes en orden cronológico |
| 12, 13 | Responder en paralelo, salir y volver a entrar | Inserción incremental al final, sin duplicados ni canales activos al salir |
| 8 | Escribir, cerrar y abrir el formulario, cambiar de usuario | El borrador pertenece a su autor y nunca se publica al reconectar |
| 9, 10, 11 | Con el formulario cargado, desconectar, enviar, cerrar normalmente y reconectar. Repetir la solicitud con el mismo UUID | Un pendiente durable, una fila remota y una tarjeta confirmada. Forzar detención en Android impide la ejecución normal |
| 16, 17, 18 | Revisar la cola antes de autorizar el despacho. Probar audiencia, primer plano, segundo plano, arranque frío y login | Un aviso con título y resumen parcial, sin adjuntos, que abre el detalle correcto |
| 19 | Revisar trazas y explicar el diseño | ViewModel mantiene estado, SideEffect vincula la acción de creación, LaunchedEffect inicia la conversación, DisposableEffect cancela la suscripción y WorkManager desacopla el envío de la pantalla |

## Cierre

Comprobar las cuentas de evaluación mediante `Backend/tests/check_remote_accounts.py` con entrada oculta. Acordar el despliegue del emisor y la activación del trabajo programado con el administrador. Tras completar los ensayos, revisar los cambios en GitHub, publicar la rama aprobada y adjuntar el APK correspondiente al mismo código junto con README y diagrama.
