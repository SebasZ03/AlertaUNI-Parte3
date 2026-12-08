# Integrante 2: muros, detalle y cursos

Leer primero `00_LEER_PRIMERO.md`. Los servicios, filtros remotos y matrículas ya
están preparados; no requiere SQL ni configuración de Realtime en el Dashboard.

## Servicios disponibles

| Constante | Uso |
|---|---|
| `GET_POSTS` | Snapshot autorizado del muro, fecha descendente e ID descendente |
| `GET_POST_DETAIL` | Un anuncio por `post_id`; no visible/inexistente devuelve 404 |
| `GET_COURSE_CATALOG` | Cursos accesibles: ID, código y nombre |
| `GET_STUDENT_ENROLLMENT` | Cursos registrados del estudiante o asignados al docente |

La matrícula es administrativa. La pantalla solo lista cursos; no añadir un botón
de registro. El control compartido ya limita creación de anuncios al docente.

## Flujo requerido

1. Usar `SharedSessionRepository.state` para iniciar carga después de autenticar.
   Vaciar estado y cancelar observación al cerrar/cambiar cuenta.
2. Mantener el muro en ViewModel con estado observable: cargando, vacío, error y datos.
   Una lista vacía válida no es un error de red. Ordenar por fecha remota e ID.
3. Suscribir `public.post` con el cliente Supabase inyectado. Para no perder eventos,
   iniciar/bufferizar suscripción antes del snapshot y fusionar por identidad.
4. INSERT: decodificar `PostChangeRecord`, consultar `GET_POST_DETAIL` de ese ID si
   falta presentación y agregar/actualizar una tarjeta. No volver a pedir `GET_POSTS`.
5. UPDATE: actualizar el contador con `PostChangeRecord.comment_count` o refrescar
   solo el detalle del anuncio. El servidor actualiza ese campo al cambiar comentarios.
   La fecha de publicación no cambia y el anuncio no sube por recibir una respuesta.
6. Reconciliar con el 1 por `post_id` y `requestId`: un pendiente y su confirmación
   remota representan una sola publicación. Los pendientes usan su fecha local
   como presentación provisional, separada de la fecha confirmada.
7. Abrir detalle por `post_id` desde muro o notificación. El 4 entregará ese ID;
   si falta sesión, conservar destino y resolver acceso después de autenticar.
8. Entrar a comentarios por la ruta existente y delegar su carga al 3. El muro
   no descarga conversaciones para obtener contadores.

## Modelos y coordinación

`PostEntity`: identidad, curso/autor, `requestId`, fecha, visibilidad y contador
`countComments` (API: `count_comments`). Realtime usa el nombre crudo `comment_count`.
No confundir esos nombres al decodificar eventos y respuestas de la vista.

La base protege privados por RLS también en eventos. Los filtros del canal reducen
tráfico pero no sustituyen autorización. Un usuario puede tener varios cursos:
observar un único canal apropiado o administrar explícitamente los canales por curso.

Con el 1: estado local. Con el 3: apertura/contador. Con el 4: destino por ID.
Justificar `LaunchedEffect`, estado y un `SideEffect` apropiado para sincronizar con
un receptor externo; no usar SideEffect para consultar red en cada recomposición.

## Pruebas de entrega

Ambos roles y sus cursos; nuevo anuncio desde otra sesión sin descarga total;
eventos repetidos sin duplicados; contador actualizado sin descargar comentarios;
cambio de cuenta limpio; detalle autorizado y rechazo de privado ajeno; navegación
desde notificación coordinada con el 4. Entregar evidencia de las peticiones reales.
