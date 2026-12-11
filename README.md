# AlertaUNI

**Proyecto integrador, Parte 3**<br>
Introducción al Desarrollo de Nuevas Plataformas · Grupo A8 · 2026-B<br>
Escuela Profesional de Ingeniería de Sistemas · Universidad Nacional de San Agustín de Arequipa

AlertaUNI es una aplicación Android de comunicación académica. El docente abre la matrícula de su grupo, publica avisos y responde consultas. El estudiante se incorpora con un código o QR y consulta desde un solo muro los anuncios de sus cursos. Las conversaciones quedan asociadas a cada publicación.

[Instalación](#instalación) · [Configuración](#configuración) · [Uso](#uso) · [Arquitectura](#arquitectura) · [Base de datos](#base-de-datos) · [Solución de problemas](#solución-de-problemas)

## Equipo

**Docente**<br>
ERNESTO MAURO SUAREZ LOPEZ

**Estudiantes**

- Choque Dongo Gonzalo Joel
- Forocca Mamani Maxs Sebastian Joaquin
- Llave Apaza Jose Rodolfo
- Quispe Saavedra Dennis Javier
- Zuñiga Villacorta Peter Sebastian

## Instalación

### Opción 1. Instalar el APK de evaluación

Es la ruta más corta para probar la aplicación. El APK se entrega por separado y ya apunta al entorno de evaluación. No hace falta instalar Android Studio, iniciar un servidor local ni crear proyectos en servicios externos.

1. Utiliza un teléfono o emulador con **Android 9 o superior** (API 28). Para probar las notificaciones, elige un dispositivo con Servicios de Google Play.
2. Transfiere el APK al teléfono y ábrelo desde el administrador de archivos. Si Android lo solicita, permite la instalación solo para esa fuente y revoca el permiso al terminar.
3. En un emulador también puedes arrastrar el APK a la pantalla del dispositivo encendido.
4. Abre **AlertaUNI** con conexión a internet. Usa los datos de acceso del documento privado de entrega.
5. Comprueba que el muro muestre el perfil esperado y abre **Cursos** para ver los grupos disponibles.

### Opción 2. Compilar desde el repositorio

| Componente | Configuración del proyecto |
| --- | --- |
| IDE | Android Studio compatible con Android Gradle Plugin 8.12.0 |
| JDK para Gradle | 17 |
| Android SDK | Plataforma 36, Build Tools y Platform Tools |
| Versión mínima y objetivo | API 28 y API 36 |
| Herramientas incluidas | Gradle Wrapper 8.13 y Kotlin 2.0.21 |
| Módulo y paquete | `app` y `com.erns.alertauni` |

1. Clona el repositorio y entra en la carpeta Android.

   ```bash
   git clone https://github.com/SebasZ03/AlertaUNI-Parte3.git
   cd AlertaUNI-Parte3/AlertaUNI
   ```

2. En Android Studio selecciona **File → Open** y abre **AlertaUNI**, la carpeta que contiene `settings.gradle.kts`.
3. En **SDK Manager** instala la plataforma Android 36. En **Settings → Build, Execution, Deployment → Build Tools → Gradle**, selecciona JDK 17.
4. Sincroniza Gradle con internet. Android Studio genera `local.properties` con la ruta local del SDK. Este archivo es específico de cada equipo.
5. Selecciona el módulo **app** y un dispositivo físico con depuración USB o un emulador. Pulsa **Run**.

#### Compilación por terminal

Ejecuta los comandos desde la carpeta `AlertaUNI`. Configura `JAVA_HOME` con el JDK y la ruta del SDK mediante Android Studio o `ANDROID_HOME`.

En Windows con PowerShell

```powershell
.\gradlew.bat :app:assembleDebug
```

En macOS o Linux

```bash
sh gradlew :app:assembleDebug
```

El APK de desarrollo se genera en `app/build/outputs/apk/debug/app-debug.apk`. Con un único dispositivo conectado y ADB disponible en el PATH, puedes instalarlo con estos comandos.

```bash
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Configuración

La configuración de cliente necesaria para el entorno de evaluación acompaña al proyecto. Para la demostración, mantén los valores que vienen con la aplicación. Los datos de acceso se distribuyen por un canal privado.

| Recurso | Cuándo se necesita |
| --- | --- |
| Internet | Inicio de sesión, matrícula, consulta de datos, sincronización y entrega de avisos. |
| Cámara | Solo para leer un QR. Si no está disponible, escribe el código de seis caracteres. |
| Notificaciones | En Android 13 o posterior acepta el permiso. Comprueba también el canal de anuncios en los ajustes del sistema. |
| Almacenamiento interno | La aplicación gestiona los borradores y pendientes sin solicitar acceso a archivos personales. |

## Uso

### Matrícula y cursos

1. **Docente.** Abre **Cursos → Inscripciones y QR** en el grupo deseado. Pulsa **Abrir inscripciones** y muestra el QR y el código alfanumérico en clase.
2. **Estudiante.** En **Cursos → Matricularme en un curso**, escribe el código o selecciona **Escanear QR**. Comprueba el nombre, el semestre, el grupo y el docente antes de confirmar.
3. **Confirmación.** Si ya existe la matrícula, la aplicación permite ir al muro del curso sin duplicarla. Los códigos inválidos o de grupos cerrados impiden la inscripción.
4. **Control del docente.** Consulta los estudiantes inscritos, regenera el código para invalidar el anterior o cierra las inscripciones. Volver a abrirlas conserva el último código hasta que lo regeneres.

Las tarjetas usan siglas para facilitar la lectura. Por ejemplo, GPS corresponde a Gestión de Proyectos de Software y CaS a Calidad de Software. El detalle conserva el nombre y el código oficial.

### Anuncios y conversaciones

| Acción | Comportamiento |
| --- | --- |
| Buscar y filtrar | Combina palabras del título o contenido con el curso y la visibilidad. Usa **Limpiar filtros** para volver a la lista completa. |
| Publicar un anuncio | El docente elige Público o Privado, selecciona el grupo y completa el título y el contenido. En un privado debe buscar y seleccionar a un estudiante del grupo. |
| Revisar | Antes de publicar, comprueba la audiencia, el contenido y el estado de los comentarios. **Editar** vuelve al formulario. |
| Consultar | El muro ordena primero las publicaciones recientes. Toca una tarjeta para leer el contenido completo. Los privados son visibles para su autor y el destinatario. |
| Comentar | Al abrir la conversación se cargan sus mensajes. Los nuevos aparecen al final en tiempo real. El docente puede cerrar o reabrir los comentarios sin perder los anteriores. |
| Archivar | Desde el detalle, el autor puede mover el anuncio a **Ver archivados** y restaurarlo. El archivo organiza el muro docente y conserva el acceso de los alumnos. |
| Recibir un aviso | Una publicación nueva genera una notificación con título y resumen breve. Al tocarla se abre el anuncio con la sesión autorizada. |

El título admite hasta 200 caracteres, el contenido hasta 20 000 y cada comentario hasta 5 000.

### Borradores y trabajo sin conexión

- **Borrador.** El formulario conserva localmente el trabajo sin enviar de cada usuario. Al volver a crear un anuncio se recupera el borrador disponible.
- **Pendiente.** Al pulsar **Publicar**, la aplicación guarda una solicitud de envío. Si falta conexión, queda en el dispositivo hasta que se pueda procesar. No hace falta crear el anuncio otra vez.
- **Confirmado.** El servidor devuelve el identificador definitivo. La aplicación concilia la solicitud local con la publicación del muro para evitar duplicados.

Para probar este flujo, abre el formulario con el curso disponible, desconecta la red, publica y restablece la conexión. Espera a que Android ejecute el trabajo pendiente. Borrar los datos de la aplicación o desinstalarla elimina los elementos locales que aún no se sincronizaron.

## Arquitectura

La aplicación emplea **MVVM** con repositorios. Jetpack Compose representa el estado de pantalla, los ViewModel coordinan las acciones y los repositorios conectan la interfaz con las fuentes de datos. Hilt proporciona las dependencias y las corrutinas con StateFlow gestionan las operaciones asíncronas.

| Capa | Responsabilidad |
| --- | --- |
| Presentación | Compose, navegación, formularios, muro y detalle adaptados al rol. |
| Sesión y permisos | Identidad activa, separación de datos por usuario y autorización en el servidor. |
| Datos remotos | Funciones HTTP, PostgreSQL y suscripciones a cambios. El servidor valida autor, matrícula y destinatario. |
| Datos locales | Room conserva borradores y solicitudes. DataStore mantiene preferencias e identificadores locales. |
| Segundo plano | WorkManager reintenta los envíos. El servidor procesa eventos de notificación por instalación y Android presenta el aviso. |

### Estructura del repositorio

| Ruta | Contenido |
| --- | --- |
| [AlertaUNI](AlertaUNI/) | Proyecto Android, configuración de Gradle y recursos. |
| [Pantallas](AlertaUNI/app/src/main/java/com/erns/alertauni/screen/) | Interfaces y ViewModel por funcionalidad. |
| [Datos](AlertaUNI/app/src/main/java/com/erns/alertauni/data/) | Modelos, repositorios y almacenamiento. |
| [Servicios](AlertaUNI/app/src/main/java/com/erns/alertauni/services/) | Registro del dispositivo y notificaciones. |
| [Backend](Backend/) | Migraciones, funciones de servidor y pruebas de autorización. |
| [Docs](Docs/) | Documentación técnica y evidencias de integración. |

## Base de datos

### 1. Vista general

El perfil determina el rol. Cada grupo vincula una asignatura con un docente y sus estudiantes. Los anuncios pertenecen al grupo, los comentarios al anuncio y las entregas a dispositivos registrados.

[![Vista general de los módulos de AlertaUNI](Docs/Diagramas/01-vista-general.png)](Docs/Diagramas/01-vista-general.pdf)

### 2. Modelo completo

La vista detallada incluye las tablas del servidor, la referencia de identidad y las tres tablas locales. Las flechas unen las claves foráneas con sus tablas de destino. Los identificadores de Room se relacionan con el servidor a través de la aplicación.

[![Tablas, claves y relaciones del modelo](Docs/Diagramas/02-modelo-completo.png)](Docs/Diagramas/02-modelo-completo.pdf)

[Descargar ambas vistas en PDF vectorial](Docs/Diagramas/AlertaUNI-base-de-datos.pdf)

## Verificación

Para ejecutar las pruebas locales desde la carpeta Android en Windows, usa `.\gradlew.bat :app:testDebugUnitTest`. En macOS o Linux usa `sh gradlew :app:testDebugUnitTest`. Las pruebas instrumentadas requieren un dispositivo o emulador y se ejecutan con la tarea `:app:connectedDebugAndroidTest`. Algunas necesitan conexión, Servicios de Google Play y permisos de notificaciones.

Para una demostración breve, abre el mismo curso con los dos roles en dispositivos distintos. Publica un aviso, verifica que aparezca en el muro del estudiante y abre la conversación en ambos dispositivos. Después prueba una publicación privada y comprueba el destinatario antes del envío.

## Solución de problemas

| Síntoma | Qué revisar |
| --- | --- |
| Gradle no encuentra el SDK | Abre la carpeta Android correcta, verifica JDK 17, instala la plataforma 36 y vuelve a sincronizar. |
| Android indica que la firma es incompatible | Usa una compilación firmada con la misma clave que la instalada o prueba en otro dispositivo. Conserva los pendientes antes de desinstalar. |
| No aparecen cursos | Verifica la sesión, la conexión y el grupo asignado. El alumno puede matricularse si el docente abrió la inscripción. |
| El QR no se reconoce | Comprueba el permiso de cámara, el enfoque y el código vigente. Prueba el ingreso manual. |
| No se reciben avisos | Revisa conexión, Servicios de Google Play, permisos y restricciones de batería. Abre la app después de una detención forzada. |
| Un anuncio sigue pendiente | Restablece la conexión y espera el reintento de WorkManager. Evita repetir la publicación. |
