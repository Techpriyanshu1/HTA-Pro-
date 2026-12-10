export type SourceType = "WEBSITE_URL" | "ZIP_ARCHIVE" | "HTML_FILES" | "HTML_CODE" | "FOLDER_UPLOAD" | "TEMPLATE";

export interface ProjectConfig {
  id: string;
  appName: string;
  packageName: string;
  versionName: string;
  versionCode: number;
  developerName: string;
  description: string;
  sourceType: SourceType;
  websiteUrl: string;
  htmlCode: string;
  cssCode: string;
  jsCode: string;
  splashBgHex: string;
  splashDurationMs: number;
  iconInitials: string;
  iconBgHex: string;
  iconShape: "ROUNDED_SQUARE" | "CIRCLE" | "SQUARE";
  topToolbarEnabled: boolean;
  bottomNavEnabled: boolean;
  sideDrawerEnabled: boolean;
  pullToRefresh: boolean;
  offlineErrorPage: boolean;
  nativeFeatures: Record<string, boolean>;
  signingConfig: { mode: string; keyAlias: string; organization: string; validityYears: number };
  buildFormat: "APK" | "AAB" | "BOTH";
}

export interface BuildJobStatus {
  jobId: string;
  status: string;
  message: string;
  logs: string[];
  apkDownloadUrl?: string | null;
  aabDownloadUrl?: string | null;
  apkFileName?: string | null;
  fileSizeBytes?: number;
  durationMs?: number;
  signingFingerprint?: string | null;
  error?: string | null;
}

export const DEFAULT_PROJECT: ProjectConfig = {
  id: "",
  appName: "My Application",
  packageName: "com.studio.myapplication",
  versionName: "1.0.0",
  versionCode: 1,
  developerName: "AppForge Studio",
  description: "Built with HTA Pro",
  sourceType: "HTML_CODE",
  websiteUrl: "https://example.com",
  htmlCode: "<h1>Hello from HTA Pro</h1>\n<button onclick=\"window.FreeApp?.vibrate(120)\">Vibrate</button>",
  cssCode: "body { font-family: sans-serif; padding: 20px; }",
  jsCode: "console.log('HTA Pro loaded');",
  splashBgHex: "#FF6D00",
  splashDurationMs: 1800,
  iconInitials: "MA",
  iconBgHex: "#FF6D00",
  iconShape: "ROUNDED_SQUARE",
  topToolbarEnabled: false,
  bottomNavEnabled: false,
  sideDrawerEnabled: false,
  pullToRefresh: true,
  offlineErrorPage: true,
  nativeFeatures: {
    vibration: true,
    notifications: true,
    reminders: false,
    camera: false,
    qrScanner: false,
    barcodeScanner: false,
    biometric: false,
    location: false,
    nfc: false,
    fileSaving: true,
    fileSharing: true,
    deviceInfo: true
  },
  signingConfig: { mode: "AUTO_GENERATED", keyAlias: "htapro_release", organization: "AppForge Studio", validityYears: 25 },
  buildFormat: "APK"
};
