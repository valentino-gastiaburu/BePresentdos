# Lista final antes de subir a Play Console

## Código y build
- [ ] `versionCode` aumentado en `app/build.gradle.kts` (cada subida necesita uno mayor).
- [ ] `./gradlew testDebugUnitTest` sin fallos.
- [ ] `keystore.properties` listo y `./gradlew bundleRelease` genera el .aab **firmado con tu llave** (no la de prueba).
- [ ] Probaste en tu teléfono el APK release equivalente: onboarding con los 3 avisos, pausa, "Bloquear ahora", sesión programada, reinicio del teléfono.
- [ ] El .aab y la llave están guardados en al menos 2 lugares; ninguno en git.
- [ ] Guardaste `mapping.txt` de esta versión.

## Cuenta y app
- [ ] Cuenta de desarrollador verificada (cuenta personal: 12 testers y 14 días de prueba cerrada antes de producción).
- [ ] App creada con el nombre correcto, idioma español, tipo "App", gratuita.
- [ ] Play App Signing activado.

## Política y contenido
- [ ] GitHub Pages activo (Settings → Pages → rama `main`, carpeta `/docs`) y la URL abre la política.
- [ ] `AppLinks.PRIVACY_POLICY_URL` coincide con esa URL real.
- [ ] URL de la política pegada en Play Console.
- [ ] Contacto `chiddinos@gmail.com` visible en la ficha.

## Declaraciones (usa `declarations.md`)
- [ ] Declaración de AccessibilityService con el video subido (`video-guion.md`).
- [ ] Declaración del servicio en primer plano (specialUse) con video.
- [ ] Justificación de SYSTEM_ALERT_WINDOW y PACKAGE_USAGE_STATS.
- [ ] Seguridad de los datos: no se recopila ni comparte nada.
- [ ] Clasificación de contenido (IARC) y público objetivo: no dirigida a niños.
- [ ] Declaración de anuncios: **sin anuncios**.
- [ ] Sin `QUERY_ALL_PACKAGES` ni `isAccessibilityTool`.

## Ficha de tienda
- [ ] Título, descripción corta y larga de `listing-es.md` (el nombre real puede ser distinto del provisional).
- [ ] Ícono `assets/icon-512.png` (512×512).
- [ ] Gráfico destacado `assets/feature-graphic-1024x500.png`.
- [ ] Al menos 2 capturas de pantalla del teléfono (Inicio, pausa, sesiones, tiempo de pantalla), sin datos personales.
- [ ] Revisaste que no haya afirmaciones médicas.

## Después
- [ ] Prueba cerrada → 12+ testers durante 14 días seguidos → solicitar producción.
- [ ] Despliegue gradual al publicar en producción.
