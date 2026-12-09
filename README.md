# AlertaUNI · Proyecto Integrador Parte 3

Base del equipo a partir del commit inicial `0c0b7d4`. Android/Kotlin/Compose,
Supabase Auth/PostgreSQL/Realtime/Edge Functions y Firebase Cloud Messaging.

## Estado de esta entrega de base compartida

Preparados: migración SQL desde cero, roles administrados, RLS, vistas seguras,
publicación idempotente, servicios base, sesión Android compartida, ingreso por
correo/contraseña y opción Google. La base no usa un modo de demostración local.

El proyecto Supabase del equipo ya fue creado y preparado con las dos cuentas
obligatorias. Las 18 Edge Functions están desplegadas; se verificó conectividad
HTTPS, rechazo de acceso anónimo y registro público deshabilitado. La configuración
pública del equipo se incluye en `AlertaUNI/config/backend.properties` y el archivo
cliente Firebase real en `AlertaUNI/app/google-services.json`. Son configuración
pública; las contraseñas y claves administrativas no se incluyen.

El usuario confirmó ingreso Android con ambos perfiles. También pasaron 16
comprobaciones HTTPS autenticadas: roles, cursos, matrículas, muro y rechazos de
operaciones no autorizadas. Las dos cuentas obligatorias conservan su curso original.
Además se prepararon ocho cuentas para los integrantes 1–4 y los ocho cursos del
semestre 2026-B: cada docente de prueba tiene dos cursos y cada estudiante cuatro.
Las contraseñas no se guardan en el repositorio.

Pendientes: pruebas completas multiusuario de anuncios/comentarios, Realtime y
emisor/recepción FCM y activación del despacho. Los secretos y el
programador ya están preparados; el job se mantiene inactivo hasta integrar al 4. Las pruebas SQL usan un PostgreSQL temporal
con identidades sintéticas; no acreditan por sí solas esos recorridos alojados.

Los módulos de borradores/WorkManager, muros incrementales, comentarios en tiempo
real y notificaciones todavía deben ser completados por sus responsables.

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
El archivo Firebase Android real ya está incluido y `processDebugGoogleServices`
pasó. Esto no demuestra entrega push: todavía faltan el emisor y el módulo FCM.
No presentar esta compilación como entrega final con notificaciones completas. Google requiere además `GOOGLE_WEB_CLIENT_ID` y su proveedor.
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
node --test Backend/tests/http.test.mjs Backend/tests/worker.test.mjs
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

**Limitaciones.** No hay cola offline ni push por comentario. Si Realtime no conecta, la pantalla muestra el snapshot sin actualizaciones en vivo hasta reabrirla. Girar la pantalla vacía y recarga la conversación. Un 404 en el detalle (sin acceso) se ignora sin consultas alternativas. Las pruebas con dos cuentas requieren el backend real y no se ejecutaron aquí.
