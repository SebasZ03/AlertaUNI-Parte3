# Base común para implementar los módulos

Contrato Parte 3 v1, decidido por el integrante 5. La base remota y las interfaces
descritas son comunes: los integrantes 1–4 no deben ejecutar SQL, crear tablas,
editar políticas, cambiar roles ni configurar proyectos de nube.

## Incorporación

1. Clonar `https://github.com/SebasZ03/AlertaUNI-Parte3` o actualizar `main` de ese
   repositorio antes de crear la rama de tu módulo. No trabajar sobre otra copia
   del repositorio del docente con historial independiente.
2. Abrir `AlertaUNI/` en Android Studio. JDK 17, SDK 36, Gradle 8.13.
3. La URL y clave pública del equipo se incluyen en `AlertaUNI/config/backend.properties`.
   No copiar claves administrativas al APK. El SDK local depende de cada PC, pero
   no hay que crear otro proyecto Supabase ni volver a ejecutar migraciones.
4. Usar el par docente/estudiante asignado al número de tu integrante en
   [Cuentas y cursos de prueba](../AMBIENTE_PRUEBAS.md). Solicitar sus contraseñas al 5 por
   el canal del equipo; no escribirlas en código, capturas, documentación o Git.
5. Firebase Android, secretos y programador están preparados por el 5.
   El integrante 4 recibe esa configuración; el programador seguirá desactivado
   hasta integrar y probar su implementación del emisor.

## Interfaces fijas

| Concepto | Decisión |
|---|---|
| Identidad | UUID de Supabase Auth: `SessionUser.id` |
| Sesión | `SharedSessionRepository.state`; rol del servidor `PROFESSOR` / `STUDENT` |
| IDs de anuncio/comentario | `Long` en Kotlin, texto decimal en rutas si hace falta |
| Curso ofrecido | `course_catalog_id` de texto; no sustituirlo por código de asignatura |
| Solicitud de creación | UUID `request_id`, persistido y reutilizado en reintentos |
| Fechas | Servidor UTC; ordenar con desempate por ID |
| Escrituras | Servicios definidos; no insertar tablas directamente desde Android |
| Realtime | Tablas `public.post` y `public.comment`; filtros y RLS |
| Privados | Docente autor y estudiante destinatario, sujetos a acceso al curso |
| Estado local | Separado por dueño; no es autorización ni publicación confirmada |
| Instalación FCM | `DataStoreHelper.installationId()` estable; se reasocia por cuenta |

Modelos preparados: `PostEntity`, `PostRequest`, `PostPrivateRequest`,
`PostAddResponse`, `PostPrivateResponse`, `CommentResponse`, `CommentRequest`,
`CommentReceipt`, `PostChangeRecord`, `CommentChangeRecord`, `StudentEnrollment`.
Las rutas están en `ApiConstants`.

## Qué entrega cada integrante

- [1: publicación y persistencia](01_PUBLICACION.md).
- [2: muros y cursos](02_MUROS_Y_CURSOS.md).
- [3: comentarios](03_COMENTARIOS.md).
- [4: FCM y apertura](04_NOTIFICACIONES.md).

El módulo incluye UI, ViewModel, repositorios/adaptadores necesarios, pruebas y
su explicación técnica. Los servicios base pueden ampliarse conservando el
contrato; el 5 realiza el despliegue. Reportar cualquier carencia al 5 antes de
cambiar una interfaz o estructura común. No se exige diseñar SQL a los compañeros.

El integrante 1 sí implementa tablas **locales Room** para borradores/pendientes:
esa parte pertenece a su módulo y no modifica la base remota compartida.

## Trabajo con Git y revisión

Si aún no tienes esta copia:

```powershell
git clone https://github.com/SebasZ03/AlertaUNI-Parte3.git
cd AlertaUNI-Parte3
```

Si ya la tienes, guardar primero tus cambios en tu rama; con el árbol limpio,
actualizar la base con `git switch main` y `git pull --ff-only origin main`.
Crear una rama propia desde esa base, por ejemplo:

```powershell
git switch -c integrante-1-publicacion
```

Cada integrante elige un nombre de rama distinto, hace commits de su módulo,
la sube y abre un pull request hacia `main`. El 5 coordina la integración; no
subir directamente a `main` cambios de varios módulos sin revisión.
Si un archivo compartido necesita cambios, coordinarlo antes para evitar
que dos responsables reescriban la misma interfaz.

El [reparto detallado](../DISTRIBUCION_PARTE_3.md) conserva responsabilidades,
pruebas de aceptación y la matriz de 19 criterios. Revisores acordados:

| Autor | Revisor de sus pruebas |
|---|---|
| 1 | 5 |
| 2 | 3 |
| 3 | 2 |
| 4 | 1 |
| 5 | 4 |

Adjuntar al pull request los pasos de prueba, resultados, limitaciones y explicación
técnica de su módulo. El revisor comunica fallos y el autor los corrige.

## Cierre e integración

Entregar commits pequeños y un registro con pasos, resultado y limitaciones.
Primero integrar publicación en línea → muros/detalle → comentarios. Después,
offline/WorkManager, Realtime y FCM. Ningún módulo termina solo porque compila.
No se marca toda la Parte 3 completada por tener login y servicios base operativos.
