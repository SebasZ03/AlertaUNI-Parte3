# Configuración desde cero

## 1. Crear Supabase (usuario)

1. Acceder a https://supabase.com/dashboard con una cuenta propia.
2. Crear una organización si hace falta. El plan gratuito sirve para comenzar;
   revisar los límites que muestre la plataforma antes de aceptar cambios de plan.
3. Crear un proyecto, por ejemplo `AlertaUNI-Parte3`, y elegir una región cercana
   a Perú entre las disponibles. Guardar la contraseña de la base en un gestor.
4. Esperar la creación. Obtener Project URL y clave **publishable** o **anon**
   desde Connect / Settings / API Keys, según la interfaz disponible.
5. Compartir para la configuración solo URL y clave pública. No pegar contraseñas,
   access tokens, claves secret/service_role o credenciales administrativas en chats.

No es necesario crear tablas manualmente ni contratar Firebase para este paso.

## 2. Instalar el esquema (administrador del proyecto)

Este procedimiento es para un proyecto nuevo y vacío. La migración no se debe
ejecutar sobre una base con tablas homónimas sin revisar una estrategia de migración.

1. Abrir SQL Editor y ejecutar el contenido completo de
   `Backend/supabase/migrations/202612080001_shared_foundation.sql` una sola vez.
2. En un entorno nuevo, ejecutar después `202612080002_module_contracts.sql`.
   En el proyecto del equipo ambas migraciones ya están aplicadas: los compañeros
   no vuelven a ejecutarlas. Ejecutar `Backend/supabase/seed.sql`. Prepara la lista administrativa de las
   dos cuentas y un curso; no crea contraseñas ni simula usuarios Auth.
3. En Authentication / Users, crear mediante la consola las cuentas
   `esuarezlo@unsa.edu.pe` y `esuarezlo@gmail.com` con contraseñas fuertes de
   evaluación y correo confirmado (Auto confirm si la consola ofrece esa opción).
   Son cuentas del **proyecto Supabase**, no nuevas cuentas Google/Gmail.
4. Ejecutar de nuevo `seed.sql`. Vincula perfiles existentes y prepara docente,
   estudiante y matrícula en `IDNP-2026B-A`. Se puede repetir sin duplicarlos.
5. Mantener deshabilitado el registro público con correo. No hay pantalla de
   registro de estudiantes. Entregar las contraseñas al docente por un canal acordado,
   nunca en el README o Git. Los nombres y código de evaluación de la semilla son
   etiquetas iniciales; sustituirlos por datos autorizados si corresponde.

Verificar administrativamente:

```sql
select email,user_type,status,is_full_profile from public.user_profile;
select * from public.student_enrollment;
```

`user_type=1`: docente. `user_type=2`: estudiante. Para añadir integrantes o un
tercer estudiante de pruebas, insertar primero sus datos autorizados en
`private.account_allowlist`, crear su usuario Auth y preparar su matrícula.
Un correo sin confirmar o no autorizado no recibe un perfil con acceso.
Si ya existía el usuario, ejecutar la consulta de aprovisionamiento de `seed.sql`.

En el proyecto del equipo también están preparadas las ocho cuentas y el catálogo
2026-B de [Cuentas y cursos de prueba](AMBIENTE_PRUEBAS.md). La semilla ampliada
`Backend/supabase/seeds/team_testing_2026B.sql` es de datos, no una tercera migración
de esquema. Los compañeros no la vuelven a ejecutar. El administrador utiliza
`Backend/prepare_team_testing.py` para altas Auth confirmadas y verificaciones;
ninguna contraseña se incluye en la semilla o documentación versionada.

No editar roles desde Android. Suspender una cuenta con `user_profile.status=0`.
Deshabilitar la lista de autorización evita nuevos aprovisionamientos; para revocar
una cuenta existente hay que suspender también su perfil. El cambio de correo Auth
suspende el perfil anterior para revisión administrativa.

## 3. Publicar Edge Functions (administrador)

El wrapper del repositorio usa Supabase CLI **3.5.0** en `.local/supabase-cli`.
Desde la raíz del repositorio, con Node/npm instalados:

```powershell
.\Backend\Supabase.ps1 -Action Login
.\Backend\Supabase.ps1 -Action List
.\Backend\Supabase.ps1 -Action Deploy
```

El wrapper obtiene el ref del proyecto de `AlertaUNI/local.properties`.
En CLI 3.5.0 el argumento es `--remote=REF` (las versiones antiguas usaban
`--project-ref`). Usa `--use-api` para empaquetar en el servidor sin Docker y no
utiliza `--prune`. No empuja la base de datos ni vuelve a aplicar la migración
que ya se ejecutó desde SQL Editor. El archivo `config.toml` define `verify_jwt=false` porque cada endpoint
verifica el JWT del usuario con `supabase.auth.getUser(token)`, comprueba el perfil
y conserva ese JWT para RLS. No quitar esa validación. El gateway no valida claves
publishable como JWT de usuario.

El runtime alojado proporciona `SUPABASE_URL` y `SUPABASE_ANON_KEY`. Ningún endpoint
cliente necesita service_role. Registrar el resultado de despliegue de todas las
funciones. La comprobación TypeScript nativa se realiza con:

```powershell
deno check supabase/functions/*/index.ts
```

Si el shell no expande el comodín, pasar los archivos individualmente. Las pruebas
Node de este repositorio comprueban sintaxis y comportamiento HTTP con un doble
del cliente; no sustituyen `deno check` ni las pruebas alojadas.

## 4. Conectar Android

Para el equipo, URL/clave pública están incluidas en `AlertaUNI/config/backend.properties`.
No es necesario copiarlas a cada PC. Solo para otro entorno o una sobrescritura
administrada, copiar `AlertaUNI/local.properties.example` como `AlertaUNI/local.properties`:

```properties
sdk.dir=C:/Users/Usuario/AppData/Local/Android/Sdk
SUPABASE_URL=https://TU_REF.supabase.co
SUPABASE_PUBLIC_KEY=TU_CLAVE_PUBLICA
GOOGLE_WEB_CLIENT_ID=
```

También se admiten variables de entorno o propiedades Gradle de esos nombres.
La prioridad es propiedad Gradle, entorno, archivo local y configuración pública compartida. No utilizar una clave
secret ni service_role. Instalar el APK e iniciar sesión con las cuentas creadas.

Prueba mínima real: ambos roles, cursos correctos, acceso autorizado y rechazo
de un privado desde un tercero, cierre/reapertura y cambio de cuenta.

## 5. Google opcional y preservación del ingreso original

Para conservar el botón Google: crear/configurar OAuth en Google Cloud, registrar
el paquete `com.erns.alertauni` y las huellas de las firmas utilizadas, configurar
el proveedor en Supabase y completar `GOOGLE_WEB_CLIENT_ID` con el Client ID web.
La lista de cuentas aprobadas y el rol del servidor se mantienen para ambos métodos.
Revisar la configuración de altas OAuth si se permite el primer ingreso federado;
la lista administrativa sigue impidiendo acceso a los datos a cuentas no aprobadas.
No asumir que las credenciales de evaluación Supabase permiten ingresar a Google.

## 6. Firebase y FCM (integrante 4 con apoyo del 5)

Crear un proyecto Firebase del equipo y registrar su app Android. Descargar su
`google-services.json` real a `AlertaUNI/app/`. Preparar credenciales de servidor
para el emisor y guardarlas solo en secretos del entorno servidor. Completar:

- Registro del dispositivo usando `DataStoreHelper.installationId()` y las funciones
  `service-device-register` / `service-device-unregister`.
- Consumo seguro de `notification_outbox`, selección mediante
  `notification_recipients(post_id)` y seguimiento de entregas.
- Canal, permiso Android 13+, estados de la app y navegación al anuncio por ID.

No hay todavía un consumidor ni programación de la cola. Las notificaciones no se
envían por el mero hecho de desplegar esta base. FCM es un sistema con posibles
reentregas: usar una identidad estable del evento en Android. Una fila de entrega
única evita repetir procesamiento, pero no promete entrega exactamente una vez.

## Fuentes oficiales

- https://supabase.com/docs/guides/getting-started/quickstarts/kotlin
- https://supabase.com/docs/guides/getting-started/api-keys
- https://supabase.com/docs/guides/database/postgres/row-level-security
- https://supabase.com/docs/guides/functions/auth
- https://supabase.com/docs/guides/auth/social-sign-in/auth-google
- https://firebase.google.com/docs/cloud-messaging/android/get-started

## Comprobación pública de conectividad

```powershell
python Backend/tests/check_remote_public.py
```

Solo utiliza la URL y clave pública de `local.properties`. Verifica Auth, rechazo
de lectura anónima de anuncios y presencia del endpoint de perfil. No intenta
iniciar sesión ni cambia datos. Antes del despliegue el endpoint devuelve 404;
después debe devolver 401 `UNAUTHENTICATED` sin un JWT de usuario.

## Comprobación de cuentas reales

```powershell
python Backend/tests/check_remote_accounts.py
```

Solicita las contraseñas mediante entrada oculta, sin guardarlas. Comprueba perfil,
cursos, matrículas, muro y rechazos de permisos, y cierra solo sus propias sesiones
de prueba. No sustituye las pruebas de interfaz ni de publicación positiva.

## Preparación del secreto FCM (solo integrante 5)

Proyecto cliente actual: `alertauni-p3`, paquete `com.erns.alertauni`. La credencial
Android está incluida como configuración pública. La cuenta de servicio del emisor
es otro archivo: no se adjunta al chat ni se publica. Con la clave descargada y
una sesión CLI administrativa, el 5 utiliza:

```powershell
python Backend/configure_fcm.py --credentials "C:/ruta/protegida/cuenta-servicio.json"
```

Valida el proyecto, guarda tres secretos de Edge Functions y conserva el secreto
interno del despacho en Vault para el programador futuro. Los archivos de transporte
se crean en `.local` y se eliminan al terminar, sin imprimir valores. El archivo
original permanece en la ubicación protegida elegida por el administrador.
No activa el envío ni programa todavía un emisor sin implementar.

### Estado FCM compartido y activación posterior

La configuración cliente `alertauni-p3`, los tres secretos y el secreto del
programador en Vault ya están preparados. Google OAuth aceptó la credencial y
FCM validate_only respondió INVALID_ARGUMENT con un token ficticio. No se entregó
ningún mensaje ni se acreditó recepción en dispositivos.

El 5 prepara/recrea el job desactivado con `python Backend/fcm_dispatch_schedule.py`.
La frecuencia es un minuto, con timeout HTTP de 60 s. Tras integrar y comprobar
el emisor del 4, desplegarlo con el wrapper Supabase y activar con:

```powershell
python Backend/fcm_dispatch_schedule.py --activate
```

El script rechaza activar si no encuentra `service-fcm-dispatcher` ACTIVE y sin
verificación JWT del gateway. El emisor debe usar `_shared/worker.ts`, que autentica
el secreto del servidor; un JWT de usuario no permite despachar la cola.
Solo el 5 ejecuta estos pasos. Los integrantes 1–4 no editan configuración remota.
