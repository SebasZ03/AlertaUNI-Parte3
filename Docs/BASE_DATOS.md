# Modelo de datos compartido v1

Fuentes ejecutables: migraciones `202612080001_shared_foundation.sql` y
`202612080002_module_contracts.sql`. Ambas están aplicadas al proyecto compartido.
El diagrama PNG del docente se conserva como referencia histórica. Este diagrama
describe las tablas de las migraciones del repositorio.

```mermaid
erDiagram
    AUTH_USERS ||--o| USER_PROFILE : identidad_verificada
    ACCOUNT_ALLOWLIST ||--o| USER_PROFILE : autoriza_por_correo
    USER_PROFILE ||--o| STUDENT : rol_2
    USER_PROFILE ||--o| PROFESSOR : rol_1
    COURSE ||--o{ COURSE_CATALOG : ofrece
    PROFESSOR ||--o{ COURSE_CATALOG : imparte
    STUDENT ||--o{ STUDENT_ENROLLMENT : matricula
    COURSE_CATALOG ||--o{ STUDENT_ENROLLMENT : contiene
    COURSE_CATALOG ||--o{ POST : publica
    PROFESSOR ||--o{ POST : autor
    STUDENT o|--o{ POST : destinatario_privado
    POST ||--o{ COMMENT : conversacion
    USER_PROFILE ||--o{ COMMENT : autor
    USER_PROFILE ||--o{ DEVICE_REGISTRATION : dispositivos
    POST ||--|| NOTIFICATION_OUTBOX : evento_confirmado
    NOTIFICATION_OUTBOX ||--o{ NOTIFICATION_DELIVERY : intentos
    DEVICE_REGISTRATION ||--o{ NOTIFICATION_DELIVERY : destino
```

La relación con la lista administrativa es lógica por correo normalizado, no una
FK: permite precargar estudiantes antes de que exista su identidad en Auth.
Las tablas de dominio utilizan el UUID autenticado como identidad estable.

| Tabla | Clave y decisiones |
|---|---|
| `private.account_allowlist` | Correo normalizado; rol administrado, código estudiantil, nombres y habilitación. No accesible desde el APK. |
| `user_profile` | UUID FK a `auth.users`; rol 1/2, estado e información compartida. No editable arbitrariamente por el cliente. |
| `student` / `professor` | PK igual al UUID del perfil; matrícula y docencia usan esas identidades. |
| `course` | Identificador de asignatura, código único y nombre. |
| `course_catalog` | Oferta con docente, semestre y grupo; unicidad asignatura/semestre/tipo/grupo. |
| `student_enrollment` | PK compuesta estudiante/oferta; evita matrículas duplicadas. |
| `post` | bigint, solicitud UUID única por autor, curso, destinatario opcional, título/contenido, fecha remota y `comment_count` mantenido por trigger. |
| `comment` | bigint, anuncio, autor, contenido, solicitud UUID y fecha remota. |
| `device_registration` | UUID de instalación, usuario y token único; reasociación atómica al cambiar de cuenta. |
| `notification_outbox` | Un evento por anuncio confirmado; estado, intentos, backoff, lease UUID y vencimiento para el emisor. |
| `notification_delivery` | PK evento/instalación; estado de entrega y referencia del proveedor. |

## Invariantes

- Un anuncio privado tiene exactamente un destinatario; un público no lo tiene.
- Publicar requiere ser el docente activo del curso. Un privado requiere matrícula
  y perfil activo del destinatario.
- Un público es visible dentro del curso; "público" no significa Internet abierto.
- Un privado es visible al autor y destinatario, sujetos al acceso activo al curso.
- Los comentarios heredan acceso del anuncio. `allow_comments` se valida al crear.
- El servidor obtiene autor y rol de la sesión; ignora identidades enviadas por Android.
- Los anuncios/comentarios no tienen escritura directa habilitada para clientes:
  se crean por RPC estrechas. Lecturas y suscripciones quedan sujetas a RLS.
- La lista administrativa privada también tiene RLS, sin políticas de cliente.
- Las vistas usan `security_invoker=true`. La RPC de compatibilidad `get_posts_fun`
  es invoker: sus parámetros solo restringen resultados, nunca amplían el acceso.
- Fechas remotas en `timestamptz`, representación UTC y desempate por identidad.
- Los registros confirmados son inmutables desde el cliente en esta versión;
  edición/archivado futuros requieren migración y reglas explícitas.

## Tiempo real

La migración incluye `post` y `comment` en `supabase_realtime` si existe esa
publicación, como ocurre en Supabase. Suscribir las tablas, no las vistas. Sus
eventos contienen identidades y campos base; resolver presentación o contadores
mediante consultas autorizadas por ID, sin descargar todo el muro.

## Almacenamiento local en Android

Room usa la base `notificaciones-db`. La migración 2 → 3 conserva la tabla de notificaciones y añade las dos tablas de publicación. Los UUID remotos se guardan como texto y no son claves foráneas entre bases.

```mermaid
erDiagram
    notificaciones {
        int id PK
        string cursoId
        string mensaje
        string fecha
    }
    post_drafts {
        string ownerUserId PK
        string courseCatalogId
        string title
        string content
        boolean isPrivate
        string receiverPrivate
        boolean allowComments
        long updatedAt
    }
    pending_posts {
        string requestId PK
        string ownerUserId
        string courseCatalogId
        string title
        string content
        boolean isPrivate
        string receiverPrivate
        boolean allowComments
        string status
        int attempts
        string lastError
        long localCreatedAt
        long postId
        string serverCreatedAt
    }
```

Cada cuenta tiene como máximo un borrador. Enviar inserta un pendiente y elimina el borrador en una transacción. El Worker mantiene el mismo UUID en cada reintento y comprueba la identidad del autor. La confirmación añade la fecha y el identificador del servidor.

## Contrato ampliado para módulos

La migración 002 mantiene las columnas y el orden de `posts_view`, añade
`post.comment_count` y mantiene el contador con un trigger en comentarios. El UPDATE
resultante se recibe por Realtime sin descargar conversaciones ni generar otro push.

El emisor dispone de reclamación atómica (`SKIP LOCKED`), lease con fencing token,
resolución autorizada de entregas, confirmación y reintento. Ninguna de esas RPC es
invocable por cuentas Android: son exclusivas del servidor `service_role`.
El límite es 8 intentos por evento, lease de 2 minutos y backoff 30 s–1 h.
