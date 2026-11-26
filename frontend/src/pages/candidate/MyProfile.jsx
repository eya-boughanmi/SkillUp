import { useRef, useState } from "react";
import { motion, AnimatePresence } from "framer-motion";
import { Briefcase, GraduationCap, Languages, Plus, Pencil, Trash2, Upload, FileText, Star, RefreshCw, Eye, Save } from "lucide-react";
import { api, openPdf } from "../../services/api";
import { useAuth } from "../../context/AuthContext";
import {
  Page, PageHeader, Card, Loader, ErrorState, EmptyState, Button, Modal, Field, TagInput, Tabs, ScoreRing, ProgressBar,
  Badge, Alert, formatDate, label, useAsync, useAction,
} from "../../components/ui";
import "./candidate.css";
import { linkedinError, nameError, normalizePhone, phoneError, sanitizePhoneInput, withTunisianPrefix, PHONE_HINT } from "../../utils/validation";

const EDU_LEVELS = ["HIGH_SCHOOL", "ASSOCIATE", "BACHELOR", "MASTER", "ENGINEERING", "DOCTORATE", "OTHER"];
const LANG_LEVELS = ["BASIC", "CONVERSATIONAL", "PROFESSIONAL", "FLUENT", "NATIVE"];

function MyProfile() {
  const [tab, setTab] = useState("profile");
  const profile = useAsync(() => api.get("/api/candidate/profile"));
  if (profile.loading) return <Loader text="Loading your profile..." />;
  if (profile.error) return <Page><ErrorState error={profile.error} onRetry={profile.reload} /></Page>;
  return (
    <Page>
      <PageHeader eyebrow="Your story" title="My profile & CV" subtitle="Recruiters see this profile when you apply. The ATS uses it together with your CV." />
      <Tabs value={tab} onChange={setTab} tabs={[
        { value: "profile", label: "Personal info & skills" }, { value: "career", label: "Experience & education" }, { value: "cv", label: "CV & ATS analysis" },
      ]} />
      {tab === "profile" && <PersonalInfo profile={profile.data} onSaved={profile.setData} />}
      {tab === "career" && <Career profile={profile.data} reload={profile.reload} />}
      {tab === "cv" && <CvManager />}
    </Page>
  );
}

// ------------------------------------------------------------------ infos personnelles + compétences

function PersonalInfo({ profile, onSaved }) {
  const { updateUser } = useAuth();
  const [form, setForm] = useState({
    fullName: profile.fullName || "", phone: withTunisianPrefix(profile.phone), address: profile.address || "", city: profile.city || "",
    country: profile.country || "", headline: profile.headline || "", summary: profile.summary || "",
    educationLevel: profile.educationLevel || "OTHER", fieldOfStudy: profile.fieldOfStudy || "", university: profile.university || "",
    experienceLevel: profile.experienceLevel || "", yearsOfExperience: profile.yearsOfExperience ?? "", linkedinUrl: profile.linkedinUrl || "",
  });
  const [skills, setSkills] = useState(profile.skills);
  const [fields, setFields] = useState({});
  const dictionary = useAsync(() => api.get("/api/public/skills"));
  const [run, busy] = useAction();
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  const save = async (e) => {
    e.preventDefault();
    const clientErrors = Object.fromEntries(Object.entries({
      fullName: nameError(form.fullName), phone: phoneError(form.phone), linkedinUrl: linkedinError(form.linkedinUrl),
    }).filter(([, v]) => v));
    setFields(clientErrors);
    if (Object.keys(clientErrors).length) return;
    try {
      const body = { ...form, phone: normalizePhone(form.phone), yearsOfExperience: form.yearsOfExperience === "" ? null : Number(form.yearsOfExperience) };
      const r = await run(async () => {
        try { return await api.put("/api/candidate/profile", body); } catch (err) { setFields(err.fields || {}); throw err; }
      }, "Profile saved");
      if (r) { onSaved(r); updateUser({ fullName: r.fullName }); }
    } catch { /* toast déjà affiché */ }
  };

  const saveSkills = async () => {
    const r = await run(() => api.put("/api/candidate/profile/skills", { skills }), "Skills updated");
    if (r) { setSkills(r); onSaved((p) => ({ ...p, skills: r })); }
  };

  return (
    <div className="sk-grid sk-grid-main">
      <Card title="Personal information">
        <form className="sk-form-grid" onSubmit={save}>
          <Field label="Full name" error={fields.fullName}><input className="sk-input" value={form.fullName} onChange={set("fullName")} required /></Field>
          <Field label="Email" hint="Contact support to change your login email."><input className="sk-input" value={profile.email} disabled /></Field>
          <Field label="Professional headline" full error={fields.headline}><input className="sk-input" maxLength={150} placeholder="e.g. Junior Full Stack Developer" value={form.headline} onChange={set("headline")} /></Field>
          <Field label="Summary" full><textarea className="sk-textarea" maxLength={5000} placeholder="A few lines about you, your goals and what you love building." value={form.summary} onChange={set("summary")} /></Field>
          <Field label="Phone" error={fields.phone} hint={PHONE_HINT}><input className="sk-input" type="tel" inputMode="tel" placeholder="+216 XX XXX XXX" value={form.phone}
            onChange={(e) => setForm({ ...form, phone: sanitizePhoneInput(e.target.value) })} required /></Field>
          <Field label="LinkedIn URL" error={fields.linkedinUrl}><input className="sk-input" placeholder="https://linkedin.com/in/..." value={form.linkedinUrl} onChange={set("linkedinUrl")} /></Field>
          <Field label="City"><input className="sk-input" value={form.city} onChange={set("city")} /></Field>
          <Field label="Country"><input className="sk-input" value={form.country} onChange={set("country")} /></Field>
          <Field label="Address" full><input className="sk-input" value={form.address} onChange={set("address")} /></Field>
          <Field label="Education level"><select className="sk-select" value={form.educationLevel} onChange={set("educationLevel")}>{EDU_LEVELS.map((l) => <option key={l} value={l}>{label(l)}</option>)}</select></Field>
          <Field label="Field of study" error={fields.fieldOfStudy}><input className="sk-input" value={form.fieldOfStudy} onChange={set("fieldOfStudy")} required /></Field>
          <Field label="University / institution" error={fields.university}><input className="sk-input" value={form.university} onChange={set("university")} required /></Field>
          <Field label="Experience level"><select className="sk-select" value={form.experienceLevel} onChange={set("experienceLevel")}>
            <option value="">Not specified</option>{["JUNIOR", "MID", "SENIOR", "LEAD"].map((l) => <option key={l} value={l}>{label(l)}</option>)}</select></Field>
          <Field label="Years of experience" error={fields.yearsOfExperience}><input className="sk-input" type="number" min="0" max="60" value={form.yearsOfExperience} onChange={set("yearsOfExperience")} /></Field>
          <div className="full sk-row" style={{ justifyContent: "flex-end" }}><Button type="submit" icon={Save} loading={busy}>Save profile</Button></div>
        </form>
      </Card>
      <div className="sk-stack">
        <Card title="Skills" subtitle="Declared skills count 75% in the ATS; skills also found in your CV count 100%.">
          <TagInput value={skills} onChange={setSkills} suggestions={(dictionary.data || []).map((s) => s.name)} placeholder="Add a skill and press Enter" />
          <div className="sk-row" style={{ justifyContent: "flex-end", marginTop: 14 }}><Button size="sm" onClick={saveSkills} loading={busy}>Save skills</Button></div>
        </Card>
        <LanguagesCard profile={profile} onSaved={onSaved} />
      </div>
    </div>
  );
}

function LanguagesCard({ profile, onSaved }) {
  const [form, setForm] = useState({ name: "", level: "PROFESSIONAL" });
  const [run, busy] = useAction();
  const add = async (e) => {
    e.preventDefault();
    const r = await run(() => api.post("/api/candidate/profile/languages", form), "Language added");
    if (r) { onSaved((p) => ({ ...p, languages: [...p.languages, r] })); setForm({ name: "", level: "PROFESSIONAL" }); }
  };
  const remove = async (id) => {
    const ok = await run(() => api.del(`/api/candidate/profile/languages/${id}`).then(() => true), "Language removed");
    if (ok) onSaved((p) => ({ ...p, languages: p.languages.filter((l) => l.id !== id) }));
  };
  return (
    <Card title="Languages">
      {profile.languages.map((l) => (
        <div key={l.id} className="sk-list-item">
          <Languages size={18} color="#8065DF" /><div style={{ flex: 1 }}><b>{l.name}</b> <span className="sk-muted sk-small">· {label(l.level)}</span></div>
          <button className="sk-btn ghost icon sm" aria-label={`Remove ${l.name}`} onClick={() => remove(l.id)}><Trash2 size={15} /></button>
        </div>
      ))}
      <form className="sk-row" style={{ marginTop: 12 }} onSubmit={add}>
        <input className="sk-input" style={{ flex: 1, minWidth: 120 }} placeholder="Language" value={form.name} maxLength={60} pattern="[A-Za-zÀ-ÿ' ()-]+" title="Letters only"
          onChange={(e) => setForm({ ...form, name: e.target.value })} required />
        <select className="sk-select" style={{ width: 160 }} value={form.level} onChange={(e) => setForm({ ...form, level: e.target.value })}>{LANG_LEVELS.map((l) => <option key={l} value={l}>{label(l)}</option>)}</select>
        <Button size="sm" icon={Plus} loading={busy} type="submit">Add</Button>
      </form>
    </Card>
  );
}

// ------------------------------------------------------------------ expériences & formations

function Career({ profile, reload }) {
  const [modal, setModal] = useState(null); // {type, item}
  const [run] = useAction();
  const remove = async (type, id) => {
    if (!window.confirm("Delete this entry?")) return;
    const ok = await run(() => api.del(`/api/candidate/profile/${type}/${id}`).then(() => true), "Entry deleted");
    if (ok) reload();
  };
  const period = (s, e, cur) => `${formatDate(s)} – ${cur ? "Present" : e ? formatDate(e) : "—"}`;
  return (
    <div className="sk-grid sk-grid-2">
      <Card title="Professional experience" action={<Button size="sm" icon={Plus} onClick={() => setModal({ type: "experiences" })}>Add</Button>}>
        {profile.experiences.length === 0 ? <EmptyState icon={Briefcase} title="No experience yet" text="Internships, freelance missions and part-time jobs count too!" /> :
          <div className="section-list">{profile.experiences.map((x) => (
            <div key={x.id} className="section-item">
              <div className="dot"><Briefcase size={17} /></div>
              <div style={{ flex: 1 }}><b>{x.jobTitle}</b><div className="sk-muted sk-small">{x.companyName}{x.location ? ` · ${x.location}` : ""}</div>
                <div className="sk-small" style={{ color: "#8065DF" }}>{period(x.startDate, x.endDate, x.current)}</div>
                {x.description && <p className="sk-small" style={{ margin: "6px 0 0", color: "#4F4A6B", whiteSpace: "pre-line" }}>{x.description}</p>}</div>
              <button className="sk-btn ghost icon sm" aria-label="Edit" onClick={() => setModal({ type: "experiences", item: x })}><Pencil size={15} /></button>
              <button className="sk-btn ghost icon sm" aria-label="Delete" onClick={() => remove("experiences", x.id)}><Trash2 size={15} /></button>
            </div>))}</div>}
      </Card>
      <Card title="Education" action={<Button size="sm" icon={Plus} onClick={() => setModal({ type: "educations" })}>Add</Button>}>
        {profile.educations.length === 0 ? <EmptyState icon={GraduationCap} title="No education yet" text="Add your degrees and certifications." /> :
          <div className="section-list">{profile.educations.map((x) => (
            <div key={x.id} className="section-item">
              <div className="dot" style={{ background: "#FFF1E9", color: "#C77D65" }}><GraduationCap size={17} /></div>
              <div style={{ flex: 1 }}><b>{x.degree}</b><div className="sk-muted sk-small">{x.institution}{x.fieldOfStudy ? ` · ${x.fieldOfStudy}` : ""}</div>
                {(x.startDate || x.endDate) && <div className="sk-small" style={{ color: "#C77D65" }}>{period(x.startDate, x.endDate, false)}</div>}</div>
              <button className="sk-btn ghost icon sm" aria-label="Edit" onClick={() => setModal({ type: "educations", item: x })}><Pencil size={15} /></button>
              <button className="sk-btn ghost icon sm" aria-label="Delete" onClick={() => remove("educations", x.id)}><Trash2 size={15} /></button>
            </div>))}</div>}
      </Card>
      <CareerModal modal={modal} onClose={() => setModal(null)} onSaved={() => { setModal(null); reload(); }} />
    </div>
  );
}

function CareerModal({ modal, onClose, onSaved }) {
  const isExp = modal?.type === "experiences";
  const item = modal?.item;
  const [form, setForm] = useState({});
  const [run, busy] = useAction();
  const [lastKey, setLastKey] = useState(null);
  const key = modal ? `${modal.type}-${item?.id || "new"}` : null;
  if (key !== lastKey) {
    setLastKey(key);
    setForm(item ? { ...item } : isExp ? { jobTitle: "", companyName: "", location: "", startDate: "", endDate: "", current: false, description: "" }
      : { degree: "", institution: "", fieldOfStudy: "", startDate: "", endDate: "", description: "" });
  }
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.type === "checkbox" ? e.target.checked : e.target.value });
  const submit = async (e) => {
    e.preventDefault();
    const today = new Date().toISOString().slice(0, 10);
    if (isExp && !form.current && !form.endDate) return run(() => Promise.reject(new Error("Add the end date, or tick \"I currently work here\".")));
    if (form.startDate && form.endDate && form.endDate < form.startDate) return run(() => Promise.reject(new Error("The end date must be after the start date.")));
    if (isExp && !form.current && form.endDate > today) return run(() => Promise.reject(new Error("The end date cannot be in the future: tick \"I currently work here\".")));
    const body = { ...form, startDate: form.startDate || null, endDate: form.current ? null : form.endDate || null };
    const path = `/api/candidate/profile/${modal.type}${item ? `/${item.id}` : ""}`;
    const r = await run(() => (item ? api.put(path, body) : api.post(path, body)), "Saved");
    if (r) onSaved();
  };
  return (
    <Modal open={!!modal} onClose={onClose} title={`${item ? "Edit" : "Add"} ${isExp ? "experience" : "education"}`}>
      <form className="sk-form-grid" onSubmit={submit}>
        {isExp ? <>
          <Field label="Job title"><input className="sk-input" value={form.jobTitle || ""} onChange={set("jobTitle")} required /></Field>
          <Field label="Company"><input className="sk-input" value={form.companyName || ""} onChange={set("companyName")} required /></Field>
          <Field label="Location" full><input className="sk-input" value={form.location || ""} onChange={set("location")} /></Field>
        </> : <>
          <Field label="Degree"><input className="sk-input" value={form.degree || ""} onChange={set("degree")} required /></Field>
          <Field label="Institution"><input className="sk-input" value={form.institution || ""} onChange={set("institution")} required /></Field>
          <Field label="Field of study" full><input className="sk-input" value={form.fieldOfStudy || ""} onChange={set("fieldOfStudy")} /></Field>
        </>}
        <Field label="Start date"><input className="sk-input" type="date" value={form.startDate || ""} onChange={set("startDate")} required={isExp}
          max={isExp ? new Date().toISOString().slice(0, 10) : undefined} /></Field>
        <Field label="End date"><input className="sk-input" type="date" value={form.endDate || ""} onChange={set("endDate")} disabled={form.current}
          required={isExp && !form.current} min={form.startDate || undefined} max={isExp ? new Date().toISOString().slice(0, 10) : undefined} /></Field>
        {isExp && <label className="sk-check full"><input type="checkbox" checked={!!form.current} onChange={set("current")} />I currently work here</label>}
        <Field label="Description" full><textarea className="sk-textarea" value={form.description || ""} onChange={set("description")} /></Field>
        <div className="full sk-row" style={{ justifyContent: "flex-end" }}>
          <Button type="button" variant="ghost" onClick={onClose}>Cancel</Button><Button type="submit" loading={busy}>Save</Button>
        </div>
      </form>
    </Modal>
  );
}

// ------------------------------------------------------------------ CV & ATS

function CvManager() {
  const { data, error, loading, reload } = useAsync(() => api.get("/api/candidate/cvs"));
  const [run, busy] = useAction();
  const [drag, setDrag] = useState(false);
  const [scanning, setScanning] = useState(false);
  const [replaceId, setReplaceId] = useState(null);
  const [selected, setSelected] = useState(null);
  const input = useRef(null);

  const upload = async (file) => {
    if (!file) return;
    if (file.type !== "application/pdf" && !file.name.toLowerCase().endsWith(".pdf")) return run(() => Promise.reject(new Error("Please choose a PDF file.")));
    if (file.size > 5 * 1024 * 1024) return run(() => Promise.reject(new Error("The file must not exceed 5 MB.")));
    const form = new FormData();
    form.append("file", file);
    if (replaceId) form.append("replaceId", replaceId);
    setScanning(true);
    const started = Date.now();
    const r = await run(() => api.upload("/api/candidate/cvs", form), replaceId ? "CV replaced and analysed" : "CV uploaded and analysed");
    await new Promise((res) => setTimeout(res, Math.max(0, 1600 - (Date.now() - started)))); // laisse l'animation se terminer
    setScanning(false);
    setReplaceId(null);
    if (r) { await reload(); setSelected(r.id); }
  };

  const action = async (fn, msg) => { const r = await run(fn, msg); if (r !== undefined) reload(); };

  if (loading) return <Loader />;
  if (error) return <ErrorState error={error} onRetry={reload} />;
  const current = data.find((c) => c.id === selected) || data.find((c) => c.primary) || data[0];

  return (
    <div className="sk-grid sk-grid-main">
      <div className="sk-stack">
        <Card title="My CVs" subtitle="PDF only, 5 MB max. Up to 5 CVs; CVs used in applications are archived, never lost.">
          <input ref={input} type="file" accept="application/pdf,.pdf" hidden onChange={(e) => { upload(e.target.files[0]); e.target.value = ""; }} />
          <AnimatePresence mode="wait">
            {scanning ? (
              <motion.div key="scan" className="ats-scan" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }}>
                <motion.div className="beam" animate={{ top: ["-20%", "100%"] }} transition={{ duration: 1.1, repeat: Infinity, ease: "easeInOut" }} />
                <span>🔎 Extracting text, detecting skills & experience...</span>
              </motion.div>
            ) : (
              <motion.div key="drop" className={`dropzone ${drag ? "drag" : ""}`} initial={{ opacity: 0 }} animate={{ opacity: 1 }}
                onClick={() => input.current.click()} onDragOver={(e) => { e.preventDefault(); setDrag(true); }}
                onDragLeave={() => setDrag(false)} onDrop={(e) => { e.preventDefault(); setDrag(false); upload(e.dataTransfer.files[0]); }}
                role="button" tabIndex={0} onKeyDown={(e) => e.key === "Enter" && input.current.click()}>
                <Upload size={26} color="#8065DF" />
                <div className="sk-strong" style={{ marginTop: 8 }}>{replaceId ? "Drop the new version of your CV" : "Drop your CV here or click to browse"}</div>
                <div className="sk-muted sk-small">Text-based PDFs give the best ATS results.</div>
                {replaceId && <Button size="sm" variant="ghost" onClick={(e) => { e.stopPropagation(); setReplaceId(null); }}>Cancel replacement</Button>}
              </motion.div>
            )}
          </AnimatePresence>
          <div className="sk-stack" style={{ gap: 10, marginTop: 16 }}>
            {data.length === 0 && <EmptyState icon={FileText} title="No CV yet" text="Upload your CV to unlock the ATS analysis." />}
            {data.map((cv) => (
              <div key={cv.id} className={`cv-item ${cv.primary ? "primary" : ""}`}>
                <ScoreRing score={cv.analysis?.atsScore} size={58} stroke={6} caption="ATS" />
                <div style={{ flex: 1, minWidth: 160 }}>
                  <b>{cv.originalFilename}</b> {cv.primary && <Badge tone="violet">Primary</Badge>}
                  <div className="sk-muted sk-small">{(cv.fileSizeBytes / 1024).toFixed(0)} KB · uploaded {formatDate(cv.createdAt)}</div>
                </div>
                <div className="sk-row" style={{ gap: 4 }}>
                  <Button size="sm" variant={current?.id === cv.id ? "soft" : "ghost"} onClick={() => setSelected(cv.id)}>Report</Button>
                  <button className="sk-btn ghost icon sm" title="Open PDF" aria-label="Open PDF" onClick={() => run(() => openPdf(`/api/candidate/cvs/${cv.id}/file`))}><Eye size={15} /></button>
                  {!cv.primary && <button className="sk-btn ghost icon sm" title="Set as primary" aria-label="Set as primary" onClick={() => action(() => api.put(`/api/candidate/cvs/${cv.id}/primary`), "Primary CV updated")}><Star size={15} /></button>}
                  <button className="sk-btn ghost icon sm" title="Replace" aria-label="Replace" onClick={() => { setReplaceId(cv.id); input.current.click(); }}><RefreshCw size={15} /></button>
                  <button className="sk-btn ghost icon sm" title="Delete" aria-label="Delete" disabled={busy}
                    onClick={() => window.confirm("Delete this CV?") && action(() => api.del(`/api/candidate/cvs/${cv.id}`).then(() => true), "CV deleted")}><Trash2 size={15} /></button>
                </div>
              </div>
            ))}
          </div>
        </Card>
      </div>
      {current?.analysis && <AnalysisReport cv={current} onReanalyze={() => action(() => api.post(`/api/candidate/cvs/${current.id}/analyze`), "CV re-analysed")} busy={busy} />}
    </div>
  );
}

function AnalysisReport({ cv, onReanalyze, busy }) {
  const a = cv.analysis;
  const x = a.extracted || {};
  if (a.status === "FAILED") return <Card title="ATS analysis"><Alert type="error">{a.errorMessage}</Alert><Button size="sm" onClick={onReanalyze} loading={busy}>Retry analysis</Button></Card>;
  const scores = [["Structure & readability", a.formattingScore], ["Skills", a.skillsScore], ["Experience", a.experienceScore], ["Impact keywords", a.keywordsScore]];
  return (
    <Card title="ATS analysis" subtitle={a.summary} action={<Button size="sm" variant="ghost" icon={RefreshCw} onClick={onReanalyze} loading={busy}>Re-analyse</Button>}>
      <div className="sk-row" style={{ flexWrap: "nowrap", gap: 18 }}>
        <ScoreRing score={a.atsScore} size={110} caption="ATS" />
        <div className="sk-stack" style={{ gap: 10, flex: 1 }}>
          {scores.map(([l, v]) => <div key={l}><div className="sk-between sk-small"><span>{l}</span><b>{Math.round(v)}</b></div><ProgressBar value={v} /></div>)}
        </div>
      </div>
      <hr className="sk-divider" style={{ margin: "18px 0" }} />
      <div className="sk-strong sk-small" style={{ marginBottom: 8 }}>Detected skills ({x.skills?.length || 0})</div>
      <div className="sk-row" style={{ gap: 6 }}>{x.skills?.map((s) => <span key={s.name} className="sk-tag" title={`${s.occurrences} mention(s)${s.inSkillsSection ? ", in Skills section" : ""}`}>{s.name}</span>)}</div>
      <dl className="sk-kv" style={{ marginTop: 16 }}>
        <dt>Experience</dt><dd>~{x.yearsOfExperience} years ({x.yearsSource})</dd>
        <dt>Highest education</dt><dd>{label(x.highestEducation)}</dd>
        <dt>Contact</dt><dd>{[...(x.emails || []), ...(x.phones || [])].join(" · ") || "not found"}</dd>
        <dt>Sections</dt><dd>{Object.entries(x.sections || {}).filter(([, v]) => v).map(([k]) => label(k)).join(", ") || "none detected"}</dd>
      </dl>
      {x.experiences?.length > 0 && <>
        <div className="sk-strong sk-small" style={{ margin: "16px 0 8px" }}>Experience periods found</div>
        <ul className="sk-timeline">{x.experiences.map((e, i) => <li key={i} className="sk-small"><b>{e.period}</b> — {e.context || "—"} <span className="sk-muted">({e.months} months)</span></li>)}</ul>
      </>}
      {a.recommendations?.length > 0 && <>
        <div className="sk-strong sk-small" style={{ margin: "16px 0 8px" }}>Recommendations</div>
        <div className="sk-stack" style={{ gap: 8 }}>{a.recommendations.map((r, i) => <Alert key={i} type="info">{r}</Alert>)}</div>
      </>}
    </Card>
  );
}

export default MyProfile;
