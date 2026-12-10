# HTA Pro — Deployment Guide

## Services Deployed Separately from AI Studio Preview
Google AI Studio's preview environment runs the native Android client (`app/`). To compile **signed third-party APKs and AABs** on demand from inside the app or web UI, deploy the backend and isolated Android worker:

1. **Provision a Linux VM / Cloud Run / Kubernetes Host** with Docker Engine (>= 4 GB RAM recommended for Gradle).
2. **Configure Secrets**:
   ```bash
   cp deploy.env.example .env.docker
   # Set strong values for WORKER_SECRET and DEFAULT_KEYSTORE_PASS
   ```
3. **Start the Stack**:
   ```bash
   docker compose --env-file .env.docker up -d --build
   ```
4. **Expose HTTPS** via Caddy / Nginx / Cloudflare Tunnel pointing to `:4000` (API) and `:8080` (Web Frontend).
5. **Connect the Android App**:
   Open **HTA Pro -> Settings -> Remote Android Build Worker**, enter your HTTPS Backend API URL, and tap **Verify Worker**.

## Direct GitHub APK Releases (No Manual Tagging)
Every push to `main` triggers `.github/workflows/release-apk.yml`, which compiles the Android APK and updates the `latest-apk` release/branch artifact so the raw APK link is always directly downloadable.
