# Integrante 4: FCM y apertura

Leer primero `00_LEER_PRIMERO.md`. No crear tablas, triggers o proyectos. El 5
prepara Firebase, secretos y programación compartida; tú implementas el módulo
Android y el emisor de servidor sobre este contrato.

## Configuración que entrega el 5

- App Firebase registrada para `com.erns.alertauni` y archivo cliente real.
- Secretos de servidor con nombres fijos: `FCM_PROJECT_ID`, `FCM_SERVICE_ACCOUNT_JSON`
  y `FCM_DISPATCH_SECRET`; nunca se incluyen en APK o Git.
- El runtime Supabase entrega `SUPABASE_URL` y `SUPABASE_SERVICE_ROLE_KEY` al servidor.
- Ruta reservada para el emisor: `service-fcm-dispatcher`. El 5 prepara la configuración
  y la programación al integrar ese código. Firebase cliente, secretos y job están
  preparados. El job `alertauni-fcm-dispatch` tiene frecuencia de un minuto y sigue
  INACTIVO hasta que el 5 pruebe e integre tu emisor. No tienes que crear el job.

## Android

1. Obtener/renovar token FCM y asociarlo tras login con `REGISTER_DEVICE`:
   `installation_id` = `DataStoreHelper.installationId()` y `fcm_token`.
2. Usar siempre ese mismo UUID de instalación. El servidor reasocia atómicamente
   dispositivo/cuenta; el cierre compartido llama a `UNREGISTER_DEVICE` antes de logout.
3. El manifiesto ya declara permiso, servicio, canal e icono y la Activity usa
   `singleTop`. `NotificationContract` fija canal `alertauni_anuncios`, extras
   `post_id`/`event_id`, y la Application crea el canal. Completar receptor,
   presentación y solicitud del permiso **en tiempo de ejecución** Android 13+; probar primer plano,
   segundo plano y app cerrada normalmente. Evitar doble presentación automática/manual.
4. Payload acordado: `event_id`, `post_id`, `title`, `summary`. Identidades en texto.
   Resumen breve; no reenviar contenido completo ni adjuntos. Usar identidad estable
   del evento para deduplicar notificaciones visibles, también ante reentregas FCM.
5. PendingIntent/navegación deben abrir el anuncio exacto. Con sesión pendiente,
   conservar destino y resolverlo tras autenticar; el detalle revalida permisos.

## Emisor seguro (código de tu módulo)

Usar el wrapper compartido, ya probado, en la ruta `service-fcm-dispatcher`:

```typescript
import { workerEndpoint } from '../_shared/worker.ts'
Deno.serve(workerEndpoint(async (_req) => {
  // Tu implementación: reclamar, enviar y confirmar; devolver solo contadores.
  return { processed: 0 } // Sustituir: no es un emisor terminado.
}))
```

El ejemplo solo muestra la firma: no entregarlo con el cuerpo de marcador.
El wrapper valida `FCM_DISPATCH_SECRET` y oculta excepciones sensibles.
No es un endpoint para llamar desde Android. Utilizar un cliente administrativo solo
en ese proceso. No reutilizar `endpoint()` de usuarios como autorización del planificador. El 5 conserva el acceso al despliegue y la configuración remota.

RPC disponibles exclusivamente para `service_role`:

| RPC | Entrada / resultado |
|---|---|
| `claim_notification_events` | `p_limit` (1–50, predeterminado 10). Devuelve eventos, `post_id`, `lease_token`, vencimiento e intentos. |
| `prepare_notification_deliveries` | `p_event_id`, `p_lease_token`. Devuelve instalaciones/tokens aún no marcados enviados y actualmente autorizados. |
| `record_notification_delivery` | Evento, lease, instalación, éxito, ID proveedor/error. Registra resultado sin duplicar éxitos ya confirmados. |
| `finish_notification_event` | Evento, lease, éxito, error y `p_retryable`. Confirma o programa reintento. Devuelve false si se perdió el lease. |

Flujo: reclamar lote → resolver receptores → cargar anuncio del evento → construir
título/resumen → enviar FCM → registrar cada entrega → finalizar evento. La audiencia
se calcula en el servidor: docente y matriculados para públicos; docente y estudiante
destinatario para privados, siempre con perfiles/curso activos.

El lease dura 2 minutos. La petición del programador espera hasta 60 segundos;
procesar lotes que terminen dentro de ese tiempo y antes del vencimiento. Si se
pierde, detener ese trabajo; un trabajador antiguo no puede confirmar la nueva
reclamación. Hay hasta 8 intentos de evento, backoff desde 30 s hasta 1 h y fallo
terminal administrable. Errores permanentes se finalizan con `p_retryable=false`.
Reintentos omiten las entregas registradas como enviadas. Invalidar tokens FCM
rechazados por el proveedor desde el proceso servidor.

Los leases y la fila única no prometen exactamente una entrega FCM si se pierde
la respuesta del proveedor. Por eso se conserva `event_id` para deduplicar Android.
No guardar tokens/payloads privados en logs; registrar códigos y referencias necesarias.

## Pruebas y entrega

Públicos y privados reales, audiencia correcta con un tercero excluido, payload
revisado, tres estados de app, arranque frío, navegación tras login y ausencia de
duplicados por reintento de publicación. Entregar código de emisor/cliente, evidencia
y explicación. Una prueba manual desde la consola Firebase no cierra el módulo.
