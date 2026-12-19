# Enfoca

App Android personal de bienestar digital: te ayuda a usar menos ciertas apps con "intenciones"
(límite de aperturas al día y minutos por apertura). **100 % local**: sin cuentas, sin internet,
sin analítica. Todos los datos se quedan en el teléfono.

> Estado: en desarrollo por fases. Fases 1 (permisos), 2 (intenciones + pausa) y 3 (tiempo de pantalla) completadas.

## Requisitos

- Android 10 o superior (minSdk 29), pensada para Samsung con Android 13+.
- Para compilar: JDK 17+ y Android SDK con la plataforma 35.

## Compilar

```bash
./gradlew assembleDebug        # APK en app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # tests unitarios
```

También se compila en GitHub Actions: pestaña **Actions** > último run > **Artifacts** > `enfoca-debug-apk`.

## Instalar en tu teléfono

**Por USB (recomendado):**
1. Ajustes > Acerca del teléfono > Información del software > toca 7 veces "Número de compilación".
2. Ajustes > Opciones de desarrollador > activa "Depuración USB".
3. Conecta el cable y acepta la huella RSA en el teléfono.
4. `adb install -r app/build/outputs/apk/debug/app-debug.apk`

**Pasando el APK:** cópialo al teléfono y ábrelo (permite "instalar apps desconocidas" para el explorador de archivos).

**Si Samsung no deja instalar:** apaga *Ajustes > Seguridad y privacidad > Auto Blocker*.

### Activar la accesibilidad en una app instalada fuera de Play Store

Android 13+ bloquea el permiso de accesibilidad ("configuración restringida"). Para desbloquearlo:

1. Intenta activar Enfoca en *Ajustes > Accesibilidad > Apps instaladas*. Saldrá un aviso: ciérralo.
2. *Ajustes > Aplicaciones > Enfoca* (Información de la app).
3. Menú **⋮** arriba a la derecha > **Permitir configuración restringida** y confirma con huella/PIN.
4. Vuelve a Accesibilidad y activa Enfoca.

## Permisos y por qué se usan

| Permiso | Para qué |
|---|---|
| Servicio de accesibilidad | Saber qué app está en primer plano (solo eventos de cambio de ventana; no lee contenido). |
| `PACKAGE_USAGE_STATS` | Tiempo de pantalla por app y "Más usadas" (últimos 7 días). |
| `SYSTEM_ALERT_WINDOW` | Mostrar la pantalla de pausa encima de la app bloqueada. |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Que Samsung/Android no cierre el servicio en segundo plano. |
| `POST_NOTIFICATIONS` | Notificación discreta del servicio en primer plano. |
| `RECEIVE_BOOT_COMPLETED` | Reactivar el servicio y las sesiones programadas al reiniciar. |
| `<queries>` (intent LAUNCHER) | Listar las apps instaladas con ícono, sin usar `QUERY_ALL_PACKAGES`. |

No hay permiso de internet: la app no puede enviar datos fuera del teléfono.

## Arquitectura

Módulo único `:app`, MVVM, Hilt, Room, DataStore, Jetpack Compose + Material 3.

```
com.enfoca.app
├─ core/       permisos, tiempo
├─ data/       Room, DataStore, UsageStats
├─ domain/     reglas puras (sin Android) y su lógica testeable
├─ service/    AccessibilityService, servicio en primer plano, boot
├─ overlay/    pantalla de pausa
└─ ui/         tema, navegación, pantallas
```
