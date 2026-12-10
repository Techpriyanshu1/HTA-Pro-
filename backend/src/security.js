import AdmZip from "adm-zip";
import path from "node:path";

const PKG_REGEX = /^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$/;
const BLOCKED_HOSTS = new Set(["localhost", "127.0.0.1", "::1", "169.254.169.254", "metadata.google.internal"]);

export function validateProjectConfig(config) {
  if (!config || typeof config !== "object") return "Invalid configuration payload.";
  if (!config.appName || String(config.appName).trim().length < 1) return "Application name is required.";
  if (!PKG_REGEX.test(String(config.packageName || ""))) return "Invalid Android package name.";
  const code = Number(config.versionCode);
  if (!Number.isInteger(code) || code < 1) return "Version code must be a positive integer.";
  if (config.sourceType === "WEBSITE_URL" && !isSafePublicUrl(config.websiteUrl)) {
    return "Website URL must be a valid public http:// or https:// address.";
  }
  return null;
}

export function isSafePublicUrl(rawUrl) {
  try {
    const parsed = new URL(String(rawUrl || ""));
    if (parsed.protocol !== "http:" && parsed.protocol !== "https:") return false;
    const host = parsed.hostname.toLowerCase();
    if (BLOCKED_HOSTS.has(host)) return false;
    if (/^(10\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)/.test(host)) return false;
    return true;
  } catch {
    return false;
  }
}

export function validateZipBufferSecurity(zipPath, maxUncompressedBytes = 150 * 1024 * 1024) {
  const zip = new AdmZip(zipPath);
  const entries = zip.getEntries();
  let totalSize = 0;
  let hasIndex = false;

  for (const entry of entries) {
    const normalized = entry.entryName.replace(/\\/g, "/");
    if (normalized.startsWith("/") || normalized.includes("..")) {
      throw new Error(`Unsafe ZIP path traversal entry detected: ${normalized}`);
    }
    const resolved = path.posix.normalize(normalized);
    if (resolved.startsWith("..")) {
      throw new Error(`Path escapes extraction root: ${normalized}`);
    }
    totalSize += entry.header.size || 0;
    if (totalSize > maxUncompressedBytes) {
      throw new Error("Uncompressed ZIP size exceeds configured limit.");
    }
    if (normalized.toLowerCase().endsWith("index.html")) hasIndex = true;
  }

  return { entryCount: entries.length, hasIndex, totalSize };
}
