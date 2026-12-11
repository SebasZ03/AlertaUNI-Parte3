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
- Supabase compartido. Las consultas anónimas al muro y al perfil recibieron HTTP 401. Se autenticaron las dos cuentas de pruebas del integrante 1 y se consultaron perfiles, cursos y muros. El docente vio 2 cursos y 6 anuncios, el estudiante 4 cursos y 6 anuncios. Se cerraron las dos sesiones de prueba. En esa primera verificación solo se hicieron lecturas.

## Fase 1 · Publicación y privacidad

El 11 de diciembre de 2026 se probaron los servicios alojados del curso de prueba `1704252-2026B-A`. Los anuncios y dos comentarios permanecen como evidencia. Se cerraron las sesiones creadas por la prueba.

| Cuenta | Relación | Público 13 | Privado 16 |
|---|---|---|---|
| docente1 | Autor | Visible | Visible |
| estudiante1 | Matriculado y destinatario | Visible | Visible |
| estudiante2 | Matriculado | Visible | Sin acceso |
| estudiante3 | Sin matrícula en el curso | Sin acceso | Sin acceso |

La matriz se comprobó en el muro, en el detalle por ID y mediante lectura directa con RLS. El docente obtuvo la lista correcta de matriculados. El servidor rechazó listar destinatarios y publicar como estudiante, elegir a un destinatario ajeno y reutilizar un UUID con otro título. Reenviar una solicitud idéntica devolvió el mismo ID y una sola tarjeta por usuario autorizado.

El público tenía comentarios desactivados y rechazó los cuatro intentos. En el privado comentaron autor y destinatario. Los otros dos usuarios no pudieron comentar ni listar el hilo. También se rechazó que el compañero leyera por ID cada comentario privado.

La prueba remota se repite con `python Backend/tests/check_publication.py --write-test-course`. Usa el CSV local excluido de Git y UUID estables. **Escribe en el proyecto compartido** y puede generar avisos al crear datos. No ejecutar como parte de la suite automática.

En el emulador API 37, `PublicationTest` pasó tres pruebas Compose con datos simulados. Se verificó publicación pública sin comentarios, selección privada con cambio de curso y regreso a público sin destinatario residual. El formulario permite desplazarse, evita publicar mientras se procesa el envío y requiere un destinatario de la lista vigente. La consulta de destinatarios se inicia en modo privado y descarta respuestas atrasadas.

También pasaron 45 pruebas JVM, 16 pruebas Node y 61 comprobaciones SQL en PostgreSQL 17 aislado, además de la prueba de publicación concurrente. Las pruebas Compose comprobaron los datos entregados al pulsar Publicar. Las escrituras reales se hicieron desde el cliente de pruebas HTTP. El recorrido desde Android se probó en la fase 2.

## Fase 2 · Muros, cursos y eventos

Se usaron únicamente los dos emuladores existentes, en vertical y con API 37. En Small Phone (720 × 1280) se inició sesión con docente1 y en Medium Phone (1080 × 2400) con estudiante1. Se probó el curso 1704252-2026B-A. Las fechas que se muestran son locales de Lima.

| Prueba | Resultado observado |
|---|---|
| Cursos | Docente1 vio 1704252 y 1704254. Estudiante1 vio ambos más 1704259 y 1704260. |
| Creación en Android | El formulario del muro generó el público 19 y el privado 21 para estudiante1. Room mostró el estado local y WorkManager terminó ambos envíos con éxito. |
| Orden y reconciliación | Los dos muros mostraron el 21 antes del 19, una tarjeta por publicación. Al consultar el servidor como estudiante2 solo apareció el 19. Como estudiante3 no se vio ninguno de estos dos anuncios. |
| Búsqueda y filtros | Tras el anuncio 19 había cinco públicos y cuatro privados en el muro de estudiante1. Buscar Android devolvió una coincidencia. El filtro por curso se comprobó en pruebas JVM, ya que el muro solo contenía anuncios de una oferta. |
| Inserción | A las 04:26:57 el emulador docente recibió el INSERT del 21 y registró GET_POST_DETAIL de ese ID. El estudiante recibió los dos anuncios automáticamente tras reconexiones, sin intervención manual. |
| Contador | Se añadieron dos comentarios desde el emulador y un tercero desde el cliente de pruebas al privado 21. En la última prueba el contador del estudiante pasó de 2 a 3 con el canal activo y cero consultas WallRequests durante la medición. No se abrió el hilo del estudiante para obtener ese incremento. |
| Revisión visual | Se comprobaron acceso, muro, detalle, cursos, contactos, comentarios y teclado en los dos tamaños. El formulario docente se probó manualmente en el pequeño y con pruebas Compose en ambos. |

**Límite observado.** Se registraron cortes de WebSocket y tiempos de espera de Supabase. Al reconectar se resincroniza el muro para recuperar eventos perdidos. Se verificó la inserción incremental en ambos perfiles. Para aislar la recepción en el estudiante, se creó el privado 22 desde el cliente HTTP de pruebas con el canal conectado. El estudiante lo vio primero sin navegar ni refrescar. El registro de esa ventana contiene solo la consulta de detalle siguiente.

```text
04:36:28.467 WallRequests: GET_POST_DETAIL post_id=22 (INSERT en vivo, sin GET_POSTS)
```

La conexión volvió a interrumpirse después y el anuncio siguió visible. Esto acredita la actualización incremental y la recuperación observadas, sin garantizar continuidad de red. Quedaron tres anuncios de prueba (19, 21, 22) y tres comentarios en el 21.

**Regresión final.** Pasaron 46 pruebas JVM y las tres pruebas Compose de PublicationTest en cada emulador. El APK se instaló en los dos sin borrar sus datos.

**Correcciones.** La app distingue fallo, carga y catálogo vacío. El botón de creación permite reintentar. La sesión de Realtime observa el socket y la confirmación del canal. Se conserva el contador si el evento de comentario llega mientras se consulta el detalle. La prueba JVM `comentarioDuranteCargaDeDetalleNoSePierde` reproduce ese orden. Los contactos del estudiante se agrupan por docente y los del profesor se filtran por curso. Se ajustaron el buscador, el botón de creación y el espacio para el teclado.

Para repetir, abrir ambos muros, verificar el indicador En vivo y observar `adb -s SERIAL logcat -s WallRequests PostRealtimeSource Supabase-Realtime` en cada dispositivo. Publicar en el curso de prueba con autorización. Comprobar el ID en el detalle, la ausencia de una segunda tarjeta y que no haya GET_POSTS entre el INSERT y la actualización salvo reconexión. No compartir registros crudos con identificadores o claves.

## Ensayos para la sustentación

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

## Fase 3 · Comentarios en tiempo real

El 11 de diciembre se probó el privado 22 en Small Phone con docente1. La pregunta se envió desde Android y estudiante1 respondió por API. La respuesta apareció debajo, una sola vez y sin volver a abrir el hilo. A las 04:41:48 se registró únicamente `GET_COMMENT_DETAIL id=18` para esa inserción. Las consultas previas de la lista correspondieron a la apertura y las reconexiones. Al salir a las 04:42:08 se liberó el canal de comentarios y quedó el del muro.

Se limitó la espera de suscripción, se añadió reintento y se recuperan los comentarios tras volver al canal. Se ordenan por instante e ID. Durante el envío se bloquea la edición para proteger el mensaje siguiente. El APK debug compiló correctamente. La prueba se limitó a un emulador y dos cuentas de prueba.

## Fase 4 · Borrador y envío sin red

El 11 de diciembre, en Small Phone con docente1, se recuperó el borrador «Fase 4 sin red» del curso 1704252-2026B-A tras reiniciar la aplicación. Room conservó título y contenido sin crear pendientes. Se quitaron Wi-Fi y datos móviles y Android confirmó que no había red activa. Tras pulsar Publicar, el borrador desapareció y quedó una operación PENDING con cero intentos.

Se envió la aplicación al fondo y se terminó su proceso con am kill. Al restaurar ambas redes, sin reabrir la interfaz, WorkManager recuperó el pendiente y finalizó con éxito. Room registró SENT con un intento e ID 23. El muro remoto devolvió exactamente un anuncio coincidente. Esta prueba no implica que Android ejecute trabajos tras Forzar detención.

## Fase 5 · Notificaciones push

El 11 de diciembre se desplegó `service-fcm-dispatcher` y se activó `alertauni-fcm-dispatch` cada minuto. Se verificó una ejecución automática y se adelantaron ejecuciones para vaciar la cola autorizada. De 18 eventos anteriores, seis carecían de dispositivos elegibles y doce generaron dos envíos cada uno. Una publicación privada adicional al estudiante 2 en 1704252-2026B-A generó un único anuncio (24) y evento (19) pese a repetir la solicitud. Solo el docente tenía un dispositivo elegible. Se excluyó al estudiante 1.

FCM aceptó 25 envíos según las respuestas HTTP. En Small Phone con docente1 se registraron los 13 eventos esperados (7 a 19), públicos y privados. Algunos llegaron tras reconectar la red del emulador. Al tocar «Examen» con el proceso cerrado se abrió el detalle correcto con la sesión guardada. No se verificó la visualización en otro dispositivo ni la navegación tras volver a introducir credenciales.

La migración `202612110001_preserve_fcm_deliveries.sql` evita eliminar comprobantes al registrar de nuevo la misma instalación y cuenta. Antes de aplicarla se perdieron cuatro comprobantes. Después del cambio se conservaron los 16 existentes al reiniciar y se terminó con 21 comprobantes, sin eventos pendientes ni reintentos. No se reenviaron los avisos cuyos comprobantes faltaban.

## Fase 6 · Matrícula y gestión del muro

Se verificó en Supabase el rechazo a usuarios sin el rol correspondiente, la rotación del código, la confirmación con inscripciones cerradas y el reintento de una matrícula. En 1704252-2026B-A se matriculó temporalmente a estudiante3, se comprobó que solo recibiera anuncios públicos del curso y se retiró esa matrícula. El curso quedó cerrado con sus dos matrículas iniciales.

En Android, docente1 abrió y cerró las inscripciones y mostró el QR. Estudiante1 ingresó el código y abrió el muro filtrado desde el aviso de matrícula existente. La prueba CourseQrTest decodificó la imagen generada con ZXing. Queda por verificar el enfoque y la lectura de una proyección con una cámara física.

Se ejecutaron 42 pruebas JVM y cuatro instrumentadas, incluidas las de selección de privacidad, cambio de curso, búsqueda de destinatario y revisión previa. En el anuncio 22 se rechazó el archivado por un alumno, se archivó como docente, se bloqueó el envío de comentarios y se restauró el estado original con los mismos comentarios.
