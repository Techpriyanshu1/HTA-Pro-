import { execFile } from "node:child_process";
import { promisify } from "node:util";
import fs from "node:fs/promises";
import path from "node:path";
import sharp from "sharp";
import { ensureAppKeystore, signAndVerifyApk, verifySignedAab } from "./signing.js";

const execFileAsync = promisify(execFile);

const TEMPLATE_DIR = process.env.WRAPPER_TEMPLATE_DIR || "/opt/android-wrapper-template";
const BACKEND_URL = process.env.BACKEND_URL || "http://backend:4000";
const WORKER_SECRET = process.env.WORKER_SECRET || "change-me-worker-secret";
const KEYSTORE_DIR = process.env.KEYSTORE_DIR || "/data/keystores";
const BUILD_TIMEOUT_MS = Number(process.env.BUILD_TIMEOUT_MS || 300000);

async function postJobUpdate(jobId, payload) {
  await fetch(`${BACKEND_URL}/api/internal/jobs/${jobId}`, {
    method: "PATCH",
    headers: {
      "Content-Type": "application/json",
      "x-worker-secret": WORKER_SECRET
    },
    body: JSON.stringify(payload)
  });
}

async function generateMipmapIcons(workDir, config) {
  const densities = { mdpi: 48, hdpi: 72, xhdpi: 96, xxhdpi: 144, xxxhdpi: 192 };
  const bg = config.iconBgHex || "#FF6D00";
  const initials = (config.iconInitials || "HT").slice(0, 2).toUpperCase();
  const svg = `<svg width="512" height="512" xmlns="http://www.w3.org/2000/svg">
    <rect width="512" height="512" rx="112" fill="${bg}"/>
    <text x="50%" y="54%" dominant-baseline="middle" text-anchor="middle" fill="#FFFFFF" font-family="sans-serif" font-weight="bold" font-size="210">${initials}</text>
  </svg>`;
  const basePng = await sharp(Buffer.from(svg)).png().toBuffer();

  for (const [density, size] of Object.entries(densities)) {
    const dir = path.join(workDir, `app/src/main/res/mipmap-${density}`);
    await fs.mkdir(dir, { recursive: true });
    await sharp(basePng).resize(size, size).png().toFile(path.join(dir, "ic_launcher.png"));
    await sharp(basePng).resize(size, size).png().toFile(path.join(dir, "ic_launcher_round.png"));
  }
}

async function maybeBuildFrontendDist(assetsDir, log) {
  const pkgPath = path.join(assetsDir, "package.json");
  try {
    const pkgRaw = await fs.readFile(pkgPath, "utf8");
    const pkg = JSON.parse(pkgRaw);
    if (pkg.scripts?.build) {
      log("Detected package.json with build script; running isolated npm build...");
      await execFileAsync("npm", ["ci", "--ignore-scripts"], { cwd: assetsDir, timeout: 120000 });
      await execFileAsync("npm", ["run", "build"], { cwd: assetsDir, timeout: 120000 });
      for (const candidate of ["dist", "build", "out"]) {
        const candDir = path.join(assetsDir, candidate);
        try {
          await fs.access(path.join(candDir, "index.html"));
          return candDir;
        } catch {}
      }
    }
  } catch {}
  return assetsDir;
}

async function processJob(job) {
  const logs = [];
  const log = (line) => {
    const stamped = `[${new Date().toISOString()}] ${line}`;
    logs.push(stamped);
    console.log(stamped);
  };

  const workDir = `/tmp/htapro-build-${job.id}`;
  const startMs = Date.now();

  try {
    await postJobUpdate(job.id, { status: "BUILDING", message: "Preparing Android workspace...", logs });
    await fs.rm(workDir, { recursive: true, force: true });
    await fs.cp(TEMPLATE_DIR, workDir, { recursive: true });

    const config = JSON.parse(job.configJson);
    log(`Configuring ${config.appName} (${config.packageName}) v${config.versionName}`);

    // Populate Gradle placeholders
    const appGradlePath = path.join(workDir, "app/build.gradle");
    let appGradle = await fs.readFile(appGradlePath, "utf8");
    appGradle = appGradle
      .replace("${APP_PACKAGE_NAME}", config.packageName)
      .replace("${APP_VERSION_CODE}", String(config.versionCode || 1))
      .replace("${APP_VERSION_NAME}", config.versionName || "1.0.0");
    await fs.writeFile(appGradlePath, appGradle);

    // Embed runtime app_config.json + web assets
    const assetsDir = path.join(workDir, "app/src/main/assets");
    const wwwDir = path.join(assetsDir, "www");
    await fs.mkdir(wwwDir, { recursive: true });

    const startUrl = config.sourceType === "WEBSITE_URL" ? config.websiteUrl : "file:///android_asset/www/index.html";
    await fs.writeFile(path.join(assetsDir, "app_config.json"), JSON.stringify({ ...config, startUrl }));

    if (job.sourceArchivePath) {
      const AdmZip = (await import("adm-zip")).default;
      const zip = new AdmZip(job.sourceArchivePath);
      const extractDir = `/tmp/htapro-src-${job.id}`;
      await fs.rm(extractDir, { recursive: true, force: true });
      zip.extractAllTo(extractDir, true);
      const builtDir = await maybeBuildFrontendDist(extractDir, log);
      await fs.cp(builtDir, wwwDir, { recursive: true });
      await fs.rm(extractDir, { recursive: true, force: true });
    } else if (config.sourceType !== "WEBSITE_URL") {
      const html = `<!DOCTYPE html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><style>${config.cssCode || ""}</style></head><body>${config.htmlCode || ""}<script>${config.jsCode || ""}</script></body></html>`;
      await fs.writeFile(path.join(wwwDir, "index.html"), html);
    }

    await generateMipmapIcons(workDir, config);
    log("Generated mipmap launcher icons across mdpi..xxxhdpi");

    const keyAlias = config.signingConfig?.keyAlias || "htapro_release";
    const storePass = process.env.DEFAULT_KEYSTORE_PASS || "hta-pro-keystore-secret";
    const keyPass = process.env.DEFAULT_KEY_PASS || storePass;
    const { keystorePath } = await ensureAppKeystore({
      keystoreDir: KEYSTORE_DIR,
      projectId: config.id || job.projectId,
      keyAlias,
      storePass,
      keyPass,
      org: config.signingConfig?.organization || config.developerName,
      country: config.signingConfig?.countryCode || "US",
      validityYears: config.signingConfig?.validityYears || 25
    });
    log(`Signing keystore ready for alias=${keyAlias}`);

    const env = {
      ...process.env,
      KEYSTORE_PATH: keystorePath,
      STORE_PASSWORD: storePass,
      KEY_PASSWORD: keyPass,
      KEY_ALIAS: keyAlias
    };

    const artifactsDir = path.join(process.env.ARTIFACTS_DIR || "/data/artifacts", job.id);
    await fs.mkdir(artifactsDir, { recursive: true });

    let apkFileName = null;
    let aabFileName = null;
    let fileSizeBytes = 0;
    let fingerprint = "";

    if (job.format === "APK" || job.format === "BOTH") {
      log("Running gradle assembleRelease...");
      await postJobUpdate(job.id, { status: "BUILDING", message: "Compiling & packaging APK...", logs });
      await execFileAsync("gradle", ["assembleRelease", "--no-daemon"], { cwd: workDir, env, timeout: BUILD_TIMEOUT_MS });
      const rawApk = path.join(workDir, "app/build/outputs/apk/release/app-release-unsigned.apk");
      const altApk = path.join(workDir, "app/build/outputs/apk/release/app-release.apk");
      const inputApk = await fs.access(rawApk).then(() => rawApk).catch(() => altApk);
      apkFileName = `${config.packageName}-v${config.versionName}.apk`;
      const signedApk = path.join(artifactsDir, apkFileName);
      fingerprint = await signAndVerifyApk({
        unsignedApkPath: inputApk,
        signedApkPath: signedApk,
        keystorePath,
        keyAlias,
        storePass,
        keyPass
      });
      const stat = await fs.stat(signedApk);
      fileSizeBytes = stat.size;
      log(`Signed & verified APK (${fileSizeBytes} bytes)`);
    }

    if (job.format === "AAB" || job.format === "BOTH") {
      log("Running gradle bundleRelease...");
      await postJobUpdate(job.id, { status: "BUILDING", message: "Compiling & signing Android App Bundle (AAB)...", logs });
      await execFileAsync("gradle", ["bundleRelease", "--no-daemon"], { cwd: workDir, env, timeout: BUILD_TIMEOUT_MS });
      const rawAab = path.join(workDir, "app/build/outputs/bundle/release/app-release.aab");
      aabFileName = `${config.packageName}-v${config.versionName}.aab`;
      const destAab = path.join(artifactsDir, aabFileName);
      await fs.copyFile(rawAab, destAab);
      await verifySignedAab(destAab);
      const stat = await fs.stat(destAab);
      if (!fileSizeBytes) fileSizeBytes = stat.size;
      log(`Verified signed AAB (${stat.size} bytes)`);
    }

    await postJobUpdate(job.id, {
      status: "SUCCESS",
      message: "Android build completed and verified",
      logs,
      apkFileName,
      aabFileName,
      fileSizeBytes,
      durationMs: Date.now() - startMs,
      signingFingerprint: fingerprint.slice(0, 220)
    });
  } catch (err) {
    log(`ERROR: ${err.message}`);
    await postJobUpdate(job.id, {
      status: "FAILED",
      message: "Android build failed",
      error: err.message,
      logs,
      durationMs: Date.now() - startMs
    });
  } finally {
    await fs.rm(workDir, { recursive: true, force: true }).catch(() => {});
  }
}

async function pollLoop() {
  console.log("HTA Pro Android Build Worker started. Polling:", BACKEND_URL);
  while (true) {
    try {
      const res = await fetch(`${BACKEND_URL}/api/internal/jobs/next`, {
        headers: { "x-worker-secret": WORKER_SECRET }
      });
      if (res.status === 200) {
        const job = await res.json();
        if (job && job.id) {
          await processJob(job);
          continue;
        }
      }
    } catch (e) {
      console.error("Worker poll error:", e.message);
    }
    await new Promise((r) => setTimeout(r, 2500));
  }
}

pollLoop();
