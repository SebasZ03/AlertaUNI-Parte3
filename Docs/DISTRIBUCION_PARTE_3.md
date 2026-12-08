# Distribución del Proyecto Integrador Parte 3

> Reparto de referencia del equipo. Para implementar sobre la base compartida ya
> preparada, leer primero [la guía común](INTEGRANTES/00_LEER_PRIMERO.md) y
> [los contratos actuales](CONTRATOS.md). El integrante 5 resolvió el esquema,
> permisos y configuración remota; los integrantes 1–4 no ejecutan SQL ni
> modifican esa configuración. Cada autor conserva la implementación y
> corrección de su módulo y sus servicios, las pruebas y su explicación técnica.

Curso de Introducción al Desarrollo de Nuevas Plataformas

## 1 Alcance y reglas del reparto

La entrega consiste en implementar y demostrar las funcionalidades solicitadas para docentes y estudiantes. Este reparto utiliza las cinco páginas del enunciado CONT3 2026B IDNP_PROY03_ENUNCIADO (1): funcionalidades y requisitos, pp. 1 y 2; mecanismos técnicos, consideraciones, entregables y sustentación, p. 3; lista de 19 criterios, p. 4; rúbrica, p. 5. La numeración identifica puestos para el sorteo y no presupone quién asumirá cada uno.

Cada integrante implementa su módulo, sus cambios de servicios o base de datos cuando correspondan, sus pruebas y su documentación técnica. El integrante 5 coordina la infraestructura e integración; no recibe la obligación de programar todos los servicios ni corregir por sí solo los módulos ajenos. Las pruebas de aceptación son obligatorias para cerrar cada responsabilidad.

| Integrante | Responsabilidad principal | Revisor de sus pruebas |
| --- | --- | --- |
| 1 | Creación pública y privada, borradores, almacenamiento de pendientes y envío persistente con WorkManager | Integrante 5 |
| 2 | Muros de ambos perfiles, descarga inicial, actualización incremental y cursos registrados del estudiante | Integrante 3 |
| 3 | Consulta y publicación de comentarios de ambos perfiles, carga bajo demanda y suscripciones en tiempo real | Integrante 2 |
| 4 | Notificaciones FCM, selección de destinatarios, presentación Android y apertura del anuncio | Integrante 1 |
| 5 | Servicios y autenticación compartidos, privacidad, cuentas de prueba, integración y entrega final | Integrante 4 |

El revisor ejecuta las pruebas y comunica defectos; el responsable corrige su módulo. Todos deben comprender y poder demostrar la solución completa, tal como exige la sustentación. Se recomienda integrar por avances pequeños para equilibrar la carga técnica del integrante 1 y la coordinación transversal del integrante 5.

### Distinciones que el equipo debe respetar

- Borrador: el docente todavía no presionó Enviar. Se conserva localmente y jamás se publica por recuperar Internet.
- Pendiente de envío: el docente ya presionó Enviar, pero el servidor todavía no confirmó la recepción. Se conserva localmente y puede reintentarse automáticamente.
- Enviado: el servidor confirmó la recepción y devolvió la identidad del anuncio publicado. Una conexión disponible o una tarea programada no equivalen a un envío confirmado.
- Actualización incremental: agregar o actualizar el registro recibido en la lista observable. Volver a consultar toda la lista por cada evento no satisface los requisitos 3.1 y 3.4.
- Tiempo real y push son mecanismos distintos. Una suscripción del muro no reemplaza FCM con la aplicación cerrada, y una notificación push no debe provocar la descarga completa del muro.

## 2 Integrante 1 Publicación, borradores y envío persistente

Objetivo: que el docente cree anuncios públicos y privados, recupere lo que redactaba y pueda enviar sin Internet sin perder ni duplicar publicaciones. Cubre la funcionalidad docente de creación y los requisitos 3.2 y 3.3.

### Actividades de implementación

1. Revisar la creación existente y mejorarla conservando las funciones previas. Identificar curso, título, contenido y visibilidad. Para un anuncio privado, seleccionar un estudiante autorizado del curso y mostrar claramente el destinatario antes de enviar.
2. Validar los campos y los permisos antes de aceptar el envío. Cambiar de curso debe invalidar un destinatario que ya no corresponda; cambiar de privado a público debe eliminar la selección privada. Evitar envíos repetidos por múltiples pulsaciones.
3. Implementar un ViewModel y estado observable para el formulario. Separar la interfaz, las validaciones, el almacenamiento y el envío. No ejecutar operaciones bloqueantes en el hilo principal.
4. Guardar automáticamente el borrador en almacenamiento local persistente. Conservar lo necesario para reconstruir el formulario, incluidos curso, visibilidad y destinatario. Si se agrupan escrituras, controlar que el último cambio no se pierda al salir o al recrear el proceso. No depender únicamente de onDispose para guardar.
5. Recuperar el borrador al volver a la pantalla o abrir nuevamente la aplicación. Separar los datos por cuenta para que un cambio de sesión no muestre borradores ajenos. La recuperación no debe invocar el envío.
6. Al presionar Enviar, persistir una operación pendiente con un identificador estable antes de depender de la red. Coordinar el cambio de borrador a pendiente para que el mismo contenido no quede listo para enviarse dos veces.
7. Implementar WorkManager con restricción de red y reintentos para operaciones pendientes. El envío no debe depender de que el Composable o el ViewModel sigan vivos. Clasificar errores transitorios para reintentar y errores definitivos para informar sin crear un bucle infinito.
8. Implementar el servicio de creación y su protección contra duplicados. Reutilizar el mismo identificador en cada intento y garantizar en el servidor, mediante una operación atómica o restricción equivalente, que una solicitud ya aceptada no cree otra publicación. Un trabajo único en Android no basta por sí solo.
9. Al recibir la confirmación, persistir el estado enviado y la identidad remota. Proporcionar al integrante 2 el estado local para distinguir pendientes de publicaciones confirmadas y reconciliar un registro recibido por tiempo real sin duplicarlo.
10. Resolver el envío después de una interrupción y la recuperación de pendientes al iniciar. No enviar bajo la identidad de otra cuenta: si falta la sesión original o su autorización, conservar el pendiente e informar o reintentar cuando sea válido.

### Entregables y coordinación

- Formulario público y privado funcional, ViewModel, almacenamiento persistente de borradores y pendientes, Worker y servicio de creación con idempotencia.
- Definición de estados y transiciones; estructura de datos locales; cambios de base de datos y servicio necesarios para el identificador de reintento.
- Sección técnica para el README con recuperación de borradores, reintentos, validaciones y demostración sin conexión; evidencias de las pruebas siguientes.
- Coordinar con el 5 identidad, permisos y configuración; con el 2 la aparición de pendientes y confirmados; con el 4 la publicación confirmada que genera la notificación. Cada nueva publicación debe disparar el evento una vez, no por cada reintento.

### Pruebas para dar por terminado el módulo

- Publicar un anuncio público y uno privado válidos; verificar destinatario y registro real en el servidor.
- Redactar sin enviar, salir y volver; cerrar normalmente y reabrir; recuperar el contenido. Reconectar Internet y comprobar que el borrador no se publica.
- Sin Internet, presionar Enviar y comprobar que el pendiente existe después de salir y cerrar la aplicación. Restaurar la red sin regresar al formulario y verificar el reintento automático.
- Simular que el servidor recibe el anuncio pero se pierde la respuesta; repetir la solicitud con el mismo identificador y verificar una sola fila y una sola publicación en el muro.
- Comprobar que el estado enviado aparece solo después de confirmación; que un cambio de cuenta no envía ni muestra datos locales ajenos.

No corresponde a este integrante implementar los muros, la pantalla de cursos, los comentarios ni el cliente FCM; sí entregar los contratos de publicación y los estados que esos módulos necesitan.

## 3 Integrante 2 Muros, carga inicial y cursos

Objetivo: que ambos perfiles consulten su muro, reciban anuncios nuevos sin recargar toda la lista y que el estudiante vea los cursos en los que ya está registrado. Cubre los requisitos 3.1 y la parte de anuncios del 3.5, además de las interfaces de muro y cursos.

### Actividades de implementación

1. Mejorar organización, legibilidad y gestión del muro docente y del estudiante. Mostrar curso, título, fecha, visibilidad y acciones comprensibles; en privados, presentar el destinatario sin confusión. Conservar las acciones anteriores que realmente estén implementadas.
2. Implementar la lista de cursos registrados del estudiante usando sus matrículas reales. No mostrar el catálogo completo como si todos los cursos fueran suyos ni crear un proceso de registro de estudiantes.
3. Después de un inicio de sesión exitoso, descargar los anuncios correspondientes al usuario y su rol. Coordinar con el 5 el momento de inicio y cambio de cuenta; no conservar datos del usuario anterior.
4. Implementar o adaptar las consultas y servicios de muro, detalle y cursos. Aplicar los permisos del servidor acordados con el 5; filtrar visualmente una lista descargada sin autorización no protege los anuncios privados.
5. Mantener los anuncios más recientes primero. Usar una fecha de publicación consistente y un criterio de desempate estable. La fecha remota de publicación debe distinguirse de la fecha local de creación de un pendiente.
6. Suscribirse a las altas de anuncios que correspondan al usuario mientras el muro esté activo. Incorporar el nuevo registro al estado observable sin descargar nuevamente toda la lista. Evitar pérdidas o duplicados entre la carga inicial y el inicio de la suscripción.
7. Centralizar los anuncios en un ViewModel y una fuente de estado observable, por ejemplo StateFlow. Deduplicar por identidad remota y reconciliar con el identificador local del integrante 1. Las recomposiciones no deben crear consultas o suscripciones repetidas.
8. Gestionar carga, lista vacía, error, reintento y pendientes locales. El muro no debe simular una publicación exitosa cuando el servidor aún no la recibió. Resolver liberación o reutilización de la suscripción al navegar y cambiar sesión.
9. Abrir el anuncio concreto por su identificador, tanto desde el muro como desde la navegación provista por el 4. Cargar ese anuncio de manera autorizada, sin descargar todos los anuncios para encontrarlo. Delegar la conversación al 3.
10. Explicar el uso de LaunchedEffect con claves de usuario o pantalla apropiadas. Acordar un uso justificado de SideEffect para sincronizar estado Compose con un receptor externo estable, sin utilizarlo para red, escrituras repetidas o envíos de anuncios.

### Entregables y coordinación

- Muros de ambos perfiles, pantalla de cursos del estudiante, detalle o ruta compartida al anuncio, ViewModel y servicios de consulta asociados.
- Evidencia de orden, carga tras login y recepción incremental; registro de consultas que muestre que no se descarga toda la lista ante cada anuncio nuevo.
- Sección del README sobre ambos perfiles, cursos, actualización automática y estados de pantalla. Coordinar con el 1 estados de envío; con el 3 el acceso a comentarios; con el 4 la ruta al anuncio; con el 5 permisos y sesión.

### Pruebas para dar por terminado el módulo

- Iniciar sesión como docente y estudiante y verificar anuncios y cursos correctos para cada uno.
- Con el muro abierto, publicar desde otro dispositivo o sesión y observar el anuncio nuevo al inicio, sin actualización manual ni descarga completa.
- Confirmar que un evento repetido no duplica una tarjeta y que un pendiente local se convierte en un único anuncio confirmado.
- Navegar, volver y cambiar de cuenta sin acumular suscripciones ni mezclar anuncios; comprobar vacíos y errores de carga.
- Abrir directamente un anuncio autorizado por identificador y rechazar uno no autorizado. Confirmar que abrir el muro todavía no descarga comentarios.

La carga de comentarios corresponde al 3; el push al 4. Búsqueda avanzada, archivado nuevo y nuevas funciones de matrícula no son requisitos adicionales expresos de esta etapa. Deben conservarse si ya existen, pero no sustituir los requisitos obligatorios.

## 4 Integrante 3 Comentarios para ambos perfiles

Objetivo: que docente y estudiante consulten y publiquen comentarios, reciban nuevas respuestas automáticamente y que las suscripciones se liberen al salir. Cubre el requisito 3.4 y la carga de comentarios del 3.5.

### Actividades de implementación

1. Implementar una pantalla de comentarios reutilizable por ambos roles y asociada a un único anuncio. Mostrar autor, texto y fecha u hora de forma legible; disponer de campo y acción de enviar con validación de contenido.
2. Descargar los comentarios únicamente cuando se entra a la conversación del anuncio. No precargar todas las conversaciones tras login ni desde cada tarjeta del muro.
3. Implementar o adaptar servicios de lectura y creación de comentarios y sus cambios de datos. Comprobar que el usuario puede acceder al anuncio antes de leer o comentar, especialmente en los anuncios privados.
4. Gestionar carga, error, vacío y envío mediante ViewModel y estado observable. Usar corrutinas y un contexto adecuado para las operaciones; evitar bloqueo del hilo principal y solicitudes disparadas por cada recomposición.
5. Suscribirse a nuevos comentarios del anuncio abierto y agregarlos incrementalmente al estado. Resolver la transición entre descarga inicial y suscripción para no perder respuestas ni agregarlas dos veces.
6. Ordenar cronológicamente: los anteriores arriba y los nuevos abajo, como en una conversación. Tratar empates de fecha de forma estable y evitar duplicar el comentario propio cuando llega su evento remoto.
7. Liberar el canal, listener y trabajo de observación asociados al abandonar la pantalla, cambiar de anuncio o cerrar sesión. Asignar un único dueño al ciclo de vida. Utilizar y explicar DisposableEffect y la cancelación de corrutinas, o su integración con el repositorio.
8. Evitar suscripciones múltiples al entrar y salir repetidamente. Impedir que eventos de la conversación anterior aparezcan en el anuncio nuevo.
9. Actualizar el contador de comentarios que utiliza el muro mediante un contrato acordado con el 2, sin obligarlo a descargar todas las conversaciones.

### Entregables y coordinación

- Pantalla común, ViewModel, repositorio, consultas y servicio de envío de comentarios, suscripción y limpieza verificables.
- Evidencia con dos sesiones de usuario y registros que acrediten carga bajo demanda, actualización incremental y liberación de recursos.
- Sección del README con flujo de comentarios, orden y manejo del ciclo de vida. Coordinar con el 2 navegación y contador; con el 5 autenticación y privacidad.

### Pruebas para dar por terminado el módulo

- Comentar con docente y estudiante autorizados sobre el mismo anuncio; comprobar almacenamiento y lectura reales.
- Con ambas conversaciones abiertas, enviar desde una y observar la actualización de la otra sin recarga total.
- Verificar orden, mensajes nuevos al final y ausencia de duplicados entre envío local y evento remoto.
- Entrar y salir varias veces, y pasar a otro anuncio; comprobar que se liberan recursos y no se reciben respuestas de la conversación abandonada.
- Intentar leer o comentar un anuncio privado sin autorización y comprobar que el servidor lo rechaza; abrir solo el muro y verificar que no descarga comentarios.

No se exige en el enunciado una cola offline para comentarios ni notificaciones push de cada comentario. No añadirlas a costa de los requisitos de anuncios, que sí son obligatorios.

## 5 Integrante 4 Notificaciones push y navegación

Objetivo: que docentes y estudiantes reciban por FCM los anuncios que les corresponden, incluso con la aplicación no abierta, y que al tocar la notificación se abra el anuncio correcto. Cubre todo el requisito 3.6.

### Actividades de implementación

1. Configurar Firebase Cloud Messaging real y los mecanismos Android necesarios. Coordinar con el 5 el proyecto, las configuraciones de compilación y las credenciales de servicio. Una alerta local o un evento de tiempo real no reemplazan una notificación FCM.
2. Obtener y registrar los tokens de los dispositivos asociados a la cuenta. Resolver renovación de tokens, cambios de cuenta y retirada de asociaciones inválidas para no enviar privados al usuario anterior.
3. Implementar el emisor seguro del lado del servidor que se activa después de confirmar una publicación. No colocar credenciales administrativas ni la lógica de autorización de destinatarios en el APK.
4. Seleccionar receptores según curso y visibilidad. Incluir al docente y a los estudiantes a quienes corresponda el anuncio. Para un privado, limitar los receptores al docente y al estudiante autorizado; no difundir el contenido mediante temas generales de todo el curso.
5. Enviar título y resumen breve; excluir el contenido completo y los archivos adjuntos del payload. Añadir el identificador del anuncio para su apertura. La mención de adjuntos no obliga a implementar una nueva función de adjuntar archivos.
6. Configurar presentación en primer plano, segundo plano y aplicación no abierta: servicio de mensajería, canal de notificación, icono y permiso de notificaciones según la versión Android utilizada. Evitar dos notificaciones visibles por el mismo mensaje.
7. Implementar la acción de apertura con la identidad del anuncio y coordinar con el 2 la ruta. Probar aplicación ya abierta y arranque en frío. Si se necesita login, conservar el destino y navegar después de autenticar; revalidar el acceso en el servidor.
8. Coordinar con el 1 y el 5 que los reintentos de publicación ya aceptada no originen anuncios ni notificaciones repetidos. Borradores y pendientes no confirmados no generan push.
9. Manejar token inválido, error de entrega y permiso denegado de forma comprensible. Documentar qué comportamiento se prueba y las condiciones de dispositivo y red.

### Entregables y coordinación

- Configuración FCM, recepción Android, canal y permiso, registro de tokens, servicio emisor y navegación al anuncio.
- Cambios de esquema para dispositivos o entregas, si los requiere la solución; evidencia del payload y de recepción en los tres estados de aplicación.
- Instrucciones de configuración Firebase para el README sin publicar secretos administrativos; demostración pública, privada y apertura directa. El 5 revisa permisos y configura las cuentas; el 2 implementa la pantalla de destino.

### Pruebas para dar por terminado el módulo

- Publicar para un curso y verificar notificaciones reales en las cuentas docente y estudiante que correspondan.
- Repetir con el dispositivo en primer plano, segundo plano y la app cerrada normalmente, con los permisos y conectividad necesarios.
- Enviar un privado y comprobar que lo recibe el destinatario autorizado y no otro estudiante. Revisar que título y resumen no revelen información a receptores ajenos.
- Inspeccionar el payload: contiene título, resumen e identidad; no contiene texto completo ni adjuntos.
- Tocar la notificación con la app abierta y cerrada, y con sesión pendiente de iniciar; mostrar el anuncio exacto, no solamente el muro.
- Reintentar la misma publicación y comprobar que no se generan notificaciones duplicadas por el reintento. Cambiar de cuenta y verificar que no conserva asociaciones privadas ajenas.

No debe darse por terminado con una notificación de prueba enviada manualmente desde la consola: hay que demostrar el flujo publicación real, selección de receptores, recepción y apertura.

## 6 Integrante 5 Servicios, seguridad e integración final

Objetivo: preparar la base compartida, garantizar acceso correcto a los datos y coordinar una entrega reproducible. Tiene responsabilidad técnica propia en autenticación, permisos y configuración, además de integrar los aportes del equipo. Cubre las consideraciones generales, los entregables, la sustentación y la revisión del criterio 19.

### Actividades de implementación e integración

1. Revisar la versión actual y registrar qué funciona, qué necesita configuración y qué es solo una demostración. Identificar las funcionalidades anteriores que deben conservarse. Una maqueta o datos locales de ejemplo no prueban funcionamiento con los servicios de esta entrega.
2. Preparar las conexiones reales de base de datos y servicios existentes, variables de configuración, autenticación y sesión compartida. Conservar la tecnología del proyecto salvo decisión técnica acordada; el enunciado no exige cambiar de backend.
3. Conectar la sesión y los roles con los módulos: identidad original de un pendiente para el 1, evento de login para carga del 2, usuario autenticado para comentarios del 3 y asociación de tokens del 4. Coordinar la limpieza de datos al cerrar o cambiar sesión.
4. Verificar y completar permisos del servidor sobre cursos, anuncios, detalle y comentarios. Las mismas restricciones deben aplicarse a servicios, consultas directas y suscripciones en tiempo real. Los anuncios privados no pueden protegerse únicamente ocultando botones o tarjetas.
5. Definir con el equipo los modelos y contratos compartidos antes de programar en paralelo. Integrar y revisar las migraciones creadas por cada responsable, incluidos vínculos anuncio-curso-autor-destinatario, comentarios, matrículas y tokens cuando corresponda.
6. Revisar con el 1 la garantía de idempotencia del servidor y con el 4 la protección de credenciales y la selección de receptores. Cada responsable implementa el servicio de su módulo; este integrante verifica su compatibilidad y seguridad.
7. Dejar operativas las cuentas obligatorias: docente esuarezlo@unsa.edu.pe y estudiante esuarezlo@gmail.com. Verificar acceso, rol, cursos, relaciones y datos suficientes para la demostración. Coordinar el método autorizado de acceso; no inventar contraseñas ni publicar claves privadas. No implementar registro de estudiantes.
8. Coordinar integraciones frecuentes y ejecutar con los revisores las pruebas cruzadas de la sección 9. Cada autor corrige su parte. Revisar compilación, dependencias, configuración y funcionamiento conjunto, preservando las funciones previas.
9. Consolidar el diagrama actualizado de tablas y relaciones realmente utilizadas. Distinguir base remota de almacenamiento local; representar también borradores y pendientes locales mediante un esquema complementario cuando facilite explicar la solución.
10. Consolidar el README con instalación, versiones necesarias, configuración de servicios, preparación de datos, funcionalidades, cuentas de prueba y sus mecanismos de acceso, pruebas y limitaciones. Recibir los aportes técnicos de los otros cuatro integrantes.
11. Preparar el repositorio GitHub con código completo, migraciones y configuración reproducible sin secretos; generar el APK desde la misma revisión entregada e instalarlo en un dispositivo limpio. Registrar el commit y la ubicación de todos los entregables.
12. Consolidar la matriz de cumplimiento y organizar la sustentación. Recibir de cada integrante una explicación de sus mecanismos, decisiones e investigación. Ensayar que cualquiera pueda demostrar cualquier módulo.

### Entregables y pruebas de cierre

- Autenticación y configuración compartidas operativas; permisos verificables; dos cuentas obligatorias listas; migraciones integradas y diagrama actualizado.
- Repositorio completo, README, APK instalable y matriz con evidencias de los 19 criterios. El registro de pruebas y las notas de investigación pueden estar en README o documentación enlazada; no se está imponiendo un informe adicional como entregable del docente.
- Probar acceso con ambas cuentas y un caso sin autorización; cambiar de usuario sin exponer datos privados locales ni remotos.
- Instalar el APK final y configurar el proyecto siguiendo únicamente el README. Probar nuevamente publicación, recepción, comentarios, cursos y notificación con esa compilación, no con otra variante local.
- Confirmar que las funciones previas siguen disponibles y que todos los requisitos obligatorios tienen una prueba aprobada. Un fallo pendiente mantiene abierto el criterio; no se marca como completo solo porque compiló.

## 7 Contratos de integración y límites de responsabilidad

Antes de desarrollar en paralelo, acordar estos contratos. Los nombres concretos de tablas o clases pueden adaptarse al proyecto; su significado no debe variar entre módulos.

| Contrato | Define y entrega | Se acuerda como mínimo |
| --- | --- | --- |
| Sesión y autorización | 5 para todos | Identidad autenticada, rol, permisos, cambio de cuenta y acceso a cursos |
| Crear anuncio | 1 con revisión del 5 | Identificador estable de solicitud, curso, autor, tipo, destinatario privado, título, contenido; respuesta con identidad remota y fecha de publicación |
| Estado local de envío | 1 para el 2 | Borrador separado de pendiente; estados observables, confirmación remota y reconciliación sin duplicados |
| Consultar y observar muro | 2 con revisión del 5 | Anuncios autorizados, carga inicial, eventos incrementales e identidad de cada registro |
| Comentarios | 3 con el 2 y el 5 | Identidad de anuncio y comentario, autor, fecha, contenido, permisos y liberación de la suscripción |
| Notificación y apertura | 4 con el 2 y el 5 | Receptores autorizados, título y resumen, identidad del anuncio, token y ruta de apertura tras login |
| Esquema y migraciones | Cada autor, consolida el 5 | Cambios versionados compatibles; sin tablas paralelas que representen el mismo concepto con reglas distintas |

Arquitectura recomendada: interfaz Compose, ViewModel, repositorio y servicios; almacenamiento local persistente para borradores y pendientes, con WorkManager para estos últimos. Room y StateFlow son opciones apropiadas, pero no son requisitos adicionales impuestos por el enunciado. Sí son exigencias explícitas el almacenamiento local, WorkManager, estados observables, corrutinas, Dispatchers, ViewModel y uso adecuado y justificado de SideEffect, LaunchedEffect y DisposableEffect.

La fuente de verdad del anuncio publicado es la confirmación del servidor. El integrante 1 entrega la clave de idempotencia, el 2 la usa para reconciliar la visualización y el 4 notifica solo la publicación confirmada. El 5 revisa las reglas de acceso de todo el recorrido. Esta frontera evita que tres módulos creen el mismo anuncio o que un borrador se publique por accidente.

## 8 Matriz de cobertura de los 19 criterios

La numeración reproduce la lista de verificación del enunciado, p. 4. Resp. indica al responsable principal de cerrar el criterio; el apoyo no elimina esa responsabilidad. Todos los criterios están pendientes de verificación hasta contar con evidencia de la versión final.

| N | Criterio del enunciado | Resp. | Apoyo y evidencia mínima |
| --- | --- | --- | --- |
| 1 | Crear anuncios públicos y privados | 1 | 5 revisa permisos; dos publicaciones reales con audiencia correcta |
| 2 | Muro de anuncios del docente | 2 | 1 aporta estados; consulta, orden y acciones del docente |
| 3 | Comentarios del docente | 3 | 2 integra navegación; lectura y envío real como docente |
| 4 | Muro de anuncios del estudiante | 2 | 5 revisa acceso; solo anuncios que le corresponden |
| 5 | Comentarios del estudiante | 3 | 5 revisa acceso; lectura y envío real como estudiante |
| 6 | Visualización de cursos registrados | 2 | 5 prepara datos; listado de matrículas del usuario |
| 7 | Actualización automática del muro | 2 | 1 publica desde otra sesión; evento incremental sin recarga total |
| 8 | Guardado automático de borradores | 1 | 5 revisa persistencia; recuperar tras salir y reabrir sin publicar |
| 9 | Envío de anuncios sin conexión | 1 | 2 muestra estado; pendiente almacenado de forma durable |
| 10 | Reintento automático de pendientes | 1 | 5 revisa Worker; reconexión con app cerrada normalmente |
| 11 | Prevención de publicaciones duplicadas | 1 | 5 revisa garantía del servidor; respuesta perdida y reintento producen una sola fila |
| 12 | Actualización automática de comentarios | 3 | 2 revisa; nueva respuesta sin descargar toda la conversación |
| 13 | Liberación de recursos al salir | 3 | 2 revisa; evidencias de cancelación al cambiar o abandonar conversación |
| 14 | Descarga de anuncios después de login | 2 | 5 entrega sesión; consulta autorizada después de autenticar |
| 15 | Descarga de comentarios al ingresar | 3 | 2 no precarga; registros de red de muro y conversación |
| 16 | Notificaciones de nuevos anuncios | 4 | 1 confirma publicación y 5 configura; FCM real para usuarios correspondientes |
| 17 | Notificaciones con título y resumen | 4 | Inspección de payload; excluye contenido completo y adjuntos |
| 18 | Navegación desde la notificación | 4 | 2 provee destino y 5 login; apertura del anuncio exacto en arranque frío y app abierta |
| 19 | Buenas prácticas y mecanismos técnicos | 5 | Los cinco aportan código y explicación de los recursos exigidos |

### Requisitos adicionales a la lista numerada

- Privacidad: principal 5; los integrantes 1 a 4 aplican las reglas en publicación, consulta, comentarios y FCM. Comprobar también consultas por identificador y suscripciones, no solo pantallas.
- Datos de estudiantes precargados: principal 5 para preparación, y 2 para consulta de cursos. No encargar a nadie una pantalla de registro de estudiantes que no se pide.
- Conservación de funciones anteriores: cada autor revisa las que toca; el 5 coordina la regresión conjunta. Las mejoras nuevas no justifican quitar funciones existentes.
- Uso de base de datos y servicios reales: cada módulo entrega su integración; el 5 prepara el entorno. Una demostración únicamente local no basta como evidencia de servicios reales, tiempo real multiusuario y FCM.
- Entregables: coordina 5; todos entregan código, migraciones, aportes de README y pruebas. Deben existir GitHub actualizado, README, diagrama y APK, además de las dos cuentas operativas.

## 9 Pruebas de integración que debe ensayar el equipo

1. Público completo: el 1 publica; el 2 observa la inserción incremental en ambos muros; el 4 verifica el push de los destinatarios; el 3 comenta desde ambos perfiles. El 5 verifica permisos y datos.
2. Privado completo: enviar a un estudiante y comprobar su muro, detalle, conversación y notificación. Intentar acceso desde un usuario ajeno, usando un estudiante ya existente o una cuenta de prueba autorizada sin destinatario. El servidor debe rechazarlo; no basta ocultarlo en la interfaz.
3. Borrador frente a pendiente: redactar y cerrar sin enviar; reconectar y verificar que no se publica. Después enviar sin Internet, cerrar normalmente y reconectar; observar el envío automático y una sola publicación.
4. Respuesta perdida: permitir que el servidor guarde, interrumpir la respuesta y reintentar con el mismo identificador. Revisar base de datos, muro y notificaciones para descartar duplicación.
5. Uso eficiente de datos: registrar peticiones al iniciar sesión, abrir muro, entrar a comentarios y recibir eventos nuevos. Verificar descarga inicial autorizada, comentarios bajo demanda y ausencia de recarga total por cada evento.
6. Ciclo de vida: entrar y salir de comentarios, cambiar anuncio y cambiar cuenta. Confirmar liberación de suscripciones, ausencia de eventos ajenos y separación de borradores, pendientes y tokens.
7. APK de entrega: instalar la compilación final, entrar con las dos cuentas obligatorias y repetir los recorridos anteriores. Probar también el toque de notificación en arranque en frío y después de iniciar sesión.

Registrar por prueba la versión o commit, cuentas, dispositivos, pasos, resultado esperado, resultado observado y evidencia. Diferenciar pruebas automatizadas, demostraciones manuales y casos no verificados. Android impone condiciones a los trabajos persistentes y a FCM: documentar el cierre normal, la interrupción del proceso y sus condiciones reales; no confundirlos con Forzar detención ni prometer tiempos exactos de entrega.

## 10 Investigación, coordinación y sustentación

### Cobertura de la rúbrica

La rúbrica, p. 5, valora investigación de recursos de plataforma (4 puntos), implementación de módulos (6) y comprensión de componentes (2). No basta repartir pantallas y entregar un APK que compile.

- Cada integrante documenta el problema de su módulo, necesidades, restricciones y una referencia de aplicación similar pertinente. Explica qué aprendizaje aplica a su interfaz, sin limitarse a copiar una captura.
- Cada integrante consulta fuentes técnicas oficiales y justifica sus decisiones: ciclo de vida, estado, corrutinas, contexto de ejecución, persistencia o mensajería según su módulo. El 5 consolida enlaces y notas en la documentación.
- El 1 explica WorkManager, borrador frente a pendiente e idempotencia. El 2 explica estado observable, efectos y actualización incremental. El 3 explica orden, carga bajo demanda y limpieza de recursos. El 4 explica FCM, permisos y apertura. El 5 explica identidad, autorización, base de datos e integración.
- Los cinco revisan el diseño completo y ensayan tareas fuera de su propio módulo. La división no limita lo que el docente puede preguntar a cada persona.

### Orden de trabajo sin fechas inventadas

1. Preparación común: el 5 confirma entorno, cuentas, datos y funciones anteriores. Todos acuerdan los contratos de la sección 7 y las decisiones visuales básicas. Los números se asignan por sorteo.
2. Avance paralelo: el 1 prepara persistencia y formulario; el 2 muros y cursos; el 3 conversación; el 4 registro de tokens y recepción; el 5 autenticación y permisos. Se pueden usar dobles de prueba para avanzar, pero se sustituyen por servicios reales antes de cerrar.
3. Primera integración: publicar en línea, visualizar en ambos perfiles, abrir comentarios y mostrar cursos. Verificar primero privacidad y las cuentas del enunciado.
4. Integración de mecanismos: incorporar pendientes y reintentos, actualizaciones incrementales, push y apertura del anuncio. Ejecutar las pruebas de pérdida de respuesta y ciclo de vida.
5. Cierre: corregir fallos por sus autores, completar la matriz, consolidar README y diagrama, generar e instalar APK desde el commit final y ensayar la sustentación.

### Definición común de terminado

Un módulo está terminado cuando está integrado, funciona con los servicios requeridos, supera sus pruebas de aceptación, no rompe las funciones previas y otro integrante puede reproducir la demostración con su documentación. Ninguna persona debe recibir únicamente capturas o código sin integrar como entrega final del módulo.

### Fuentes técnicas de apoyo

Estas referencias apoyan las decisiones de implementación; los requisitos y la numeración proceden del PDF del docente.

- Android Developers, Task scheduling: https://developer.android.com/develop/background-work/background-tasks/persistent
- Firebase, Receive messages in Android apps: https://firebase.google.com/docs/cloud-messaging/android/receive-messages
- Firebase, Get started with Firebase Cloud Messaging in Android apps: https://firebase.google.com/docs/cloud-messaging/android/get-started

El enunciado revisado no indica una fecha de entrega ni exige un nuevo módulo de adjuntos, registro de estudiantes, cola offline de comentarios, notificaciones de comentarios o una migración de backend. No agregarlos como obligaciones del sorteo salvo instrucción posterior del docente.
