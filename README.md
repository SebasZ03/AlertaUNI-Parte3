# AlertaUNI · Proyecto Integrador Parte 3

Aplicación Android para compartir anuncios de cursos y conversar sobre ellos. El docente puede publicar para el curso o elegir a un estudiante matriculado. Ambos perfiles pueden consultar el muro, abrir el detalle y comentar cuando el autor lo permite. El estudiante también puede consultar sus cursos.

## Versión integrada

La aplicación combina Kotlin y Jetpack Compose con Supabase Auth, PostgreSQL, Realtime, Edge Functions y Firebase Cloud Messaging. Para instalar el APK en un dispositivo conectado, ejecuta desde la raíz del repositorio:

```powershell
adb install -r AlertaUNI/app/build/outputs/apk/debug/app-debug.apk
```

Inicia sesión con una cuenta habilitada. Las cuentas de evaluación son `esuarezlo@unsa.edu.pe` (docente) y `esuarezlo@gmail.com` (estudiante). Las contraseñas se comparten en privado. Consulta el [registro de integración](Docs/INTEGRACION.md) antes de la demostración.

## Publicación y envío sin conexión

Abre el botón de creación del muro docente, selecciona curso, escribe título y contenido y configura los comentarios. Para un anuncio privado selecciona también el destinatario. Al cerrar el formulario, vuelve a abrirlo con la misma cuenta para recuperar el borrador. Reconectar el dispositivo no publica borradores.

Al pulsar Enviar, Room guarda la operación con un UUID. WorkManager requiere red y usa trabajo único por solicitud con reintento exponencial. El servidor deduplica por autor y UUID. La aplicación recupera operaciones interrumpidas al arrancar. El envío requiere la sesión del autor y Android puede diferirlo.

## Notificaciones

El cliente asocia la instalación a la sesión, solicita permiso en Android 13 o superior y procesa mensajes FCM. Al tocar el aviso, la aplicación resuelve el detalle por ID con la sesión actual. El servidor valida los destinatarios y prepara título y resumen en `service-fcm-dispatcher`. La entrega requiere configurar y desplegar el emisor y activar el programador según la [guía de configuración](Docs/CONFIGURACION.md). Verificarlo con dispositivos reales antes de la entrega.

## Guías

- [Crear y configurar los servicios](Docs/CONFIGURACION.md).
- [Modelo y diagrama de datos](Docs/BASE_DATOS.md).
- [Instrucciones para los cuatro integrantes](Docs/INTEGRANTES/00_LEER_PRIMERO.md).
- [Distribución detallada, revisores y criterios de aceptación](Docs/DISTRIBUCION_PARTE_3.md).
- [Cuentas, cursos y distribución de pruebas 2026-B](Docs/AMBIENTE_PRUEBAS.md).
- [Contrato común definido para Parte 3](Docs/CONTRATOS.md).
- [Diagnóstico inicial y matriz de 19 criterios](Docs/ESTADO_Y_PRUEBAS.md).
- [Migración inicial](Backend/supabase/migrations/202612080001_shared_foundation.sql).
- [Preparación de las cuentas obligatorias y un curso](Backend/supabase/seed.sql).
- [Herramienta de despliegue de funciones](Backend/Supabase.ps1).

## Android

Abre **AlertaUNI/** en Android Studio. Usa JDK 17, SDK 36 y el wrapper Gradle 8.13
con AGP 8.12.0. Android mínimo: API 28. La configuración pública del equipo ya está
incluida. Android Studio puede crear `local.properties` para la ruta de tu SDK;
los integrantes no necesitan editar claves, SQL ni configuración de nube.
Para un entorno distinto, el 5 puede sobrescribir valores con propiedades Gradle,
variables de entorno o el archivo local ignorado por Git.

```powershell
cd AlertaUNI
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

El APK debug se genera en `AlertaUNI/app/build/outputs/apk/debug/app-debug.apk`.
Google requiere además `GOOGLE_WEB_CLIENT_ID` y su proveedor.
La sesión se restaura con el SDK de Supabase; no se copian contraseñas ni tokens
a las preferencias de perfil. Cerrar sesión requiere conexión para desasociar el
dispositivo antes de cerrar la sesión del SDK.

## Validación local de la base

Requiere Python 3.9+, PostgreSQL 15+ instalado y Node 24+ para las pruebas HTTP.
No instala dependencias ni usa una base existente. En Windows el runner busca
PostgreSQL 18; para otra ruta define `PG_BIN`.

```powershell
$env:PG_BIN = 'C:\Program Files\PostgreSQL\18\bin'
python Backend/tests/run_security_tests.py
node --test Backend/tests/*.test.mjs
python Backend/tests/check_remote_public.py
python Backend/tests/check_remote_accounts.py
```

El runner crea un clúster temporal en `.local`, escucha solo en `127.0.0.1` en un
puerto disponible, aplica la migración y lo detiene y elimina al finalizar.
`Backend/tests/bootstrap.sql` es exclusivo de pruebas; **no se ejecuta en Supabase**.

## Reparto

| Integrante | Responsabilidad |
|---|---|
| 1 | Publicación, borradores, pendientes, WorkManager y reintentos |
| 2 | Muros, cursos, detalle y actualización incremental |
| 3 | Comentarios, tiempo real y liberación de suscripciones |
| 4 | Dispositivos, emisor/recepción FCM y apertura del anuncio |
| 5 | Identidad, sesión, permisos, migraciones e integración |

Cada autor entrega sus cambios de UI y servicios, pruebas y documentación.
El integrante 5 consolida y revisa. Los integrantes 1–4 no modifican la base remota ni su configuración.
Las decisiones comunes ya están definidas; el 5 resuelve cualquier carencia y aplica
migraciones adicionales cuando corresponde. Room local del 1 pertenece a su módulo.

## Módulo 2: muros, detalle y cursos

**Ambos perfiles.** El muro (`screen/post/PostScreen.kt` + `screen/wall/`) es el mismo
para docente y estudiante; el servidor decide qué anuncios ve cada uno (RLS en
`service-posts`). Cada tarjeta muestra el curso, el título, la fecha de publicación en la
hora local, la visibilidad y el autor. En los privados se indica el destinatario:
«dirigido a ti» para el estudiante y el nombre del estudiante para el docente. Ese nombre
se resuelve con `service-course-student`, con una consulta por curso. Tocar la tarjeta
abre el detalle; el botón de comentarios abre la ruta `comment/{postId}` del integrante 3.
El muro nunca descarga conversaciones.

**Matrícula en cursos.** El docente entra en Cursos → Inscripciones y QR → Abrir
inscripciones. Puede proyectar el QR y el código de seis caracteres, consultar la
lista de estudiantes, invalidar el código anterior o cerrar la inscripción. Al
reabrir se conserva el código hasta que el docente lo regenere.

El estudiante entra en Cursos → Matricularme en un curso. Puede escribir el código
o escanear el QR con permiso de cámara. Ambos métodos requieren conexión. La vista
previa muestra el curso, grupo, semestre y docente. La confirmación comprueba de
nuevo el código y la identidad de la sesión. Una matrícula existente permite ir
directamente al muro filtrado. El QR solo contiene el código.

**Gestión de anuncios.** El docente selecciona Público o Privado, busca al
destinatario por nombre o código si corresponde, revisa los datos y pulsa Publicar.
Cerrar el formulario conserva el borrador. Desde el detalle del anuncio propio
puede cerrar o reabrir comentarios y archivar o restaurar el anuncio. El archivo
tiene filtros independientes y solo organiza la vista del docente. Los alumnos
autorizados mantienen el acceso y la conversación anterior.

**Despliegue de la fase 6.** Para una instalación nueva, aplicar las migraciones de
[Supabase](Backend/supabase/migrations) en orden y desplegar las funciones. Al
actualizar desde la fase 5 se añaden `202612110002_enrollment.sql` y
`202612110003_post_management.sql` y se actualizan `service-find-course-catalog`,
`service-course-enroll` y `service-posts`. Los PIN se guardan en una tabla privada
para impedir su lectura desde las vistas del catálogo.

**Carga y actualización automática** (`WallViewModel`):

1. Se reacciona a `SharedSessionRepository.state` a través de `ActiveUserSource`. Cada
   cambio de cuenta cancela el canal, las consultas y el estado anterior (`collectLatest`).
2. Se abre **un** canal Realtime sobre `public.post` por usuario, sin filtro por curso: un
   usuario puede tener varios cursos y la RLS `post_read` ya limita las filas, incluidos
   los privados. Con el canal unido se pide `GET_POSTS` **una sola vez**. Los eventos que
   llegan durante esa descarga quedan en un búfer y se aplican después, fusionados por
   `post_id`.
3. `INSERT` → `GET_POST_DETAIL` **solo de ese ID**, nunca la lista completa. Un evento
   repetido o ya incluido en la descarga inicial no duplica la tarjeta. Un 404 (privado
   ajeno) se ignora.
4. `UPDATE` → se actualiza `count_comments` con `comment_count` del registro crudo. La
   fecha no cambia y el anuncio no sube de posición.
5. Si el canal se interrumpe, al volver a unirse se descarga el muro una vez para
   recuperar los eventos perdidos. Si el canal no se une en 8 s, se carga igual y el aviso
   del muro indica que no hay conexión en vivo.
6. Orden: fecha remota descendente y, a igual fecha, `post_id` descendente.

**Pendientes del integrante 1.** `PendingPostSource` (`RoomPendingPostSource`) entrega
los pendientes por dueño. Se muestran con su fecha local como «aún no publicado» y
desaparecen cuando llega el anuncio confirmado con el mismo `request_id`. Para conectar
Room basta con cambiar el enlace en `data/di/WallModule.kt`.

**Apertura por ID (integrante 4).** El receptor llama a
`PendingPostDestination.offer(postId)`. `MainActivity` ya lee el extra
`NotificationContract.EXTRA_POST_ID`. El menú principal solo existe con sesión, así que el
destino espera al login y luego abre `post/{postId}`. Un privado ajeno o inexistente
muestra «Anuncio no disponible».

**Búsqueda, filtros y diseño adaptable.**
- La búsqueda y los filtros por tipo (Todos, Públicos o Privados) y por curso se aplican
  en `WallViewModel` (`WallFilter`), sin red. Solo reducen lo ya autorizado y no
  reemplazan la seguridad del servidor. Se guardan en `SavedStateHandle` y se limpian al
  cambiar de cuenta.
- Muro y cursos usan `LazyVerticalStaggeredGrid` adaptable: una columna en el teléfono y
  dos o más en horizontal o en tableta.
- Las tarjetas tienen altura variable y el detalle se limita a 720 dp de ancho.
- Si el usuario no está al inicio de la lista, un aviso «Nuevos anuncios» lleva al
  anuncio recibido.
- `WallPreviews.kt` muestra el muro en teléfono pequeño, horizontal, tableta y fuente al
  150 %.

**Estados de pantalla.** Muro, detalle y cursos distinguen carga, lista vacía válida, error
con «Reintentar» y datos. Si ya hay anuncios en pantalla, un error de resincronización se
muestra como aviso sobre la lista.

**Compose.**
- `LaunchedEffect(pendingPostId)` navega una vez por cada destino recibido.
- `LaunchedEffect(firstKey)` lleva la lista al inicio solo cuando llega un anuncio nuevo
  arriba.
- `SideEffect` publica la acción vigente del FAB en el `Scaffold` externo, sin red ni
  escrituras.
- La suscripción vive en el ViewModel, no en la composición, así que recomponer no crea
  consultas ni canales.

**Evidencia de consultas.** En Logcat, filtrar por la etiqueta `WallRequests`: aparece un
`GET_POSTS (carga inicial)` y, por cada anuncio nuevo, solo
`GET_POST_DETAIL post_id=… (INSERT en vivo, sin GET_POSTS)`.

**Pruebas.** `./gradlew :app:testDebugUnitTest` (`app/src/test/.../wall/`) cubre:

- orden y desempate;
- eventos durante la carga inicial sin pérdidas ni duplicados;
- eventos repetidos;
- contador sin recargar;
- pendiente convertido en un único anuncio confirmado;
- cambio de cuenta y cierre de sesión sin canales acumulados;
- reconexión;
- detalle autorizado o rechazado;
- cursos vacíos, con error y con datos.

Las pruebas con dos sesiones reales y Realtime alojado se hacen en dispositivo con las
cuentas del integrante 2.
## Comentarios (Integrante 3)

**Flujo.** `PostCommentScreen` llama a `setPostId` en un `LaunchedEffect(postId)`. El ViewModel observa la sesión (`SharedSessionRepository`) y, por cada usuario autorizado, ejecuta la conversación en un único trabajo cancelable.

**Orden de operaciones (sin pérdida de eventos).**
1. Suscribir el canal Realtime a INSERT de `public.comment` filtrado por `post_id`; los eventos se guardan en un buffer.
2. Cargar el snapshot con `service-comments` (una sola vez al entrar).
3. Fusionar el snapshot por `comment_id` y vaciar el buffer.
4. Cada evento (`CommentChangeRecord`) se resuelve con `service-comment-detail` solo si el comentario no está ya en la lista. No se recarga la conversación.

**Envío.** Texto no vacío, máximo 5000 caracteres, sin doble pulsación mientras hay un envío en curso. El `request_id` UUID se conserva en reintentos del mismo texto. La respuesta `CommentReceipt` (ID remoto) se fusiona por ID con el evento propio, así que no hay duplicados ni ID 0. El contador `comment_count` lo actualiza el servidor; Android no lo toca.

**Orden visual.** Por fecha de creación e ID; los nuevos quedan abajo. Solo se desplaza automáticamente si el usuario ya está al final.

**Ciclo de vida.** `DisposableEffect(postId)` llama a `stopRealtime()` al salir o cambiar de anuncio; `onCleared()` también. Cancelar el trabajo ejecuta su `finally`, que hace `unsubscribe` y `removeChannel`. Cada canal tiene un nombre único, por lo que entrar y salir repetidamente no acumula canales. Si la sesión cambia o se cierra, la lista se vacía y se reinicia el trabajo. `stopRealtime()` también vacía la lista y el estado y descarta `postId` y `request_id` pendientes, así que el ViewModel no retiene datos de la conversación abandonada; los eventos en buffer no se fusionan tras la cancelación (`ensureActive()`). Al volver a entrar se carga un snapshot nuevo, que incluye los comentarios enviados mientras se estuvo fuera. Si se usa un websocket compartido, se desconecta cuando no quedan canales. Los logs de diagnóstico usan las etiquetas `CommentsRealtime` y `CommentRealtime`.

**Limitaciones.** No hay cola offline ni push por comentario. Si Realtime no conecta, se muestra la lista inicial y se reintenta la suscripción. Al recuperar el canal se sincroniza el hilo. Girar la pantalla vacía y recarga la conversación. Un 404 en el detalle (sin acceso) se ignora sin consultas alternativas. La prueba con dos cuentas se documenta en Docs/INTEGRACION.md.
