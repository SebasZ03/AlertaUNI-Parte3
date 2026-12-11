# Cuentas y cursos de prueba · 2026-B

Proyecto Supabase del equipo: `pvveshoahnnmvybjmznx`. Los ocho cursos se transcriben
de la captura entregada por el integrante 5. Los nombres/códigos son los de esa
captura; la distribución de docentes, grupos y matrículas es una asignación de
prueba, no una relación de personas o matrículas universitarias reales.

## Cuentas por integrante

| Integrante | Docente | Estudiante |
|---|---|---|
| 1 | `docente1@example.com` | `estudiante1@example.com` |
| 2 | `docente2@example.com` | `estudiante2@example.com` |
| 3 | `docente3@example.com` | `estudiante3@example.com` |
| 4 | `docente4@example.com` | `estudiante4@example.com` |

Estas ocho identidades son usuarios reales de Supabase Auth, creados por la
administración con email confirmado. Se ingresa con correo y contraseña;
`example.com` no proporciona buzones para recibir correo ni cuentas de Google.
Las contraseñas se entregan aparte: el administrador dispone de
`.local/cuentas_pruebas_2026B.csv`, ignorado por Git. No copiarlo al repositorio.

Las dos cuentas obligatorias `esuarezlo@unsa.edu.pe` y `esuarezlo@gmail.com`
conservan sus identidades, roles, contraseñas y relación con `IDNP-2026B-A`.
Ahora hay cinco docentes y cinco estudiantes en total.

## Catálogo y asignaciones

| Código | Curso | Docente de prueba | Estudiantes de prueba | Grupo |
|---|---|---|---|---|
| 1704252 | Gestión de Proyectos de Software | docente1 | estudiante1, estudiante2 | A |
| 1704254 | Calidad de Software | docente1 | estudiante1, estudiante2 | A |
| 1704255 | Auditoría de Sistemas | docente2 | estudiante2, estudiante3 | A |
| 1704256 | Diseño y Arquitectura de Software | docente2 | estudiante2, estudiante3 | A |
| 1704257 | Negocios Electrónicos (E) | docente3 | estudiante3, estudiante4 | A |
| 1704258 | Introducción al Desarrollo de Software de Entretenimiento (E) | docente3 | estudiante3, estudiante4 | A |
| 1704259 | Introducción al Desarrollo de Nuevas Plataformas (E) | docente4 | estudiante4, estudiante1 | B |
| 1704260 | Aspectos Formales de Especificación y Verificación | docente4 | estudiante4, estudiante1 | A |

Son **ocho asignaturas, nueve cursos ofrecidos y diecisiete matrículas** contando
la sección A original de IDNP y su matrícula de evaluación. Cada nuevo docente ve
dos cursos y cada nuevo estudiante cuatro. No es un error que cada usuario vea
solo parte del catálogo: el servidor filtra por asignación o matrícula.

Los cursos ofrecidos nuevos usan `CÓDIGO-2026B-GRUPO`, por ejemplo
`1704252-2026B-A` o `1704259-2026B-B`. El ID original `IDNP-2026B-A` se conserva.
La asignatura IDNP conserva `course_id=IDNP` y actualiza su código visible a
`1704259`; no se crea una asignatura duplicada ni se rompen sus referencias.
Usar siempre los identificadores devueltos por los servicios, sin fijarlos en UI.

## Escenario listo para probar permisos

En Gestión de Proyectos de Software (`1704252-2026B-A`):

1. `docente1` publica un anuncio público: `estudiante1` y `estudiante2` pueden verlo.
2. Publica uno privado para `estudiante1`: su autor y destinatario pueden verlo;
   `estudiante2`, aun estando matriculado, no puede leerlo ni comentar allí.
3. `estudiante3` está fuera de ese curso: no debe consultar su contenido.
4. `docente2` es docente de otros cursos: no debe publicar ni listar alumnos aquí.

Repetir rotando números según la tabla. Para comentarios, probar desde docente
y estudiante en dos instalaciones. Para FCM, registrar cada instalación y contrastar
destinatario, compañero del curso y usuario externo; requiere integrar el emisor.
Estas son pruebas de los módulos pendientes, no resultados ya acreditados.

Usar títulos con prefijo de integrante, por ejemplo `[I2] Actualización incremental`.
La base es compartida: un cambio puede aparecer en las instalaciones autorizadas
de otros compañeros. No borrar datos ajenos durante las pruebas.

## Administración y repetición

El integrante 5 ya carga los datos en el proyecto del equipo. Los integrantes 1–4
solo inician sesión y consumen los contratos; no ejecutan SQL ni crean usuarios.

El administrador dispone de:

- [`Backend/prepare_team_testing.py`](../Backend/prepare_team_testing.py): alta por
  API administrativa, confirmación de los ocho emails y verificaciones HTTPS.
- [`team_testing_2026B.sql`](../Backend/supabase/seeds/team_testing_2026B.sql):
  lista autorizada, catálogo, asignaciones y matrículas; sin contraseñas.
- [`team_fixture.sql`](../Backend/tests/team_fixture.sql): prueba local de la
  secuencia antes/después de Auth, repetición y aislamiento entre cursos.

Para otro entorno de pruebas autorizado, `python Backend/prepare_team_testing.py
--apply` solicita las ocho contraseñas sin mostrarlas, crea/reutiliza únicamente
las identidades de esta fixture y aplica la semilla antes y después de Auth.
Si se repite, actualiza las contraseñas de esas ocho cuentas según lo introducido.
No cambia las contraseñas obligatorias ni activa notificaciones.

`python Backend/prepare_team_testing.py --verify` solo comprueba cuentas existentes
con las contraseñas introducidas; no modifica cursos ni usuarios. Las sesiones de
verificación se cierran con alcance local para conservar las sesiones Android.
