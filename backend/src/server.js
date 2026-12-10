import express from "express";
import cors from "cors";
import helmet from "helmet";
import multer from "multer";
import crypto from "node:crypto";
import fs from "node:fs";
import path from "node:path";
import { initDatabase } from "./db.js";
import { validateProjectConfig, validateZipBufferSecurity } from "./security.js";

export function createApp(options = {}) {
  const dataDir = options.dataDir || process.env.DATA_DIR || "./data";
  const uploadsDir = path.join(dataDir, "uploads");
  const artifactsDir = process.env.ARTIFACTS_DIR || path.join(dataDir, "artifacts");
  const workerSecret = process.env.WORKER_SECRET || "change-me-worker-secret";
  const maxUploadMb = Number(process.env.MAX_UPLOAD_MB || 100);

  fs.mkdirSync(uploadsDir, { recursive: true });
  fs.mkdirSync(artifactsDir, { recursive: true });

  const db = initDatabase(path.join(dataDir, "htapro.sqlite"));
  const app = express();

  app.use(helmet({ crossOriginResourcePolicy: false }));
  app.use(cors());
  app.use(express.json({ limit: "10mb" }));

  const upload = multer({
    dest: uploadsDir,
    limits: { fileSize: maxUploadMb * 1024 * 1024 }
  });

  let lastWorkerSeenAt = 0;

  app.get("/api/health", (_req, res) => {
    const workerConnected = Date.now() - lastWorkerSeenAt < 15000;
    res.json({
      ok: true,
      workerConnected,
      androidSdkAvailable: workerConnected,
      message: workerConnected ? "Android build worker online" : "Waiting for Android build worker"
    });
  });

  // Projects CRUD
  app.get("/api/projects", (_req, res) => {
    const rows = db.prepare("SELECT * FROM projects ORDER BY updatedAt DESC").all();
    res.json(rows.map((r) => JSON.parse(r.configJson)));
  });

  app.post("/api/projects", (req, res) => {
    const cfg = req.body;
    const err = validateProjectConfig(cfg);
    if (err) return res.status(400).json({ error: err });
    const now = Date.now();
    const id = cfg.id || crypto.randomUUID();
    const saved = { ...cfg, id, updatedAt: now };
    db.prepare(`
      INSERT INTO projects (id, appName, packageName, versionName, versionCode, sourceType, configJson, createdAt, updatedAt)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
      ON CONFLICT(id) DO UPDATE SET
        appName=excluded.appName, packageName=excluded.packageName,
        versionName=excluded.versionName, versionCode=excluded.versionCode,
        sourceType=excluded.sourceType, configJson=excluded.configJson, updatedAt=excluded.updatedAt
    `).run(id, saved.appName, saved.packageName, saved.versionName, saved.versionCode, saved.sourceType, JSON.stringify(saved), now, now);
    res.status(201).json(saved);
  });

  app.delete("/api/projects/:id", (req, res) => {
    db.prepare("DELETE FROM projects WHERE id = ?").run(req.params.id);
    res.json({ deleted: true });
  });

  // Create Build Job
  app.post("/api/builds", (req, res) => {
    const { projectId, format = "APK", configJson } = req.body || {};
    let parsedConfig;
    try {
      parsedConfig = typeof configJson === "string" ? JSON.parse(configJson) : configJson;
    } catch {
      return res.status(400).json({ error: "Invalid configJson" });
    }
    const validationErr = validateProjectConfig(parsedConfig);
    if (validationErr) return res.status(400).json({ error: validationErr });

    const jobId = crypto.randomUUID();
    const now = Date.now();
    db.prepare(`
      INSERT INTO builds (id, projectId, format, status, message, configJson, logsJson, createdAt, updatedAt)
      VALUES (?, ?, ?, 'QUEUED', 'Build queued for Android worker', ?, ?, ?, ?)
    `).run(jobId, projectId || parsedConfig.id || jobId, format, JSON.stringify(parsedConfig), JSON.stringify(["[queue] Build job created"]), now, now);

    res.status(201).json({
      jobId,
      status: "QUEUED",
      message: "Build queued for Android worker",
      logs: ["[queue] Build job created"]
    });
  });

  // Secure ZIP bundle upload for a build job
  app.post("/api/builds/:jobId/source", upload.single("bundle"), (req, res) => {
    if (!req.file) return res.status(400).json({ error: "No bundle uploaded" });
    try {
      const inspection = validateZipBufferSecurity(req.file.path);
      db.prepare("UPDATE builds SET sourceArchivePath = ?, updatedAt = ? WHERE id = ?")
        .run(req.file.path, Date.now(), req.params.jobId);
      const job = db.prepare("SELECT * FROM builds WHERE id = ?").get(req.params.jobId);
      if (!job) return res.status(404).json({ error: "Build job not found" });
      res.json({
        jobId: job.id,
        status: job.status,
        message: `Uploaded source (${inspection.entryCount} entries)`,
        logs: JSON.parse(job.logsJson || "[]")
      });
    } catch (err) {
      fs.rmSync(req.file.path, { force: true });
      return res.status(400).json({ error: err.message });
    }
  });

  // Public Build Status + Download Links
  app.get("/api/builds/:jobId", (req, res) => {
    const job = db.prepare("SELECT * FROM builds WHERE id = ?").get(req.params.jobId);
    if (!job) return res.status(404).json({ error: "Build job not found" });
    const baseUrl = `${req.protocol}://${req.get("host")}`;
    res.json({
      jobId: job.id,
      status: job.status,
      message: job.message,
      logs: JSON.parse(job.logsJson || "[]"),
      apkDownloadUrl: job.apkFileName ? `${baseUrl}/api/builds/${job.id}/download/apk` : null,
      aabDownloadUrl: job.aabFileName ? `${baseUrl}/api/builds/${job.id}/download/aab` : null,
      apkFileName: job.apkFileName || null,
      fileSizeBytes: job.fileSizeBytes || 0,
      durationMs: job.durationMs || 0,
      signingFingerprint: job.signingFingerprint || null,
      error: job.error || null
    });
  });

  app.get("/api/builds/:jobId/download/:kind", (req, res) => {
    const job = db.prepare("SELECT * FROM builds WHERE id = ?").get(req.params.jobId);
    if (!job) return res.status(404).json({ error: "Build not found" });
    const fileName = req.params.kind === "aab" ? job.aabFileName : job.apkFileName;
    if (!fileName) return res.status(404).json({ error: "Artifact not available" });
    const fullPath = path.join(artifactsDir, job.id, fileName);
    if (!fs.existsSync(fullPath)) return res.status(404).json({ error: "Artifact missing on disk" });
    res.download(fullPath, fileName);
  });

  // Internal Worker Queue Endpoints
  app.get("/api/internal/jobs/next", (req, res) => {
    if (req.headers["x-worker-secret"] !== workerSecret) return res.status(401).json({ error: "Unauthorized" });
    lastWorkerSeenAt = Date.now();
    const job = db.prepare("SELECT * FROM builds WHERE status = 'QUEUED' ORDER BY createdAt ASC LIMIT 1").get();
    if (!job) return res.status(204).end();
    db.prepare("UPDATE builds SET status = 'BUILDING', updatedAt = ? WHERE id = ?").run(Date.now(), job.id);
    res.json(job);
  });

  app.patch("/api/internal/jobs/:jobId", (req, res) => {
    if (req.headers["x-worker-secret"] !== workerSecret) return res.status(401).json({ error: "Unauthorized" });
    lastWorkerSeenAt = Date.now();
    const { status, message, logs, apkFileName, aabFileName, fileSizeBytes, durationMs, signingFingerprint, error } = req.body || {};
    db.prepare(`
      UPDATE builds SET
        status = COALESCE(?, status),
        message = COALESCE(?, message),
        logsJson = COALESCE(?, logsJson),
        apkFileName = COALESCE(?, apkFileName),
        aabFileName = COALESCE(?, aabFileName),
        fileSizeBytes = COALESCE(?, fileSizeBytes),
        durationMs = COALESCE(?, durationMs),
        signingFingerprint = COALESCE(?, signingFingerprint),
        error = COALESCE(?, error),
        updatedAt = ?
      WHERE id = ?
    `).run(
      status || null,
      message || null,
      logs ? JSON.stringify(logs) : null,
      apkFileName || null,
      aabFileName || null,
      fileSizeBytes ?? null,
      durationMs ?? null,
      signingFingerprint || null,
      error || null,
      Date.now(),
      req.params.jobId
    );
    res.json({ ok: true });
  });

  return app;
}

if (import.meta.url === `file://${process.argv[1]}`) {
  const port = Number(process.env.PORT || 4000);
  const app = createApp();
  app.listen(port, () => console.log(`HTA Pro Backend listening on :${port}`));
}
