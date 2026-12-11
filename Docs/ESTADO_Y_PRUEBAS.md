> Registro histórico de la base. Para el estado de los módulos consolidados, consulta [Integración](INTEGRACION.md).

# Estado inicial, base compartida y aceptación

## Diagnóstico de la copia original

Inspeccionado en `main`, commit `0c0b7d4`, historial de un commit. Había pantallas,
ViewModel y repositorios, pero Supabase/Google utilizaban valores de ejemplo; no
existían migraciones SQL ni configuración Firebase. Faltaban servicios de cursos y
había variables indefinidas y respuestas incompatibles. La privacidad del servidor
no podía comprobarse con el diagrama. Solo existían tests Android de plantilla.

La base nueva añade migración, restricciones/RLS, vistas invoker, RPC idempotentes,
semilla administrativa y 17 servicios con autenticación común. Se adaptaron los
contratos mínimos Android (IDs largos, claves de solicitud, respuesta privada),
configuración y sesión. Se corrigió la composición duplicada de la navegación.
Los endpoints de módulos son una base inicial que sus responsables deben completar.

## Verificación local del 8 de diciembre de 2026

- PostgreSQL 18 temporal: migración completa, 37 aserciones de autorización,
  semilla repetible y dos conexiones publicando simultáneamente con el mismo UUID.
  Una identidad remota y un evento outbox. Auth se representa con una tabla y
  función de prueba; no se valida el proveedor alojado ni JWT criptográficos aquí.
- Node 24: 9 pruebas del límite HTTP, sintaxis TypeScript de los endpoints y un
  cliente Supabase simulado. No equivalen a comprobación nativa Deno ni despliegue.
- Android: `assembleDebug` y `testDebugUnitTest` ejecutados con Gradle 8.13/JDK 17.
  La prueba unitaria incluida es la de plantilla; no demuestra el inicio real.
  No hay aún validación de login remoto, Realtime, FCM o instalación de entrega.

Actualizar este registro si cambia el código, con comando, revisión, entorno y
resultado. Los resultados locales no permiten marcar aprobados los 19 criterios.

## Matriz de aceptación pendiente de integración real

| N | Criterio | Responsable | Situación / evidencia pendiente |
|---|---|---|---|
| 1 | Públicos y privados | 1 | Servicio/RPC base; falta formulario completo y prueba remota |
| 2 | Muro docente | 2 | Pantalla inicial; verificar presentación, estados y acciones |
| 3 | Comentarios docente | 3 | Servicio base; verificar lectura/envío real |
| 4 | Muro estudiante | 2 | Verificar audiencia real y presentación |
| 5 | Comentarios estudiante | 3 | Verificar lectura/envío y privacidad reales |
| 6 | Cursos registrados | 2 | Consulta real aprobada en ambas cuentas; falta evidencia de la pantalla de cursos |
| 7 | Muro automático | 2 | Falta suscripción y fusión incremental |
| 8 | Borradores automáticos | 1 | Falta persistencia y recuperación |
| 9 | Envío sin conexión | 1 | Falta pendiente durable y visualización |
| 10 | Reintento automático | 1 | Falta WorkManager y pruebas de reconexión |
| 11 | Evitar duplicados | 1 y 5 | Garantía SQL probada localmente; falta Worker y pérdida de respuesta remota |
| 12 | Comentarios automáticos | 3 | Falta suscripción y reconciliación |
| 13 | Liberación de recursos | 3 | Falta evidencia al salir/cambiar conversación |
| 14 | Anuncios tras login | 2 y 5 | Login Android y consulta real aprobados; repetir con anuncios existentes |
| 15 | Comentarios al ingresar | 3 | Flujo inicial existente; validar peticiones y no precarga |
| 16 | Notificaciones | 4 | Tablas y selección de audiencia; falta emisor/recepción FCM |
| 17 | Título y resumen | 4 | Contrato acordado en documentación; falta payload real |
| 18 | Apertura desde push | 4 y 2 | Detalle por ID base; falta navegación Android |
| 19 | Mecanismos técnicos | Todos, consolida 5 | Base ViewModel/corrutinas; faltan mecanismos propios de los módulos |

## Pruebas reales que debe registrar el equipo

1. Dos cuentas obligatorias operativas y un tercero autorizado para pruebas negativas.
2. Anuncio público: publicación, incorporación incremental en ambos perfiles y FCM.
3. Privado: destinatario correcto; tercero no obtiene muro/detalle/comentarios/evento/push.
4. Borrador: cerrar y recuperar; reconectar no publica.
5. Pendiente: enviar sin red, cerrar normalmente, reconectar y confirmar una sola publicación.
6. Respuesta perdida: repetir mismo UUID y comprobar fila, muro y evento/notificación.
7. Comentarios: dos sesiones, orden, actualización incremental y liberación al salir.
8. Cambio de cuenta: limpiar estado, conservar pendientes por dueño y reasociar dispositivos.
9. APK final: instalar la misma revisión entregada y repetir apertura de push en frío.

Registrar commit, dispositivo, cuenta, pasos, esperado, observado y evidencia. El
cierre normal y la muerte del proceso se distinguen de "Forzar detención". Los
tiempos de WorkManager/FCM no se prometen como exactos.

## Conexión alojada inicial

El usuario creó el proyecto Supabase del equipo, aplicó migración y semilla y
mostró los dos perfiles activos con los roles esperados. Se guardó la configuración
pública en `AlertaUNI/local.properties`, ignorado por Git.

Comprobación HTTPS con la clave pública: Auth devolvió 200 y proveedor correo
habilitado; lectura anónima de `post` devolvió 401 con código SQL 42501; el endpoint
`service-check-profile` devolvió 404 porque todavía no estaba desplegado. El
registro público figuraba habilitado: se indicó desactivarlo en Authentication.
La CLI 3.5.0 está preparada localmente; falta autenticar al administrador para el
despliegue. Estas comprobaciones no acreditan todavía login real con contraseña.

### Despliegue verificado

La CLI pudo autenticarse al desplegar; no fue necesario solicitar tokens por el
chat. Las 17 funciones quedaron ACTIVE, versión 1, en el proyecto AlertaUNI del
equipo. Se comprobó por HTTPS: Auth 200, registro público deshabilitado, lectura
anónima de anuncios 401/42501 y `service-check-profile` 401/UNAUTHENTICATED sin
sesión de usuario. El APK debug se recompiló con la configuración pública real.
El login con contraseña de las dos cuentas sigue pendiente de una prueba del
usuario. No se ha configurado ni validado Firebase/FCM todavía.

### Acceso real de las dos cuentas y permisos

El usuario mostró ingreso Android como docente y estudiante. Se ejecutó
`Backend/tests/check_remote_accounts.py` contra el proyecto alojado con las
credenciales proporcionadas, solo en memoria: 8 comprobaciones por cuenta, 16
en total, aprobadas. Las sesiones de prueba se cerraron con scope local sin cerrar
las sesiones Android del usuario.

Se verificaron identidad y rol del servidor, consulta de cursos y matrículas,
muro y rechazo de asignación de roles desde el cliente. Docente: listado autorizado
de estudiantes y rechazo de publicación en curso ajeno. Estudiante: rechazo del
listado de destinatarios y de publicación de anuncios. Cada cuenta tenía un curso
accesible y cero anuncios. No se insertaron anuncios de prueba ni se guardaron
contraseñas o JWT en los archivos de evidencia.

Se restringió la acción flotante de crear anuncios al docente en el muro. Cursos
no ofrece altas desde la acción flotante, coherente con matrículas administradas.
La presentación completa de esos módulos sigue siendo responsabilidad del 1/2.
Las comprobaciones no acreditan todavía privados entre tres usuarios, publicación
positiva, comentarios en tiempo real, reintentos Android ni FCM.

### Contrato fijo y ampliación para módulos

Se definieron instrucciones de implementación para integrantes 1–4 en
`Docs/INTEGRANTES/`. No se les encarga SQL ni cambios de configuración compartida.
La configuración pública Supabase se incluye en `AlertaUNI/config/backend.properties`.
Se validó e incorporó `google-services.json` del proyecto Firebase `alertauni-p3`
para `com.erns.alertauni`; la compilación pasó con `processDebugGoogleServices`.
El archivo cliente no contiene credenciales administrativas. El secreto del emisor
se prepara aparte y no se publica.

La migración 002 se aplicó remotamente: contador mantenido por trigger y RPC de cola
con leases, reintentos y confirmaciones. Se verificó por consulta de metadatos la
presencia de columna/RPC y que seguían existiendo cero anuncios. Se desplegó el
servicio de detalle individual de comentario: ahora hay 18 endpoints de usuario.

Validación local ampliada: 61 aserciones SQL, semilla repetible, concurrencia de
publicación y 9 pruebas HTTP aprobadas. Se incluyen actualización idempotente de
contadores, reclamaciones separadas, recuperación tras vencimiento, rechazo de
workers antiguos, backoff, terminal por agotamiento y omisión de entregas confirmadas.
No equivale a una entrega real FCM ni a una prueba Realtime multiusuario.

### Configuración Firebase y despacho preparada

Firebase Android real (`alertauni-p3`) integrado y compilado. Se validó una cuenta
servidora del mismo proyecto y se cargaron los tres secretos FCM en Supabase sin
imprimir valores ni guardarlos en Git. Se conservó el secreto del programador en
Vault. Las credenciales de transporte temporales se eliminaron al terminar.

Google OAuth aceptó la cuenta servidora. La petición FCM validate_only, con un
identificador de dispositivo ficticio, obtuvo 400 INVALID_ARGUMENT. Esto comprueba
la llegada a validación del API; no es evidencia de entrega real a un dispositivo.

Se prepararon pg_cron/pg_net y el job `alertauni-fcm-dispatch` INACTIVO. El integrante
4 implementa el emisor con el wrapper privado y las RPC de cola ya disponibles.
El 5 prueba e integra su código y activa el job. Se dejaron permiso, metadatos,
icono, canal compartido y Activity singleTop; recepción, solicitud runtime del
permiso y navegación FCM completas siguen a cargo del 4 y 2.

Las pruebas HTTP ahora son 14: 9 de usuario y 5 del wrapper privado. No aceptar un
JWT de usuario como credencial de despacho ni publicar secretos en el cliente.

### Cuentas de los cuatro integrantes y catálogo 2026-B

Se crearon por API administrativa ocho usuarios Auth confirmados: `docente1` a
`docente4` y `estudiante1` a `estudiante4`, todos con dominio `example.com`.
Sus contraseñas fueron fijadas por el usuario y se entregan aparte en un CSV
local ignorado por Git; no figuran en SQL ni en los archivos versionados.

Se cargaron los ocho códigos y nombres de cursos de la captura del usuario.
El reparto de docentes y matrículas es de prueba. El catálogo total tiene ocho
asignaturas, nueve cursos ofrecidos y diecisiete matrículas. Cada nuevo docente
tiene dos cursos y cada estudiante cuatro; cada ofrecimiento nuevo tiene dos
estudiantes. Las cuentas obligatorias y `IDNP-2026B-A` se conservaron. La asignatura
IDNP ahora muestra el código `1704259` sin cambiar su clave `course_id=IDNP`.

Pasaron **84 comprobaciones HTTPS autenticadas** de las ocho cuentas: ingreso
con contraseña, confirmación, identidad y rol, cursos, matrículas, muro, listas
de destinatarios autorizadas y rechazo de publicaciones/roles/cursos ajenos.
Se verificaron administrativamente diez usuarios confirmados y activos: cinco
docentes y cinco estudiantes. Las pruebas no insertaron anuncios ni comentarios;
se mantienen cero anuncios y el programador FCM inactivo.

También se repitieron las 16 comprobaciones HTTPS de las dos cuentas obligatorias:
ambas conservaron ingreso, rol, curso y permisos. En esta ampliación pasaron cien
comprobaciones autenticadas entre las diez cuentas.

La suite PostgreSQL local volvió a pasar sus 61 aserciones de seguridad, semilla
y concurrencia. Además se probó la nueva semilla antes/después de crear Auth,
su ejecución repetida, conservación del curso de evaluación y RLS con la nueva
matriz de matrículas. Estos resultados no sustituyen pruebas UI, privados reales
multiusuario, Realtime o entrega FCM de los módulos pendientes.

Distribución y uso: [Ambiente de pruebas 2026-B](AMBIENTE_PRUEBAS.md).
