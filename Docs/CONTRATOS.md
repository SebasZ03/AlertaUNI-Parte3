# Contratos de integración Parte 3 v1 (definidos por el integrante 5)

Esta base conserva las rutas y nombres de dominio del docente, pero sustituye
la autorización incompleta por reglas del servidor. Los servicios y el esquema están definidos para el alcance del enunciado.
Los integrantes 1–4 implementan sobre ellos sin cambiar SQL, políticas ni
configuración remota. Sus instrucciones específicas están en [INTEGRANTES/00_LEER_PRIMERO.md](INTEGRANTES/00_LEER_PRIMERO.md).
La persistencia Room del integrante 1 es local y pertenece a su módulo.

## Identidad y sesión (integrante 5)

Fuente Android: `SharedSessionRepository.state`. Estados `Checking`, `SignedOut`,
`Authorized(SessionUser)` y `Unavailable(message)`. El usuario autorizado contiene
UUID, correo, rol `PROFESSOR`/`STUDENT` y nombre. La base guarda roles 1/2.

El SDK Supabase mantiene y renueva la sesión. No usar FirebaseAuth como una segunda
identidad, ni interpretar preferencias de rol como una autorización. El caché de
perfil existe para compatibilidad con las pantallas iniciales. `SessionRepository`
anterior y el interceptor Firebase no son la fuente de sesión activa.

Todos los módulos deben cancelar trabajo y vaciar el estado visible al perder o
cambiar la identidad. Suscribir con claves de usuario/anuncio y asignar un dueño
al ciclo de vida. Los pendientes locales conservan el dueño original: comprobar
`requireOwner(ownerId)` antes de enviarlos. El servidor vuelve a validar cada intento.

## Protocolo HTTP común

POST a `/functions/v1/NOMBRE`. Cabeceras `apikey` con clave pública,
`Authorization: Bearer ACCESS_TOKEN_DEL_USUARIO` y `Content-Type: application/json`.
Con el cliente Kotlin inyectado, el SDK incorpora la sesión activa.

Éxito de consulta: `{"data":...}`. Creación: `{"success":true,"data":...}`.
Errores: `{"code":"CODIGO_ESTABLE","message":"Descripción"}` y estado HTTP.
401: sesión inválida. 403: cuenta/operación no autorizada. 404: recurso no visible
o inexistente. 400: validación. 409: conflicto. 500: servidor.
Un rechazo permanente no se reintenta indefinidamente. Un 401 puede requerir renovar
o recuperar la sesión original; nunca cambiar al usuario activo de otra cuenta.

### Integrante 1: publicación y persistencia

`service-post-add`:

```json
{
  "request_id": "5b2427a9-8605-46eb-b482-a1b9c35352b2",
  "course_catalog_id": "IDNP-2026B-A",
  "title": "Aviso",
  "content": "Contenido del aviso",
  "allow_comments": true
}
```

`service-post-private-add`: mismos campos y `receiver_private` con UUID del
estudiante. La ruta determina la visibilidad. No enviar autor/rol/email como
fuente de autoridad. El límite es título 200, contenido 20000 caracteres.

Ambas respuestas incluyen `post_id`, `request_id`, `created_at` y `published`.
`post_id` se maneja como `Long` en Kotlin; la ruta puede transportarlo en texto.
Las solicitudes Kotlin crean UUID por defecto, pero la operación pendiente debe
persistir el objeto completo **una sola vez** y reutilizar esa clave en cada intento.
Recrear el objeto al reintentar rompe la idempotencia. Mismo autor+UUID+contenido
devuelve el mismo registro. Reusar UUID con contenido distinto produce conflicto.

La fila confirmada y el evento outbox nacen en una transacción. La tabla no tiene
estados borrador/pendiente: esos estados son locales. El miembro 1 implementa Room,
transición atómica, Worker, política de reintentos y recuperación. La base incluida
no implementa esa cola Android.

### Integrante 2: muro, detalle y cursos

| Servicio | Entrada | Respuesta |
|---|---|---|
| `service-posts` | Sin cuerpo | Lista autorizada, orden remoto descendente fecha/ID |
| `service-post-detail` | `post_id` | Un anuncio autorizado |
| `service-course-catalog` | Sin cuerpo | ID, código y nombre de cursos accesibles |
| `service-student-enrollment` | Sin cuerpo | Cursos accesibles y datos del docente |
| `service-course-student` | `course_catalog_id` | Estudiantes del curso, solo para su docente |

El endpoint de cursos es compartido: para estudiante usa matrículas por RLS; para
docente sus ofertas. `service-course-enroll` devuelve `ENROLLMENT_ADMIN_ONLY`: las
matrículas se precargan. `service-find-course-catalog` conserva búsqueda por código
dentro del acceso ya autorizado; no implementa altas nuevas. La autoinscripción
iniciada pero incompleta en la base docente requiere un contrato posterior si se
decide conservarla funcional. No es una exigencia adicional de Parte 3.

Los eventos Realtime se reciben en `public.post`. El registro crudo no contiene
todos los nombres/contadores de la vista; cargar el detalle por ID si hace falta,
sin volver a pedir toda la lista. Reconciliar por `post_id` y por `request_id` con
pendientes locales del integrante 1. Para cerrar la ventana entre carga inicial
y suscripción, conectar/bufferizar antes del snapshot y fusionar por ID.
La carga inicial es un snapshot completo. Cada evento posterior se fusiona por
ID y no vuelve a descargar el muro. Un comentario actualiza `post.comment_count`
mediante trigger; el muro observa ese UPDATE sin cargar conversaciones.

### Integrante 3: comentarios

- `service-comments`: `{"post_id":"123"}`, devuelve comentarios autorizados en
  orden ascendente por fecha e ID. Se llama únicamente al abrir la conversación.
- `service-comment-add`: `post_id`, `content` y `request_id` UUID. Límite 5000
  caracteres. Devuelve ID remoto, ID de anuncio, solicitud y fecha.
- `service-comment-add-private` es alias compatible; la privacidad se hereda del
  anuncio, no del booleano de Android.
- `service-comment-detail`: `comment_id` → un comentario completo y autorizado;
  sirve para resolver un evento individual sin recargar toda la conversación.
- Observar `public.comment` filtrado por `post_id`. RLS controla además el acceso.
  El registro incluye autor UUID; resolver su presentación de forma autorizada.
- Usar la identidad remota para reconciliar el comentario propio. La pantalla
  inicial todavía añade un comentario con ID 0; el integrante 3 debe reemplazar
  ese comportamiento por la respuesta remota y la reconciliación de eventos.
- Cancelar canales/corrutinas al salir o cambiar de anuncio/cuenta. Acordar con el
  integrante 2 un evento de contador; abrir el muro no descarga conversaciones.

### Integrante 4: dispositivos y FCM

`service-device-register`: `installation_id` UUID persistente de la instalación y
`fcm_token`. Usar **el mismo** `DataStoreHelper.installationId()` que usa el cierre
de sesión. La asociación se reemplaza atómicamente al cambiar de cuenta.

`service-device-unregister`: `installation_id`. Valida identidad, elimina solo
una asociación del usuario actual y funciona también para perfiles suspendidos.
No concede permisos de datos a esa cuenta. El cierre Android lo llama antes del
signOut. Si falla la red, informa que el cierre remoto no se completó.

El emisor usa las RPC `claim_notification_events`, `prepare_notification_deliveries`,
`record_notification_delivery` y `finish_notification_event`, ya implementadas y
probadas. Reclaman trabajo con lease de 2 minutos y fencing token, recuperan
vencidos y mantienen backoff/hasta 8 intentos. Ver la guía del integrante 4. Solo el entorno servidor tiene acceso
a la cola, entregas y RPC `notification_recipients(post_id)`. Esta RPC deriva
destinatarios: docente y estudiantes del curso para públicos; docente y destinatario
para privados. Respeta curso y perfiles activos. No recibe una lista de Android.

Payload: título, resumen breve, `post_id` y una identidad estable del evento.
No contenido completo ni adjuntos. Controlar duplicados visibles en Android;
registrar IDs/errores FCM, retirar tokens inválidos y aplicar backoff. La cola y
unicidad no garantizan exactamente una recepción FCM bajo pérdida de respuesta.
Al tocar, resolver sesión y luego detalle autorizado. El envío, programación,
recepción y navegación completos quedan para el integrante 4 con apoyo del 2.

## Cambios de esquema

Para los requisitos actuales no se encarga SQL ni cambios de configuración a los
integrantes 1–4. Cualquier carencia se reporta al 5, que decide y aplica una migración
compatible si resulta necesaria. No editar migraciones ya aplicadas ni crear tablas
paralelas. La ampliación 002 mantiene el contrato 001 y completa contadores y cola.
