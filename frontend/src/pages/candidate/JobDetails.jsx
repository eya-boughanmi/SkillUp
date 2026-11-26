import { useState } from "react";
import { Link, useNavigate, useParams } from "react-router";
import { motion } from "framer-motion";
import { ArrowLeft, Bookmark, MapPin, Clock3, Users, CalendarDays, GraduationCap, Send, PartyPopper } from "lucide-react";
import { api } from "../../services/api";
import AtsBreakdown from "../../components/AtsBreakdown";
import {
  Page, Card, Loader, ErrorState, Button, Modal, Field, Alert, StatusBadge, Badge,
  formatDate, initials, label, salary, useAsync, useAction,
} from "../../components/ui";
import "./candidate.css";

function JobDetails() {
  const { id } = useParams();
  const navigate = useNavigate();
  const { data, error, loading, reload, setData } = useAsync(() => api.get(`/api/candidate/jobs/${id}`), [id]);
  const cvs = useAsync(() => api.get("/api/candidate/cvs"));
  const [run, busy] = useAction();
  const [open, setOpen] = useState(false);
  const [done, setDone] = useState(false);
  const [form, setForm] = useState({ cvId: "", coverLetter: "", sharePassport: false, shareAssessment: false });

  if (loading) return <Loader text="Loading offer..." />;
  if (error) return <Page><ErrorState error={error} onRetry={reload} /></Page>;
  const { job, matchPreview } = data;

  const toggleSave = async () => {
    const r = await run(() => api.post(`/api/candidate/jobs/${id}/save`), "Saved jobs updated");
    if (r) setData((d) => ({ ...d, saved: r.saved }));
  };

  const openApply = () => {
    const primary = cvs.data?.find((c) => c.primary) || cvs.data?.[0];
    setForm((f) => ({ ...f, cvId: primary ? String(primary.id) : "" }));
    setOpen(true);
  };

  const apply = async (e) => {
    e.preventDefault();
    const r = await run(() => api.post(`/api/candidate/jobs/${id}/apply`, {
      cvId: form.cvId ? Number(form.cvId) : null, coverLetter: form.coverLetter,
      sharePassport: form.sharePassport, shareAssessment: form.shareAssessment,
    }));
    if (r) { setDone(true); setData((d) => ({ ...d, applicationStatus: r.status })); }
  };

  return (
    <Page>
      <Link to="/candidate/jobs" className="sk-link sk-small"><ArrowLeft size={14} /> Back to jobs</Link>

      <div className="sk-grid sk-grid-main">
        <div className="sk-stack">
          <Card>
            <div className="sk-row" style={{ flexWrap: "nowrap", alignItems: "flex-start" }}>
              <div className="sk-avatar lg">{initials(job.company?.name)}</div>
              <div style={{ flex: 1 }}>
                <h1 style={{ margin: 0, fontSize: "1.6rem" }}>{job.title}</h1>
                <div className="sk-muted">{job.company?.name}{job.category ? ` · ${job.category.name}` : ""}</div>
                <div className="sk-row sk-small sk-muted" style={{ marginTop: 12, gap: 16 }}>
                  <span className="sk-row" style={{ gap: 5 }}><MapPin size={14} />{job.remote ? "Remote" : job.location}</span>
                  <span className="sk-row" style={{ gap: 5 }}><Clock3 size={14} />{label(job.contractType)}</span>
                  {job.experienceLevel && <span>{label(job.experienceLevel)} level</span>}
                  <span className="sk-row" style={{ gap: 5 }}><Users size={14} />{job.applicantsCount} applicants</span>
                  {job.applicationDeadline && <span className="sk-row" style={{ gap: 5 }}><CalendarDays size={14} />Apply before {formatDate(job.applicationDeadline)}</span>}
                </div>
              </div>
            </div>
            <div className="sk-row" style={{ marginTop: 20 }}>
              {data.applicationStatus
                ? <><StatusBadge status={data.applicationStatus} /><Link className="sk-link sk-small" to="/candidate/applications">Track my application</Link></>
                : <Button icon={Send} onClick={openApply}>Apply now</Button>}
              <Button variant={data.saved ? "soft" : "secondary"} icon={Bookmark} onClick={toggleSave}>{data.saved ? "Saved" : "Save"}</Button>
              <span className="sk-strong" style={{ marginLeft: "auto" }}>{salary(job)}</span>
            </div>
          </Card>

          <Card title="About the role">
            <p style={{ whiteSpace: "pre-line", color: "#3D3955", lineHeight: 1.75 }}>{job.description}</p>
            {job.requirements && <><h3 style={{ marginTop: 20 }}>Requirements</h3><p style={{ whiteSpace: "pre-line", color: "#3D3955", lineHeight: 1.75 }}>{job.requirements}</p></>}
            <h3 style={{ marginTop: 20 }}>Required skills</h3>
            <div className="sk-row" style={{ gap: 6 }}>
              {job.skills.map((s) => <span key={s} className={`sk-tag ${data.matchedSkills.includes(s) ? "match" : ""}`}>{s}</span>)}
              {job.skills.length === 0 && <span className="sk-muted sk-small">No specific skills listed.</span>}
            </div>
            <div className="sk-row sk-small sk-muted" style={{ marginTop: 18, gap: 18 }}>
              {job.minYearsExperience != null && <span>Minimum {job.minYearsExperience} year(s) of experience</span>}
              {job.educationLevel && <span className="sk-row" style={{ gap: 5 }}><GraduationCap size={14} /> {label(job.educationLevel)}</span>}
            </div>
          </Card>
        </div>

        <div className="sk-stack">
          <Card title="Your match preview" subtitle="How the ATS reads your profile for this offer">
            <AtsBreakdown score={matchPreview.score} summary={matchPreview.summary} breakdown={matchPreview.breakdown} compact />
            <Alert type="info">Improve your score by adding missing skills to your profile or CV — but only skills you really have!</Alert>
          </Card>
          {job.company?.description && <Card title={`About ${job.company.name}`}><p className="sk-small" style={{ color: "#4F4A6B" }}>{job.company.description}</p>
            {job.company.website && <a className="sk-link sk-small" href={job.company.website} target="_blank" rel="noreferrer">{job.company.website}</a>}</Card>}
        </div>
      </div>

      <Modal open={open} onClose={() => { setOpen(false); setDone(false); }} title={done ? "Application sent!" : `Apply to ${job.title}`} subtitle={done ? null : job.company?.name}>
        {done ? (
          <div className="sk-empty">
            <motion.div className="art" initial={{ scale: 0, rotate: -40 }} animate={{ scale: 1, rotate: 0 }} transition={{ type: "spring", stiffness: 250, damping: 12 }}>
              <PartyPopper size={32} />
            </motion.div>
            <h3>Good luck! 🎉</h3>
            <p>You'll be notified each time the recruiter updates your application.</p>
            <Button onClick={() => navigate("/candidate/applications")}>Track my applications</Button>
          </div>
        ) : (
          <form className="sk-stack" style={{ gap: 14 }} onSubmit={apply}>
            <Field label="CV to send" hint="The ATS analysis of this CV will be shared with the recruiter.">
              {cvs.data?.length ? (
                <select className="sk-select" value={form.cvId} onChange={(e) => setForm({ ...form, cvId: e.target.value })}>
                  {cvs.data.map((c) => <option key={c.id} value={c.id}>{c.originalFilename}{c.primary ? " (primary)" : ""}</option>)}
                </select>
              ) : <Alert type="warn">No CV uploaded. You can still apply, but <Link className="sk-link" to="/candidate/profile">uploading a CV</Link> gives a much better analysis.</Alert>}
            </Field>
            <Field label="Cover letter (optional)">
              <textarea className="sk-textarea" maxLength={5000} value={form.coverLetter} onChange={(e) => setForm({ ...form, coverLetter: e.target.value })} placeholder="Why are you excited about this role?" />
            </Field>
            <div className="sk-card" style={{ background: "#FBFAFF" }}>
              <div className="sk-strong sk-small" style={{ marginBottom: 10 }}>Optional sharing with {job.company?.name}</div>
              <label className="sk-check"><input type="checkbox" checked={form.sharePassport} onChange={(e) => setForm({ ...form, sharePassport: e.target.checked })} />
                <span>Share my <b>Digital Skill Passport</b> (GitHub evidence) with this company. <Badge tone="gray">revocable</Badge></span></label>
              <label className="sk-check" style={{ marginTop: 10 }}><input type="checkbox" checked={form.shareAssessment} onChange={(e) => setForm({ ...form, shareAssessment: e.target.checked })} />
                <span>Share my <b>working-styles self-assessment</b> results. They are never used to rank or reject candidates.</span></label>
            </div>
            <div className="sk-row" style={{ justifyContent: "flex-end" }}>
              <Button type="button" variant="ghost" onClick={() => setOpen(false)}>Cancel</Button>
              <Button type="submit" icon={Send} loading={busy}>Send application</Button>
            </div>
          </form>
        )}
      </Modal>
    </Page>
  );
}

export default JobDetails;
