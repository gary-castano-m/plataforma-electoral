# Entorno de desarrollo (Windows)

Guía para dejar un PC listo para trabajar en este repositorio. Está escrita para Windows con PowerShell, que es el entorno de trabajo del proyecto.

## Qué necesitas y para qué

| Herramienta | Para qué sirve en este proyecto |
|---|---|
| Git | Control de versiones del monorepo |
| GitHub CLI (`gh`) | Pull requests e issues desde la terminal |
| JDK 21 (Temurin) | Compilar y correr el backend en Spring Boot |
| Python 3.13 | El extractor |
| Flutter + Dart | La app del candidato y la web de administración |
| Android Studio (solo el SDK y el emulador) | Probar la app en un celular virtual |
| Docker | Levantar PostgreSQL local y empaquetar los servicios para Cloud Run |
| Google Cloud CLI (`gcloud`) | Hablar con el proyecto de Google Cloud desde la terminal y desplegar en Cloud Run |
| VS Code | El editor. Las extensiones recomendadas vienen en `.vscode/extensions.json` |

Maven y Gradle **no** se instalan aparte: el proyecto de Spring Boot trae su *wrapper* (`mvnw`), que descarga la versión exacta que el proyecto necesita. Así todos compilamos con la misma versión.

## 1. JDK 21 y `JAVA_HOME`

**El concepto.** Cuando escribes `java` en la terminal, Windows busca ese programa en las carpetas de la variable `PATH`, en orden, y usa el primero que encuentra. Herramientas como Maven, Gradle y VS Code no se fían del `PATH`: leen la variable `JAVA_HOME`, que apunta a la carpeta raíz de *un* JDK. Si `JAVA_HOME` está vacío, cada herramienta elige por su cuenta, y puede pasar que compiles con Java 23 en tu PC mientras el servidor corre Java 21. Ahí aparecen errores que "en mi PC funcionaban".

```powershell
winget install EclipseAdoptium.Temurin.21.JDK
```

Luego cierra y abre la terminal, y busca dónde quedó instalado:

```powershell
Get-ChildItem "C:\Program Files\Eclipse Adoptium"
```

Fija `JAVA_HOME` para tu usuario (cambia la carpeta por la que te salió):

```powershell
[Environment]::SetEnvironmentVariable("JAVA_HOME", "C:\Program Files\Eclipse Adoptium\jdk-21.0.x-hotspot", "User")
```

Comprueba en una terminal **nueva**:

```powershell
echo $env:JAVA_HOME
& "$env:JAVA_HOME\bin\java" -version   # debe decir 21
```

Si `java -version` sola sigue diciendo 23, es porque el Java de Oracle está antes en el `PATH`. No pasa nada mientras `JAVA_HOME` apunte a la 21, porque el wrapper usa esa. Si quieres que todo diga 21, desinstala el JDK 23 desde *Configuración → Aplicaciones*.

## 2. Google Cloud CLI

```powershell
winget install Google.CloudSDK
```

Comprueba en una terminal nueva:

```powershell
gcloud --version
```

Todavía **no** corras `gcloud init`. Eso se hace cuando creemos el proyecto de Google Cloud, y lo haces tú en el navegador con tu cuenta.

## 3. Extensiones de VS Code

Abre la carpeta del repositorio en VS Code. Abajo a la derecha te ofrece instalar las extensiones recomendadas: acepta. Si no aparece, ve a Extensiones, escribe `@recommended` e instálalas. Las que te faltaban son **Flutter** (instala Dart sola), **Cloud Code** (Google Cloud), **EditorConfig** y **Ruff**.

## 4. GitHub CLI

El token guardado se vence de vez en cuando. Para renovarlo:

```powershell
gh auth login
```

Elige GitHub.com, HTTPS y "Login with a web browser". Comprueba con `gh auth status`.

## 5. Clonar el repositorio

```powershell
cd C:\Users\user\Electoral
git clone https://github.com/gary-castano-m/plataforma-electoral.git
code plataforma-electoral
```

## Comprobación final

Todo esto debe responder con una versión:

```powershell
git --version; gh --version; & "$env:JAVA_HOME\bin\java" -version
python --version; flutter --version; docker --version
gcloud --version
flutter doctor
```

`flutter doctor` te dice si falta algo del lado de Android (licencias, emulador). Si pide aceptar licencias, corre `flutter doctor --android-licenses`.
