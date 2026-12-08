# Integrante 3: conversación compartida

Leer primero `00_LEER_PRIMERO.md`. La privacidad y el contador del anuncio son
responsabilidad del servidor y ya están preparados; no requiere nuevas tablas.

## Servicios y modelos

- `GET_COMMENTS`: `{"post_id":"123"}` → `data` con lista ascendente fecha/ID.
- `GET_COMMENT_DETAIL`: `{"comment_id":"456"}` → `data` con un comentario completo.
- `ADD_COMMENT`: `post_id`, `content`, `request_id` UUID → `success` y `data` con
  `comment_id`, `post_id`, `request_id`, `created_at` (`CommentReceipt`).
- `ADD_COMMENT_PRIVATE` es un alias de compatibilidad. El anuncio define la
  privacidad; el booleano enviado por Android no concede ni cambia acceso.

El adaptador inicial de envío devuelve Boolean: ampliarlo dentro de tu módulo
para leer `SupabaseSimpleResponse<CommentReceipt>` y conservar la identidad real.
No cambiar el servidor ni generar un ID 0 como identidad de un comentario confirmado.

## Flujo de implementación

1. Pantalla común para ambos roles, con un único `post_id` y ViewModel.
2. Cargar comentarios solo al entrar. Estado de carga, vacío, error, envío y lista.
   El muro no debe crear estos ViewModel ni descargar todas las conversaciones.
3. Suscribir INSERT de `public.comment`, filtrado por `post_id`, con sesión real.
   Bufferizar eventos durante el snapshot y fusionar por `comment_id`/`request_id`.
4. Decodificar `CommentChangeRecord`. Si falta nombre/email/fecha de presentación,
   resolver únicamente ese comentario con `GET_COMMENT_DETAIL`. No recargar la lista.
5. Al enviar, validar texto no vacío (máximo 5000 caracteres), evitar doble pulsación
   y conservar UUID durante la operación. Reconciliar recepción propia/respuesta
   del servidor usando el ID remoto y la solicitud.
6. Mostrar cronológicamente, nuevos abajo, con desempate por ID. Si el usuario está
   leyendo mensajes anteriores, no forzar un desplazamiento incómodo por cada evento.
7. Cancelar canal y trabajos al salir, cambiar anuncio o cerrar sesión. Usar un dueño
   claro, `DisposableEffect`/cancelación y evitar observadores acumulados.

## Contador y permisos

Al insertar un comentario, el servidor incrementa `post.comment_count` y emite un
UPDATE del anuncio. El 2 lo observa para actualizar el muro. No actualizar ese
contador desde Android ni descargar conversaciones para calcularlo.

No se puede comentar si el anuncio no es accesible o tiene comentarios deshabilitados.
Un 404 en detalle también puede significar falta de acceso: no intentar rodear ese
resultado mediante otra consulta o una lista completa.

## Pruebas y entrega

Dos cuentas comentan en la misma conversación y reciben cambios incrementales;
orden correcto; envío/evento propio sin duplicados; entrar/salir repetidamente sin
canales acumulados; cambiar anuncio sin mezclar eventos; privado ajeno rechazado.
Documentar consultas y liberación de recursos. No se exige cola offline ni push de
cada comentario: priorizar las obligaciones del enunciado.
