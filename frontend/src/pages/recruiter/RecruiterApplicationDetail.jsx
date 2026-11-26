import { useState } from "react";
import { Link, useParams } from "react-router";
import { ArrowLeft, FileText, RefreshCw, Fingerprint, Brain, GitBranch, Save, Mail, Phone, MapPin } from "lucide-react";
import { api, openPdf } from "../../services/api";
import AtsBreakdown from "../../components/AtsBreakdown";
import PassportView from "../../components/PassportView";
import {
  Page, Card, Loader, ErrorState, Button, Modal, StatusBadge, Tabs, Alert, ScoreRing, ProgressBar, Field,
  formatDate, initials, label, scoreColor, useAsync, useAction,
} from "../../components/ui";
import "../candidate/candidate.css";

const ACTION_LABEL = { IN_REVIEW: "Start review", SHORTLISTED: "Shortlist", INTERVIEW: "Invite to interview", OFFERED: "Make an offer", HIRED: "Mark as hired", REJECTED: "Not selected" };

function RecruiterApplicationDetail() {
  const { id } = useParams();
  const { data, error, loading, reload, setData } = useAsync(() => api.get(`/api/recruiter/applications/${id}`), [id]);
  const [tab, setTab] = useState("ats");
  const [draftNotes, setNotes] = useState(null);
  const [transition, setTransition] = useState(null);
  const [note, setNote] = useState("");
  const [shared, setShared] = useState(null);
  const [run, busy] = useAction();

  if (loading) return <Loader text="Loading application..." />;
  if (error) return <Page><ErrorState error={error} onRetry={reload} /></Page>;
  const c = data.candidate;
  const notes = draftNotes ?? (data.recruiterNotes || "");

  const changeStatus = async () => {
    const r = await run(() => api.post(`/api/recruiter/applications/${id}/status`, { status: transition, note }), "Status updated — the candidate has been notified");
    if (r) { setData(r); setTransition(null); setNote(""); }
  };
  const openShared = async (kind) => {
    const r = await run(() => api.get(`/api/recruiter/applications/${id}/${kind}`));
    if (r) setShared({ kind, data: r });
  };

  return (
    <Page>
      <Link to="/recruiter/applications" className="sk-link sk-small"><ArrowLeft size={14} /> All applications</Link>
      <div className="sk-grid sk-grid-main">
        <div className="sk-stack">
          <Card>
            <div className="sk-row" style={{ alignItems: "flex-start", flexWrap: "nowrap" }}>
              <div className="sk-avatar lg">{initials(c.fullName)}</div>
              <div style={{ flex: 1 }}>
                <h1 style={{ margin: 0, fontSize: "1.5rem" }}>{c.fullName}</h1>
                <div className="sk-muted">{c.headline || c.fieldOfStudy} · applied to <b>{data.jobTitle}</b> on {formatDate(data.appliedAt)}</div>
                <div className="sk-row sk-small sk-muted" style={{ marginTop: 10, gap: 14 }}>
                  <span className="sk-row" style={{ gap: 5 }}><Mail size={14} />{c.email}</span>
                  <span className="sk-row" style={{ gap: 5 }}><Phone size={14} />{c.phone}</span>
                  {c.city && <span className="sk-row" style={{ gap: 5 }}><MapPin size={14} />{c.city}</span>}
                </div>
              </div>
              <StatusBadge status={data.status} />
            </div>
            <div className="sk-row" style={{ marginTop: 18 }}>
              {data.allowedTransitions.map((s) => (
                <Button key={s} size="sm" variant={s === "REJECTED" ? "danger" : "soft"} onClick={() => setTransition(s)}>{ACTION_LABEL[s] || label(s)}</Button>
              ))}
              {data.allowedTransitions.length === 0 && <span className="sk-muted sk-small">This application is closed ({label(data.status)}).</span>}
            </div>
          </Card>

          <Tabs value={tab} onChange={setTab} tabs={[
            { value: "ats", label: "ATS analysis" }, { value: "github", label: "GitHub evidence" }, { value: "profile", label: "Profile" },
            { value: "cv", label: "CV extraction" }, { value: "history", label: "History" },
          ]} />

          {tab === "ats" && (
            <Card title="Explainable ATS match" subtitle={data.ats ? `Calculated ${formatDate(data.ats.calculatedAt, true)}` : null}
              action={<Button size="sm" variant="ghost" icon={RefreshCw} loading={busy} onClick={async () => { const r = await run(() => api.post(`/api/recruiter/applications/${id}/analyze`), "Analysis refreshed"); if (r) setData(r); }}>Re-run</Button>}>
              {data.ats ? <AtsBreakdown score={data.ats.score} summary={data.ats.summary} breakdown={data.ats.breakdown} />
                : <Alert type="info">No ATS analysis yet. Click “Re-run”.</Alert>}
            </Card>
          )}

          {tab === "github" && (
            <Card title={<span className="sk-row" style={{ gap: 8 }}><GitBranch size={18} />GitHub skill evidence</span>} subtitle="Kept separate from the CV ATS score">
              {!data.passportShared ? <Alert type="info">The candidate has not shared their Digital Skill Passport with your company. GitHub evidence stays private.</Alert>
                : !data.github ? <Alert type="info">The candidate has no generated passport yet.</Alert> : (
                  <div className="sk-stack" style={{ gap: 14 }}>
                    <div className="sk-row" style={{ flexWrap: "nowrap" }}>
                      <ScoreRing score={data.github.score} size={92} caption="GitHub" />
                      <div className="sk-small" style={{ color: "#4F4A6B" }}>{data.github.explanation}</div>
                    </div>
                    {data.github.matched.map((m) => (
                      <div key={m.skill} className="criterion">
                        <div className="head"><b>{m.skill}</b><StatusBadge status={m.evidenceLevel} /></div>
                        <ProgressBar value={m.confidence} color={scoreColor(m.confidence)} />
                        <p>Confidence {Math.round(m.confidence)} · {m.projectCount} project(s): {m.projects.map((p, i) => <span key={p.url}>{i > 0 && ", "}<a className="sk-link" href={p.url} target="_blank" rel="noreferrer">{p.name}</a></span>)}</p>
                      </div>
                    ))}
                    {data.github.notDetected.length > 0 && <div><div className="sk-strong sk-small" style={{ marginBottom: 6 }}>Not detected on GitHub (may still be in the CV)</div>
                      <div className="sk-row" style={{ gap: 6 }}>{data.github.notDetected.map((s) => <span key={s} className="sk-tag miss">{s}</span>)}</div></div>}
                    <div><Button size="sm" variant="soft" icon={Fingerprint} onClick={() => openShared("passport")}>Open full passport</Button></div>
                  </div>
                )}
            </Card>
          )}

          {tab === "profile" && (
            <Card title="Candidate profile">
              {c.summary && <p style={{ whiteSpace: "pre-line", color: "#3D3955" }}>{c.summary}</p>}
              <dl className="sk-kv">
                <dt>Education</dt><dd>{label(c.educationLevel)} · {c.fieldOfStudy} · {c.university}</dd>
                <dt>Experience</dt><dd>{c.yearsOfExperience != null ? `${c.yearsOfExperience} year(s)` : "—"} {c.experienceLevel ? `· ${label(c.experienceLevel)}` : ""}</dd>
                <dt>Languages</dt><dd>{c.languages.map((l) => `${l.name} (${label(l.level)})`).join(", ") || "—"}</dd>
                {c.linkedinUrl && <><dt>LinkedIn</dt><dd><a className="sk-link" href={c.linkedinUrl} target="_blank" rel="noreferrer">{c.linkedinUrl}</a></dd></>}
              </dl>
              <div className="sk-row" style={{ gap: 6, marginTop: 14 }}>{c.skills.map((s) => <span key={s} className="sk-tag">{s}</span>)}</div>
              {c.experiences.length > 0 && <><h3 style={{ marginTop: 20 }}>Experience</h3>
                <ul className="sk-timeline">{c.experiences.map((e) => <li key={e.id}><b>{e.jobTitle}</b> · {e.companyName}<div className="sk-muted sk-small">{formatDate(e.startDate)} – {e.current ? "Present" : formatDate(e.endDate)}</div>{e.description && <div className="sk-small">{e.description}</div>}</li>)}</ul></>}
              {c.educations.length > 0 && <><h3 style={{ marginTop: 10 }}>Education</h3>
                <ul className="sk-timeline">{c.educations.map((e) => <li key={e.id}><b>{e.degree}</b> · {e.institution}</li>)}</ul></>}
            </Card>
          )}

          {tab === "cv" && (
            <Card title="CV extraction" subtitle={data.cvAnalysis?.summary}>
              {!data.cvAnalysis ? <Alert type="info">No CV analysis available.</Alert> : <>
                <div className="sk-row" style={{ gap: 6 }}>{data.cvAnalysis.extracted?.skills?.map((s) => <span key={s.name} className="sk-tag">{s.name}</span>)}</div>
                <dl className="sk-kv" style={{ marginTop: 14 }}>
                  <dt>Experience</dt><dd>~{data.cvAnalysis.extracted?.yearsOfExperience} years</dd>
                  <dt>Education</dt><dd>{label(data.cvAnalysis.extracted?.highestEducation)}</dd>
                  <dt>CV quality score</dt><dd>{Math.round(data.cvAnalysis.atsScore)} / 100</dd>
                </dl>
                {data.cvAnalysis.extracted?.experiences?.length > 0 && <ul className="sk-timeline" style={{ marginTop: 14 }}>
                  {data.cvAnalysis.extracted.experiences.map((e, i) => <li key={i} className="sk-small"><b>{e.period}</b> — {e.context}</li>)}</ul>}
              </>}
            </Card>
          )}

          {tab === "history" && (
            <Card title="Status history">
              <ul className="sk-timeline">{data.history.map((h, i) => (
                <li key={i}><StatusBadge status={h.toStatus} /> <span className="sk-small sk-muted">{formatDate(h.changedAt, true)}{h.changedBy ? ` · ${h.changedBy}` : ""}</span>
                  {h.note && <div className="sk-small" style={{ marginTop: 4 }}>{h.note}</div>}</li>))}</ul>
            </Card>
          )}
        </div>

        <div className="sk-stack">
          <Card title="Documents & shared data">
            <div className="sk-stack" style={{ gap: 10 }}>
              {data.cv ? <Button variant="secondary" icon={FileText} onClick={() => run(() => openPdf(`/api/recruiter/applications/${id}/cv`))}>Open CV — {data.cv.filename}</Button>
                : <span className="sk-muted sk-small">No CV attached.</span>}
              <Button variant={data.passportShared ? "soft" : "ghost"} icon={Fingerprint} disabled={!data.passportShared} onClick={() => openShared("passport")}>
                {data.passportShared ? "Digital Skill Passport" : "Passport not shared"}</Button>
              <Button variant={data.assessmentShared ? "soft" : "ghost"} icon={Brain} disabled={!data.assessmentShared} onClick={() => openShared("assessment")}>
                {data.assessmentShared ? "Working-styles results" : "Self-assessment not shared"}</Button>
            </div>
          </Card>
          {data.coverLetter && <Card title="Cover letter"><p className="sk-small" style={{ whiteSpace: "pre-line", color: "#3D3955" }}>{data.coverLetter}</p></Card>}
          <Card title="Internal notes" subtitle="Visible only to your company's recruiters.">
            <textarea className="sk-textarea" value={notes} onChange={(e) => setNotes(e.target.value)} placeholder="Interview feedback, next steps..." />
            <div className="sk-row" style={{ justifyContent: "flex-end", marginTop: 10 }}>
              <Button size="sm" icon={Save} loading={busy} onClick={async () => { const r = await run(() => api.put(`/api/recruiter/applications/${id}/notes`, { notes }), "Notes saved"); if (r) { setData(r); setNotes(null); } }}>Save notes</Button>
            </div>
          </Card>
        </div>
      </div>

      <Modal open={!!transition} onClose={() => setTransition(null)} title={ACTION_LABEL[transition] || ""} subtitle={`${c.fullName} — ${data.jobTitle}`}>
        <div className="sk-stack" style={{ gap: 12 }}>
          {transition === "REJECTED" && <Alert type="warn">Please make sure this decision is based on your own review, not only on the automatic scores.</Alert>}
          <Field label="Internal note (optional)"><textarea className="sk-textarea" maxLength={500} value={note} onChange={(e) => setNote(e.target.value)} /></Field>
          <div className="sk-row" style={{ justifyContent: "flex-end" }}>
            <Button variant="ghost" onClick={() => setTransition(null)}>Cancel</Button>
            <Button variant={transition === "REJECTED" ? "danger" : "primary"} loading={busy} onClick={changeStatus}>Confirm</Button>
          </div>
        </div>
      </Modal>

      <Modal wide open={!!shared} onClose={() => setShared(null)} title={shared?.kind === "passport" ? "Digital Skill Passport" : "Working-styles self-assessment"}
        subtitle="Shared voluntarily by the candidate">
        {shared?.kind === "passport" && <PassportView passport={shared.data} />}
        {shared?.kind === "assessment" && <SharedAssessment data={shared.data} />}
      </Modal>
    </Page>
  );
}

function SharedAssessment({ data }) {
  const r = data.report || {};
  return (
    <div className="sk-stack" style={{ gap: 14 }}>
      <Alert type="warn">{data.recruiterNotice}</Alert>
      <div className="sk-small sk-muted">Completed {formatDate(data.completedAt)}</div>
      {r.dimensions?.map((d) => (
        <div key={d.code} className="criterion">
          <div className="head"><b>{d.name}</b></div>
          <div className="spectrum"><span className="marker" style={{ left: `${d.score}%` }} /></div>
          <div className="spectrum-labels"><span>{d.lowLabel}</span><span>{d.highLabel}</span></div>
          <p>{d.interpretation}</p>
        </div>
      ))}
      {r.environments?.length > 0 && <div><b className="sk-small">Environments the candidate may enjoy</b><ul className="sk-small">{r.environments.map((e) => <li key={e}>{e}</li>)}</ul></div>}
    </div>
  );
}

export default RecruiterApplicationDetail;
