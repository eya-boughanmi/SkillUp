import { useEffect, useState } from "react";
import { Link, useSearchParams } from "react-router";
import { motion } from "framer-motion";
import { Plus, Pencil, Trash2, Send, Lock, Archive, RotateCcw, BriefcaseBusiness, Users } from "lucide-react";
import { api } from "../../services/api";
import {
  Page, PageHeader, Card, Loader, ErrorState, EmptyState, Button, Modal, Field, TagInput, StatusBadge, Toggle,
  formatDate, label, salary, useAsync, useAction,
} from "../../components/ui";
import "../candidate/candidate.css";

const BLANK = { title: "", description: "", requirements: "", location: "", remote: false, contractType: "FULL_TIME", experienceLevel: "",
  minYearsExperience: "", educationLevel: "", salaryMin: "", salaryMax: "", salaryCurrency: "TND", salaryPeriod: "MONTH",
  categoryId: "", applicationDeadline: "", skills: [] };

function RecruiterJobs() {
  const [params, setParams] = useSearchParams();
  const [archived, setArchived] = useState(false);
  const { data, error, loading, reload } = useAsync(() => api.get(`/api/recruiter/jobs?includeArchived=${archived}`), [archived]);
  const [editing, setEditing] = useState(() => (params.get("new") ? { ...BLANK } : null));
  const [run] = useAction();

  useEffect(() => {
    if (params.get("new")) setParams({}, { replace: true });
  }, [params, setParams]);

  const action = async (job, act, msg) => {
    if (act === "archive" && !window.confirm("Archive this offer? It will disappear from candidates' searches.")) return;
    const r = await run(() => api.post(`/api/recruiter/jobs/${job.id}/status`, { action: act }), msg);
    if (r) reload();
  };
  const remove = async (job) => {
    if (!window.confirm("Delete this draft permanently?")) return;
    const ok = await run(() => api.del(`/api/recruiter/jobs/${job.id}`).then(() => true), "Draft deleted");
    if (ok) reload();
  };

  return (
    <Page>
      <PageHeader eyebrow="Job offers" title="My jobs" subtitle="Create, publish, close and archive your company's offers."
        actions={<Button icon={Plus} onClick={() => setEditing({ ...BLANK })}>New job offer</Button>} />
      <div className="sk-row"><Toggle on={archived} onChange={setArchived} label="Show archived" /><span className="sk-small sk-muted">Show archived offers</span></div>
      {loading && <Loader />}
      {error && <ErrorState error={error} onRetry={reload} />}
      {data && (data.length === 0 ? <Card><EmptyState icon={BriefcaseBusiness} title="No offers yet" action={<Button icon={Plus} onClick={() => setEditing({ ...BLANK })}>Create one</Button>} /></Card> :
        <div className="sk-grid sk-grid-2">
          {data.map((j, i) => (
            <motion.div key={j.id} className="sk-card hover" initial={{ opacity: 0, y: 14 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: i * 0.04 }}>
              <div className="sk-between" style={{ alignItems: "flex-start" }}>
                <div><div className="jobcard-title">{j.title}</div>
                  <div className="sk-muted sk-small">{j.remote ? "Remote" : j.location} · {label(j.contractType)} · created {formatDate(j.createdAt)}</div></div>
                <StatusBadge status={j.status} />
              </div>
              <div className="sk-row" style={{ gap: 6, margin: "12px 0" }}>{j.skills.slice(0, 6).map((s) => <span key={s} className="sk-tag">{s}</span>)}</div>
              <div className="sk-between">
                <Link className="sk-link sk-small sk-row" style={{ gap: 5 }} to={`/recruiter/applications?jobId=${j.id}`}><Users size={14} />{j.applicantsCount} application(s)</Link>
                <span className="sk-small sk-strong">{salary(j)}</span>
              </div>
              <hr className="sk-divider" style={{ margin: "14px 0" }} />
              <div className="sk-row" style={{ gap: 6 }}>
                {j.status !== "ARCHIVED" && <Button size="sm" variant="secondary" icon={Pencil} onClick={() => setEditing(toForm(j))}>Edit</Button>}
                {j.status === "DRAFT" && <Button size="sm" icon={Send} onClick={() => action(j, "publish", "Offer published 🚀")}>Publish</Button>}
                {j.status === "PUBLISHED" && <Button size="sm" variant="soft" icon={Lock} onClick={() => action(j, "close", "Offer closed")}>Close</Button>}
                {j.status === "CLOSED" && <Button size="sm" variant="soft" icon={RotateCcw} onClick={() => action(j, "reopen", "Offer re-opened")}>Re-open</Button>}
                {j.status !== "ARCHIVED" && j.status !== "DRAFT" && <Button size="sm" variant="ghost" icon={Archive} onClick={() => action(j, "archive", "Offer archived")}>Archive</Button>}
                {j.status === "DRAFT" && j.applicantsCount === 0 && <Button size="sm" variant="danger" icon={Trash2} onClick={() => remove(j)}>Delete</Button>}
              </div>
            </motion.div>
          ))}
        </div>)}
      <JobForm key={editing ? editing.id || "new" : "closed"} job={editing} onClose={() => setEditing(null)} onSaved={() => { setEditing(null); reload(); }} />
    </Page>
  );
}

function toForm(j) {
  return { ...BLANK, ...j, categoryId: j.category?.id || "", minYearsExperience: j.minYearsExperience ?? "", salaryMin: j.salaryMin ?? "",
    salaryMax: j.salaryMax ?? "", experienceLevel: j.experienceLevel || "", educationLevel: j.educationLevel || "",
    requirements: j.requirements || "", applicationDeadline: j.applicationDeadline || "", location: j.location || "",
    salaryCurrency: j.salaryCurrency || "", salaryPeriod: j.salaryPeriod || "" };
}

function JobForm({ job, onClose, onSaved }) {
  const [form, setForm] = useState(job || BLANK);
  const [fields, setFields] = useState({});
  const [run, busy] = useAction();
  const categories = useAsync(() => api.get("/api/public/categories"));
  const skills = useAsync(() => api.get("/api/public/skills"));
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  const save = async (publish) => {
    const num = (v) => (v === "" || v == null ? null : Number(v));
    const body = { ...form, minYearsExperience: num(form.minYearsExperience), salaryMin: num(form.salaryMin), salaryMax: num(form.salaryMax),
      categoryId: num(form.categoryId), applicationDeadline: form.applicationDeadline || null, experienceLevel: form.experienceLevel || null,
      educationLevel: form.educationLevel || null, salaryPeriod: form.salaryPeriod || null, publish };
    const r = await run(async () => {
      try { return await (job.id ? api.put(`/api/recruiter/jobs/${job.id}`, body) : api.post("/api/recruiter/jobs", body)); }
      catch (e) { setFields(e.fields || {}); throw e; }
    }, job.id ? "Offer updated" : publish ? "Offer published 🚀" : "Draft saved");
    if (r) onSaved();
  };

  return (
    <Modal wide open={!!job} onClose={onClose} title={job?.id ? "Edit job offer" : "New job offer"} subtitle="Required skills, minimum experience and education feed the explainable ATS score.">
      <form className="sk-form-grid" onSubmit={(e) => { e.preventDefault(); save(false); }}>
        <Field label="Job title" full error={fields.title}><input className="sk-input" value={form.title} onChange={set("title")} required maxLength={200} /></Field>
        <Field label="Description" full error={fields.description}><textarea className="sk-textarea" style={{ minHeight: 140 }} value={form.description} onChange={set("description")} required /></Field>
        <Field label="Requirements" full><textarea className="sk-textarea" value={form.requirements} onChange={set("requirements")} /></Field>
        <Field label="Required skills" full hint="Used for matching CVs, profiles and Skill Passports.">
          <TagInput value={form.skills} onChange={(v) => setForm({ ...form, skills: v })} suggestions={(skills.data || []).map((s) => s.name)} />
        </Field>
        <Field label="Contract type"><select className="sk-select" value={form.contractType} onChange={set("contractType")}>
          {["FULL_TIME", "PART_TIME", "CONTRACT", "INTERNSHIP"].map((c) => <option key={c} value={c}>{label(c)}</option>)}</select></Field>
        <Field label="Category"><select className="sk-select" value={form.categoryId} onChange={set("categoryId")}><option value="">—</option>
          {categories.data?.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}</select></Field>
        <Field label="Location" error={fields.location}><input className="sk-input" value={form.location} onChange={set("location")} disabled={form.remote} /></Field>
        <label className="sk-check" style={{ alignSelf: "end", paddingBottom: 10 }}><input type="checkbox" checked={form.remote} onChange={(e) => setForm({ ...form, remote: e.target.checked })} />Remote position</label>
        <Field label="Experience level"><select className="sk-select" value={form.experienceLevel} onChange={set("experienceLevel")}><option value="">—</option>
          {["JUNIOR", "MID", "SENIOR", "LEAD"].map((c) => <option key={c} value={c}>{label(c)}</option>)}</select></Field>
        <Field label="Minimum years of experience"><input className="sk-input" type="number" min="0" max="50" value={form.minYearsExperience} onChange={set("minYearsExperience")} /></Field>
        <Field label="Minimum education"><select className="sk-select" value={form.educationLevel} onChange={set("educationLevel")}><option value="">No requirement</option>
          {["HIGH_SCHOOL", "ASSOCIATE", "BACHELOR", "MASTER", "ENGINEERING", "DOCTORATE"].map((c) => <option key={c} value={c}>{label(c)}</option>)}</select></Field>
        <Field label="Application deadline"><input className="sk-input" type="date" value={form.applicationDeadline} onChange={set("applicationDeadline")}
          min={job?.id ? undefined : new Date().toISOString().slice(0, 10)} /></Field>
        <Field label="Salary min"><input className="sk-input" type="number" min="0" value={form.salaryMin} onChange={set("salaryMin")} /></Field>
        <Field label="Salary max"><input className="sk-input" type="number" min="0" value={form.salaryMax} onChange={set("salaryMax")} /></Field>
        <Field label="Currency" hint="3-letter code: TND, EUR, USD"><input className="sk-input" maxLength={3} pattern="[A-Za-z]{3}" title="3-letter currency code"
          value={form.salaryCurrency} onChange={(e) => setForm({ ...form, salaryCurrency: e.target.value.replace(/[^A-Za-z]/g, "").toUpperCase() })} /></Field>
        <Field label="Period"><select className="sk-select" value={form.salaryPeriod} onChange={set("salaryPeriod")}><option value="">—</option><option value="MONTH">Per month</option><option value="YEAR">Per year</option></select></Field>
        <div className="full sk-row" style={{ justifyContent: "flex-end" }}>
          <Button type="button" variant="ghost" onClick={onClose}>Cancel</Button>
          <Button type="submit" variant="secondary" loading={busy}>{job?.id ? "Save changes" : "Save as draft"}</Button>
          {!job?.id && <Button type="button" icon={Send} loading={busy} onClick={() => save(true)}>Save & publish</Button>}
        </div>
      </form>
    </Modal>
  );
}

export default RecruiterJobs;
