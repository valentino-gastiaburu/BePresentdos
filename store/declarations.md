# Borradores para las declaraciones de Play Console

> Revisa y ajusta cada texto con lo que de verdad hace la versión que subas. Las respuestas deben coincidir con la política de privacidad y con la app.

## (a) Declaración de uso de AccessibilityService
**¿Es una herramienta de accesibilidad?** No. No uses esta etiqueta (la app no declara `isAccessibilityTool`).

**Función principal que requiere el servicio (obligatoria):**
> Enfoca es una app de bienestar digital. Usa el servicio de accesibilidad únicamente para detectar qué aplicación pasa a primer plano (evento de cambio de ventana; solo el nombre de paquete) y así mostrar una pantalla de pausa o de bloqueo antes de que el usuario use una app que él mismo eligió limitar. Sin este servicio la función principal (pausa y límites por app) no puede funcionar, porque Android no ofrece otra API para saber en tiempo real qué app se abre.

**Qué datos se acceden y cómo:**
> Solo el nombre de paquete de la app en primer plano. El servicio declara `canRetrieveWindowContent="false"`: no lee el contenido de las pantallas, ni textos escritos, ni contraseñas. No realiza gestos ni acciones en otras apps. Los datos se procesan en el dispositivo y no salen de él: la app no tiene permiso de internet.

**Divulgación destacada y consentimiento:**
> Antes de abrir la configuración de accesibilidad, la app muestra una pantalla completa titulada "Enfoca necesita el servicio de accesibilidad" que explica qué hace y qué no hace, con botones "Acepto" y "No acepto". Si el usuario no acepta, no se abre la configuración y el servicio ignora todos los eventos. La aceptación se guarda con fecha.

**Acciones autónomas:** El servicio no ejecuta acciones globales por su cuenta. Al terminar el tiempo de una apertura solo muestra la pantalla de Enfoca encima; el usuario decide si pulsa "Mejor no" (ir al inicio).

## (b) Servicio en primer plano (FOREGROUND_SERVICE_SPECIAL_USE)
**Subtipo / propiedad:** bloqueo de apps programado por el usuario.

> El servicio en primer plano se inicia solo mientras el usuario tiene un bloqueo manual o una sesión programada activos, y se detiene solo cuando no queda ninguno. Muestra una notificación persistente y discreta. Sirve para que el sistema no cierre el proceso que hace cumplir el bloqueo que el usuario pidió. No encaja en otros tipos (datos, ubicación, multimedia, etc.) porque su función es de bienestar digital y de planificación de horarios por el usuario. Ningún dato sale del dispositivo.

**Video:** ver `video-guion.md` (muestra una sesión activa con su notificación).

## (c) Permisos sensibles
**SYSTEM_ALERT_WINDOW (mostrar sobre otras apps):**
> Se usa solo para dibujar la pantalla de pausa o de bloqueo de Enfoca encima de la app que el usuario eligió limitar, como respaldo cuando el sistema no permite abrir la pantalla normal desde segundo plano. No captura la pantalla ni lee otras apps.

**PACKAGE_USAGE_STATS (acceso de uso):**
> Se usa solo para mostrar al usuario su tiempo de pantalla por app y por día/semana, y sus apps más usadas, dentro de Enfoca. Los datos se calculan y se guardan en el dispositivo; no se envían ni se comparten.

**REQUEST_IGNORE_BATTERY_OPTIMIZATIONS (si la consola lo pide):**
> Opcional. Se ofrece al usuario para que Android no cierre el servicio mientras hay un bloqueo activo. El usuario puede rechazarlo.

**No se usa `QUERY_ALL_PACKAGES`.** La lista de apps se obtiene con `<queries>` para apps con ícono de inicio.

## (d) Seguridad de los datos
- ¿Recopila o comparte datos de usuario requeridos? **No.**
- Todo se procesa y guarda en el dispositivo; no hay transmisión de datos; no hay SDK de terceros que recopilen datos; no hay permiso de internet.
- ¿Los datos se cifran en tránsito? No aplica: no hay transmisión.
- ¿Pueden los usuarios pedir que se borren los datos? Sí: desinstalando la app o borrando sus datos en Ajustes del teléfono (están solo en el dispositivo).
- Política de privacidad: la URL de GitHub Pages (`docs/`), ya enlazada también dentro de la app.
- Anuncios: **No contiene anuncios.** (Si algún día se añaden, hay que actualizar esta sección y la declaración de anuncios.)

## (e) Clasificación de contenido y público objetivo
- **Público objetivo:** adultos y adolescentes mayores (por ejemplo 18+). **No** marcar rangos de edad infantiles. Indicar que la app **no está dirigida a niños** ni los atrae (diseño sobrio, sin personajes ni contenido infantil).
- **Cuestionario de clasificación (IARC):** categoría "Utilidad / Productividad". Sin violencia, sin contenido sexual, sin lenguaje fuerte, sin drogas, sin apuestas, sin compras, sin funciones sociales ni de compartir ubicación, sin contenido generado por usuarios.
- **Política de familias:** no aplica (no dirigida a niños).
- **Categoría de la app:** Herramientas o Productividad (mejor: Productividad).
- **Declaración de salud:** responder que **no** es una app de salud; no ofrece diagnóstico ni tratamiento.
