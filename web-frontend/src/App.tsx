import React, { useEffect, useState } from "react";
import { QRCodeSVG } from "qrcode.react";
import { DEFAULT_PROJECT, ProjectConfig, BuildJobStatus, SourceType } from "./types";

const STEP_NAMES = [
  "App Info", "Content Source", "Display", "Splash Screen",
  "Navigation", "Web Features", "Native Bridge", "App Icon",
  "Signing", "Review", "Build"
];

export function App() {
  const [tab, setTab] = useState<"projects" | "templates" | "builds" | "settings">("projects");
  const [wizardOpen, setWizardOpen] = useState(false);
  const [step, setStep] = useState(1);
  const [project, setProject] = useState<ProjectConfig>(() => ({ ...DEFAULT_PROJECT, id: crypto.randomUUID() }));
  const [projects, setProjects] = useState<ProjectConfig[]>([]);
  const [zipFile, setZipFile] = useState<File | null>(null);
  const [apiBase, setApiBase] = useState(localStorage.getItem("hta_api_base") || "");
  const [buildJob, setBuildJob] = useState<BuildJobStatus | null>(null);
  const [builds, setBuilds] = useState<BuildJobStatus[]>([]);
  const [errorMsg, setErrorMsg] = useState("");

  useEffect(() => {
    fetch(`${apiBase}/api/projects`)
      .then((r) => (r.ok ? r.json() : []))
      .then((data) => Array.isArray(data) && setProjects(data))
      .catch(() => {});
  }, [apiBase]);

  function startSource(sourceType: SourceType) {
    setProject({ ...DEFAULT_PROJECT, id: crypto.randomUUID(), sourceType });
    setZipFile(null);
    setBuildJob(null);
    setErrorMsg("");
    setStep(sourceType === "HTML_CODE" ? 2 : 1);
    setWizardOpen(true);
  }

  async function saveProject() {
    setErrorMsg("");
    const res = await fetch(`${apiBase}/api/projects`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(project)
    });
    if (res.ok) {
      const saved = await res.json();
      setProject(saved);
      setProjects((prev) => [saved, ...prev.filter((p) => p.id !== saved.id)]);
    }
  }

  async function triggerBuild(format: "APK" | "AAB" | "BOTH") {
    setErrorMsg("");
    try {
      const createRes = await fetch(`${apiBase}/api/builds`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ projectId: project.id, format, configJson: project })
      });
      if (!createRes.ok) {
        const err = await createRes.json().catch(() => ({}));
        throw new Error(err.error || `Backend returned HTTP ${createRes.status}`);
      }
      let current: BuildJobStatus = await createRes.json();
      setBuildJob(current);

      if (zipFile) {
        const fd = new FormData();
        fd.append("bundle", zipFile);
        const upRes = await fetch(`${apiBase}/api/builds/${current.jobId}/source`, { method: "POST", body: fd });
        if (!upRes.ok) throw new Error("Failed to upload ZIP archive");
        current = await upRes.json();
        setBuildJob(current);
      }

      const timer = setInterval(async () => {
        const pollRes = await fetch(`${apiBase}/api/builds/${current.jobId}`);
        if (!pollRes.ok) return;
        const latest: BuildJobStatus = await pollRes.json();
        setBuildJob(latest);
        if (latest.status === "SUCCESS" || latest.status === "FAILED") {
          clearInterval(timer);
          setBuilds((prev) => [latest, ...prev.filter((b) => b.jobId !== latest.jobId)]);
        }
      }, 2000);
    } catch (e: unknown) {
      setErrorMsg(e instanceof Error ? e.message : "Build server unavailable");
    }
  }

  return (
    <div className="shell">
      <header className="topbar">
        <div className="brand">
          <div className="brand-badge">HT</div>
          <div>
            <strong>HTA Pro</strong>
            <div style={{ fontSize: 12, color: "var(--slate)" }}>AppForge Studio</div>
          </div>
        </div>
        <button className="btn btn-primary" onClick={() => startSource("HTML_CODE")}>+ New Project</button>
      </header>

      {wizardOpen ? (
        <div className="card">
          <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", marginBottom: 12 }}>
            <strong>Step {step}/11 — {STEP_NAMES[step - 1]}</strong>
            <button className="btn btn-outline" onClick={() => setWizardOpen(false)}>Dashboard</button>
          </div>

          {step === 1 && (
            <>
              <label>Application Name</label>
              <input className="field" value={project.appName} onChange={(e) => setProject({ ...project, appName: e.target.value })} />
              <label>Package Name</label>
              <input className="field mono" value={project.packageName} onChange={(e) => setProject({ ...project, packageName: e.target.value })} />
              <label>Version Name</label>
              <input className="field" value={project.versionName} onChange={(e) => setProject({ ...project, versionName: e.target.value })} />
              <label>Version Code</label>
              <input className="field" type="number" value={project.versionCode} onChange={(e) => setProject({ ...project, versionCode: Number(e.target.value) || 1 })} />
            </>
          )}

          {step === 2 && (
            <>
              {project.sourceType === "WEBSITE_URL" && (
                <>
                  <label>Website URL</label>
                  <input className="field" value={project.websiteUrl} onChange={(e) => setProject({ ...project, websiteUrl: e.target.value })} />
                </>
              )}
              {project.sourceType === "ZIP_ARCHIVE" && (
                <>
                  <label>Upload ZIP Project (HTML, React, Vue or Vite dist)</label>
                  <input className="field" type="file" accept=".zip" onChange={(e) => setZipFile(e.target.files?.[0] || null)} />
                </>
              )}
              {(project.sourceType === "HTML_CODE" || project.sourceType === "TEMPLATE") && (
                <>
                  <label>HTML</label>
                  <textarea className="field mono" rows={6} value={project.htmlCode} onChange={(e) => setProject({ ...project, htmlCode: e.target.value })} />
                  <label>CSS</label>
                  <textarea className="field mono" rows={4} value={project.cssCode} onChange={(e) => setProject({ ...project, cssCode: e.target.value })} />
                  <label>JavaScript</label>
                  <textarea className="field mono" rows={4} value={project.jsCode} onChange={(e) => setProject({ ...project, jsCode: e.target.value })} />
                </>
              )}
            </>
          )}

          {step >= 3 && step <= 10 && (
            <div>
              <p style={{ color: "var(--slate)" }}>Configure {STEP_NAMES[step - 1]} for <strong>{project.appName}</strong> ({project.packageName}).</p>
              {step === 4 && (
                <>
                  <label>Splash Background Color</label>
                  <input className="field" type="color" value={project.splashBgHex} onChange={(e) => setProject({ ...project, splashBgHex: e.target.value })} />
                </>
              )}
              {step === 7 && (
                <div className="logs">
                  {`window.FreeApp.vibrate(120);\nwindow.FreeApp.share(JSON.stringify({title:"${project.appName}", text:"Hello"}));\nwindow.FreeApp.getDeviceInfo();`}
                </div>
              )}
              {step === 8 && (
                <div style={{ display: "flex", alignItems: "center", gap: 16 }}>
                  <div style={{ width: 64, height: 64, borderRadius: 16, background: project.iconBgHex, color: "#fff", display: "grid", placeItems: "center", fontWeight: 800, fontSize: 22 }}>
                    {project.iconInitials}
                  </div>
                  <input type="color" value={project.iconBgHex} onChange={(e) => setProject({ ...project, iconBgHex: e.target.value })} />
                </div>
              )}
            </div>
          )}

          {step === 11 && (
            <div>
              <div style={{ display: "flex", gap: 10, marginBottom: 12 }}>
                <button className="btn btn-primary" onClick={() => triggerBuild("APK")}>BUILD APK</button>
                <button className="btn btn-outline" onClick={() => triggerBuild("AAB")}>BUILD AAB</button>
                <button className="btn btn-outline" onClick={() => triggerBuild("BOTH")}>BUILD BOTH</button>
              </div>
              {errorMsg && <div className="card" style={{ borderColor: "#dc2626", color: "#dc2626" }}>{errorMsg}</div>}
              {buildJob && (
                <div className="card">
                  <span className="pill pill-green">{buildJob.status}</span>
                  <p>{buildJob.message}</p>
                  <div className="logs">{(buildJob.logs || []).join("\n")}</div>
                  {buildJob.apkDownloadUrl && (
                    <div style={{ marginTop: 14, display: "flex", gap: 16, alignItems: "center", flexWrap: "wrap" }}>
                      <a className="btn btn-primary" href={buildJob.apkDownloadUrl}>Download Signed APK</a>
                      {buildJob.aabDownloadUrl && <a className="btn btn-outline" href={buildJob.aabDownloadUrl}>Download AAB</a>}
                      <QRCodeSVG value={buildJob.apkDownloadUrl} size={110} />
                    </div>
                  )}
                </div>
              )}
            </div>
          )}

          <div style={{ display: "flex", justifyContent: "space-between", marginTop: 16 }}>
            <button className="btn btn-outline" onClick={() => (step > 1 ? setStep(step - 1) : setWizardOpen(false))}>Back</button>
            <div style={{ display: "flex", gap: 8 }}>
              <button className="btn btn-outline" onClick={saveProject}>Save</button>
              {step < 11 && <button className="btn btn-primary" onClick={() => setStep(step + 1)}>Continue</button>}
            </div>
          </div>
        </div>
      ) : (
        <>
          {tab === "projects" && (
            <>
              <div className="card">
                <span className="pill pill-orange">Quick Build Ready</span>
                <h2 style={{ margin: "8px 0 4px" }}>Convert Websites & HTML into Signed Android APKs</h2>
                <p style={{ color: "var(--slate)", marginTop: 0 }}>Real Gradle + Android SDK worker pipeline with custom splash, icon studio, and window.FreeApp bridge.</p>
                <button className="btn btn-primary" onClick={() => startSource("HTML_CODE")}>Quick Build</button>
              </div>
              <div className="grid-cards" style={{ marginBottom: 18 }}>
                {(["WEBSITE_URL", "ZIP_ARCHIVE", "HTML_FILES", "HTML_CODE", "FOLDER_UPLOAD", "TEMPLATE"] as SourceType[]).map((s) => (
                  <button key={s} className="source-card" onClick={() => startSource(s)}>
                    <strong>{s.replace("_", " ")}</strong>
                    <div style={{ fontSize: 12, color: "var(--slate)", marginTop: 4 }}>Create Android app</div>
                  </button>
                ))}
              </div>
              <h3>Recent Projects ({projects.length})</h3>
              {projects.map((p) => (
                <div key={p.id} className="card" style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
                  <div>
                    <strong>{p.appName}</strong>
                    <div className="mono" style={{ fontSize: 12, color: "var(--slate)" }}>{p.packageName}</div>
                  </div>
                  <button className="btn btn-outline" onClick={() => { setProject(p); setStep(11); setWizardOpen(true); }}>Build</button>
                </div>
              ))}
            </>
          )}

          {tab === "builds" && (
            <div className="card">
              <h3>Build History ({builds.length})</h3>
              {builds.map((b) => (
                <div key={b.jobId} className="card">
                  <strong>{b.apkFileName || b.jobId}</strong> — <span className="pill pill-green">{b.status}</span>
                </div>
              ))}
            </div>
          )}

          {tab === "templates" && (
            <div className="card">
              <h3>Starter Templates</h3>
              <button className="btn btn-primary" onClick={() => startSource("TEMPLATE")}>Launch SaaS Portal Template</button>
            </div>
          )}

          {tab === "settings" && (
            <div className="card">
              <h3>Backend API Endpoint</h3>
              <input
                className="field"
                placeholder="https://build.yourdomain.com"
                value={apiBase}
                onChange={(e) => {
                  setApiBase(e.target.value);
                  localStorage.setItem("hta_api_base", e.target.value);
                }}
              />
            </div>
          )}
        </>
      )}

      <nav className="bottom-nav">
        <button className={`nav-item ${tab === "projects" ? "active" : ""}`} onClick={() => { setWizardOpen(false); setTab("projects"); }}>Projects</button>
        <button className={`nav-item ${tab === "templates" ? "active" : ""}`} onClick={() => { setWizardOpen(false); setTab("templates"); }}>Templates</button>
        <button className={`nav-item ${tab === "builds" ? "active" : ""}`} onClick={() => { setWizardOpen(false); setTab("builds"); }}>Builds</button>
        <button className={`nav-item ${tab === "settings" ? "active" : ""}`} onClick={() => { setWizardOpen(false); setTab("settings"); }}>Settings</button>
      </nav>
    </div>
  );
}
