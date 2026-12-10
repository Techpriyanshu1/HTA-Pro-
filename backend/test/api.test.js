import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import AdmZip from "adm-zip";
import { validateProjectConfig, validateZipBufferSecurity, isSafePublicUrl } from "../src/security.js";

test("validateProjectConfig accepts valid HTML and Website URL projects", () => {
  assert.equal(validateProjectConfig({
    appName: "Sample App",
    packageName: "com.priyanshu.sampleapp",
    versionCode: 1,
    sourceType: "HTML_CODE"
  }), null);

  assert.equal(validateProjectConfig({
    appName: "Web App",
    packageName: "com.priyanshu.webapp",
    versionCode: 2,
    sourceType: "WEBSITE_URL",
    websiteUrl: "https://example.com"
  }), null);
});

test("isSafePublicUrl blocks localhost and cloud metadata SSRF", () => {
  assert.equal(isSafePublicUrl("https://example.com"), true);
  assert.equal(isSafePublicUrl("http://169.254.169.254/latest/meta-data"), false);
  assert.equal(isSafePublicUrl("http://127.0.0.1:8080"), false);
});

test("validateZipBufferSecurity accepts safe ZIP and blocks path traversal", () => {
  const tmp = fs.mkdtempSync(path.join(os.tmpdir(), "htapro-test-"));
  const safeZipPath = path.join(tmp, "safe.zip");
  const safeZip = new AdmZip();
  safeZip.addFile("index.html", Buffer.from("<h1>Hello</h1>"));
  safeZip.writeZip(safeZipPath);

  const info = validateZipBufferSecurity(safeZipPath);
  assert.equal(info.hasIndex, true);
  assert.equal(info.entryCount, 1);

  const evilZipPath = path.join(tmp, "evil.zip");
  const evilZip = new AdmZip();
  evilZip.addFile("../../etc/passwd", Buffer.from("bad"));
  evilZip.writeZip(evilZipPath);

  assert.throws(() => validateZipBufferSecurity(evilZipPath), /traversal|escapes/i);
  fs.rmSync(tmp, { recursive: true, force: true });
});
