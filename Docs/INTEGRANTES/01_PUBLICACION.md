# Integrante 1: publicación, borradores y pendientes

Leer primero `00_LEER_PRIMERO.md`. No requiere modificar Supabase ni sus permisos.

## Ya resuelto por la base

- Sesión e identidad original del autor, cursos autorizados y lista de destinatarios.
- `service-post-add` y `service-post-private-add` con rol docente y validación de curso.
- Unicidad de `(author_id,request_id)`, respuesta remota estable y conflicto si cambia
  el contenido con el mismo UUID. Un reintento no crea otro evento de notificación.
- El trigger crea un evento FCM únicamente al insertar el anuncio confirmado.

## Implementación del módulo

1. Adaptar formulario y ViewModel para curso, título, contenido y público/privado.
   El formulario privado inicial está en contactos (`AddCommentPrivateDialog`),
   aunque su nombre mencione comentarios. Coordinar su presentación con el formulario público.
2. Obtener cursos con `GET_COURSE_CATALOG` y destinatarios con `COURSE_STUDENT`.
   Al cambiar curso, invalidar el destinatario anterior. Un público no lleva destinatario.
3. Persistir el borrador local por `owner_user_id`; guardar cambios sin depender
   solo de salir del Composable. Recuperarlo nunca dispara envío.
4. Al pulsar Enviar, crear y persistir una operación inmutable con UUID antes de
   llamar a red. Separar borrador y pendiente mediante una transacción local.
5. Implementar Room y WorkManager con red disponible, trabajo único y backoff.
   El Worker conserva UUID y dueño. Esperar inicialización de sesión y comprobar
   `SharedSessionRepository.requireOwner(ownerId)`; si falta esa cuenta, conservar
   el pendiente y esperar una sesión válida. No enviarlo como otra persona.
6. Confirmar ENVIADO solo tras respuesta válida del servidor. Persistir `post_id`
   y `created_at`. Exponer pendientes/confirmaciones al integrante 2.
7. No reintentar indefinidamente 400/403/409. Recuperar sesión ante 401 y reintentar
   errores transitorios/red con backoff. Mantener disponible el error definitivo.

## Peticiones y respuesta

```json
{"request_id":"UUID-ESTABLE","course_catalog_id":"IDNP-2026B-A","title":"Título","content":"Texto","allow_comments":true}
```

Para privado, usar `ADD_POST_PRIVATE` y añadir `receiver_private` (UUID del estudiante).
Límites del servidor: título 200 y contenido 20000 caracteres. No enviar autor ni
rol como fuente de autoridad. Respuesta `data`: `post_id`, `request_id`, `created_at`,
`published`. Los DTO públicos/privados existentes ya aceptan estas respuestas.

`PostRequest` crea UUID por defecto: conservar el objeto serializado en la operación
pendiente. Construir uno nuevo en cada intento genera otra clave y otra publicación.

## Entrega y pruebas

- Público y privado reales con destinatario del curso.
- Borrador recuperado tras cerrar, sin publicarse al reconectar.
- Pendiente sobrevive al cierre normal y se envía por Worker al volver la red.
- Respuesta perdida/reintento: una fila, un evento y una tarjeta reconciliada.
- Cambio de cuenta: no mostrar borrador ajeno ni enviar un pendiente con otro usuario.

Entregar Room/Worker, flujo de estados, pruebas y aporte al README. No implementar
el muro ni el cliente FCM. Consumir confirmaciones remotas; no enviar push desde Android.
