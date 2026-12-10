import { execFile } from "node:child_process";
import { promisify } from "node:util";
import fs from "node:fs/promises";
import path from "node:path";

const execFileAsync = promisify(execFile);

export async function ensureAppKeystore({ keystoreDir, projectId, keyAlias, storePass, keyPass, org, country, validityYears }) {
  await fs.mkdir(keystoreDir, { recursive: true });
  const keystorePath = path.join(keystoreDir, `${projectId}.jks`);
  try {
    await fs.access(keystorePath);
    return { keystorePath, created: false };
  } catch {
    const dname = `CN=${org || "AppForge Studio"}, O=${org || "AppForge Studio"}, C=${country || "US"}`;
    await execFileAsync("keytool", [
      "-genkeypair", "-v",
      "-keystore", keystorePath,
      "-alias", keyAlias,
      "-keyalg", "RSA",
      "-keysize", "2048",
      "-validity", String((validityYears || 25) * 365),
      "-storepass", storePass,
      "-keypass", keyPass,
      "-dname", dname
    ]);
    return { keystorePath, created: true };
  }
}

export async function signAndVerifyApk({ unsignedApkPath, signedApkPath, keystorePath, keyAlias, storePass, keyPass }) {
  await execFileAsync("apksigner", [
    "sign",
    "--ks", keystorePath,
    "--ks-key-alias", keyAlias,
    "--ks-pass", `pass:${storePass}`,
    "--key-pass", `pass:${keyPass}`,
    "--out", signedApkPath,
    unsignedApkPath
  ]);
  const { stdout } = await execFileAsync("apksigner", ["verify", "--print-certs", signedApkPath]);
  return stdout.trim();
}

export async function verifySignedAab(aabPath) {
  const { stdout } = await execFileAsync("jarsigner", ["-verify", "-verbose", "-certs", aabPath]);
  return stdout.trim();
}
