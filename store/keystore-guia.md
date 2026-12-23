# Guía: crear y guardar tu keystore (Play App Signing)

## 1. Crear la llave de subida (una sola vez)
En PowerShell, desde la carpeta del proyecto (fuera de git, por ejemplo un nivel arriba):

```
& "C:\Program Files\Java\jdk-21\bin\keytool.exe" -genkeypair -v `
  -keystore ..\enfoca-release.jks -alias enfoca `
  -keyalg RSA -keysize 2048 -validity 10000
```
Te pedirá una contraseña (la del keystore y la de la llave; puedes usar la misma) y tus datos (nombre, país). **Apunta las contraseñas.**

## 2. Decirle al proyecto dónde está
Copia `keystore.properties.example` a `keystore.properties` (ya está en `.gitignore`) y rellénalo:
```
storeFile=../enfoca-release.jks
storePassword=TU_CONTRASEÑA
keyAlias=enfoca
keyPassword=TU_CONTRASEÑA
```

## 3. Compilar el .aab firmado
```
.\gradlew bundleRelease
```
Sale en `app\build\outputs\bundle\release\app-release.aab`. Guarda también `app\build\outputs\mapping\release\mapping.txt` de cada versión (sirve para leer errores).

## 4. Play App Signing
En Play Console, al crear la app y subir el primer .aab, acepta **Play App Signing** (viene activado por defecto). Google guarda la llave de **firma** final; tu keystore es solo la llave de **subida**. Si pierdes la llave de subida, puedes pedir un reinicio a Google; si no usaras Play App Signing, perderla significaría no poder actualizar nunca la app.

## 5. Guárdala bien
- **Guarda el .jks y las contraseñas en al menos dos lugares distintos** (por ejemplo, un pendrive y tu gestor de contraseñas o un almacenamiento en la nube privado).
- **Nunca la subas a git** ni la compartas. `*.jks`, `*.keystore` y `keystore.properties` ya están en `.gitignore`.
- Si alguna vez se filtra, puedes pedir a Google que reinicie la llave de subida.
