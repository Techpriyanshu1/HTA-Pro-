# HTA Pro — AppForge Studio

A complete Web-to-Android platform that converts Website URLs, HTML/CSS/JS code, multi-file projects, ZIP archives, and React/Vue/Vite builds into signed Android **APK** and **AAB** packages with a custom splash screen, adaptive launcher icon, and the native `window.FreeApp` JavaScript bridge.

## Project Structure

- `app/` — **Native Android Client (Kotlin + Jetpack Compose)** with Room persistence, 11-step App Creation Wizard, real `FreeAppBridge` Live Runner, ZXing QR code viewer, and Gradle Wrapper Bundle Exporter.
- `web-frontend/` — **React + TypeScript + Vite** responsive mobile-first web builder UI.
- `backend/` — **Node.js + Express + SQLite** REST API, secure ZIP path-traversal checks, SSRF URL validator, and persistent build job queue.
- `android-worker/` — **Isolated Docker Android Build Worker** (JDK 17, Android SDK 35, Gradle 8.7, `keytool`, `apksigner`, `jarsigner`).
- `android-wrapper-template/` — **Java Android WebView Wrapper Template** with `MainActivity.java` and `FreeAppBridge.java`.
- `.github/workflows/release-apk.yml` — Automated GitHub Actions workflow that builds and publishes the latest `HTA-Pro-latest.apk` directly on push so raw APK download works without manual tag creation.

## Local Development

### 1. Android App
Open the root repository in Android Studio or run:
```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

### 2. Backend + React Frontend + Docker Android Worker
```bash
cp deploy.env.example .env.docker
docker compose --env-file .env.docker up --build
```
- Web Frontend: `http://localhost:8080`
- Backend API: `http://localhost:4000/api/health`

### 3. Backend Unit Tests
```bash
cd backend && npm install && npm test
```
