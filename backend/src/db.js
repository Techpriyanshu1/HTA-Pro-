import Database from "better-sqlite3";
import fs from "node:fs";
import path from "node:path";

export function initDatabase(dbPath) {
  fs.mkdirSync(path.dirname(dbPath), { recursive: true });
  const db = new Database(dbPath);
  db.pragma("journal_mode = WAL");

  db.exec(`
    CREATE TABLE IF NOT EXISTS projects (
      id TEXT PRIMARY KEY,
      appName TEXT NOT NULL,
      packageName TEXT NOT NULL,
      versionName TEXT NOT NULL,
      versionCode INTEGER NOT NULL,
      sourceType TEXT NOT NULL,
      configJson TEXT NOT NULL,
      createdAt INTEGER NOT NULL,
      updatedAt INTEGER NOT NULL
    );

    CREATE TABLE IF NOT EXISTS builds (
      id TEXT PRIMARY KEY,
      projectId TEXT NOT NULL,
      format TEXT NOT NULL,
      status TEXT NOT NULL,
      message TEXT DEFAULT '',
      configJson TEXT NOT NULL,
      sourceArchivePath TEXT DEFAULT '',
      apkFileName TEXT DEFAULT '',
      aabFileName TEXT DEFAULT '',
      fileSizeBytes INTEGER DEFAULT 0,
      durationMs INTEGER DEFAULT 0,
      signingFingerprint TEXT DEFAULT '',
      logsJson TEXT DEFAULT '[]',
      error TEXT DEFAULT '',
      createdAt INTEGER NOT NULL,
      updatedAt INTEGER NOT NULL
    );
  `);

  return db;
}
