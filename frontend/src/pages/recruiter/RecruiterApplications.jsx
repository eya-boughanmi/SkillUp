import { useState } from "react";
import { Link, useSearchParams } from "react-router";
import { FileText, Fingerprint, Brain, Search } from "lucide-react";
import { api, qs } from "../../services/api";
import {
  Page, PageHeader, Card, Loader, ErrorState, EmptyState, StatusBadge, Button, formatDate, initials, scoreColor, useAsync,
} from "../../components/ui";

const STATUSES = ["APPLIED", "IN_REVIEW", "SHORTLISTED", "INTERVIEW", "OFFERED", "HIRED", "REJECTED", "WITHDRAWN"];

function RecruiterApplications() {
  const [params, setParams] = useSearchParams();
  const filters = { jobId: params.get("jobId") || "", status: params.get("status") || "", q: params.get("q") || "", minScore: params.get("minScore") || "" };
  const [q, setQ] = useState(filters.q);
  const jobs = useAsync(() => api.get("/api/recruiter/jobs?includeArchived=true"));
  const { data, error, loading, reload } = useAsync(() => api.get(`/api/recruiter/applications${qs(filters)}`), [params.toString()]);
  const update = (k, v) => { const p = new URLSearchParams(params); if (v) p.set(k, v); else p.delete(k); setParams(p); };

  return (
    <Page>
      <PageHeader eyebrow="Pipeline" title="Applications"
        subtitle="Scores help you prioritise; they never reject anyone automatically. Every decision is yours." />
      <Card>
        <form className="sk-row" onSubmit={(e) => { e.preventDefault(); update("q", q); }}>
          <div style={{ position: "relative", flex: 2, minWidth: 200 }}>
            <Search size={16} style={{ position: "absolute", left: 12, top: 13, color: "#A3A1B1" }} />
            <input className="sk-input" style={{ paddingLeft: 36 }} placeholder="Candidate or job title" value={q} onChange={(e) => setQ(e.target.value)} />
          </div>
          <select className="sk-select" style={{ flex: 1, minWidth: 160 }} value={filters.jobId} onChange={(e) => update("jobId", e.target.value)} aria-label="Job">
            <option value="">All jobs</option>{jobs.data?.map((j) => <option key={j.id} value={j.id}>{j.title}</option>)}
          </select>
          <select className="sk-select" style={{ flex: 1, minWidth: 140 }} value={filters.status} onChange={(e) => update("status", e.target.value)} aria-label="Status">
            <option value="">All statuses</option>{STATUSES.map((s) => <option key={s} value={s}>{s.replace("_", " ").toLowerCase()}</option>)}
          </select>
          <select className="sk-select" style={{ flex: 1, minWidth: 140 }} value={filters.minScore} onChange={(e) => update("minScore", e.target.value)} aria-label="Minimum score">
            <option value="">Any score</option><option value="50">≥ 50%</option><option value="75">≥ 75%</option>
          </select>
          <Button type="submit">Filter</Button>
        </form>
      </Card>
      {loading && <Loader />}
      {error && <ErrorState error={error} onRetry={reload} />}
      {data && (data.length === 0 ? <Card><EmptyState icon={FileText} title="No applications match" text="Applications to your company's offers will appear here." /></Card> :
        <Card>
          <div className="sk-table-wrap">
            <table className="sk-table">
              <thead><tr><th>Candidate</th><th>Job</th><th>ATS match</th><th>Shared</th><th>Status</th><th>Applied</th><th /></tr></thead>
              <tbody>
                {data.map((a) => (
                  <tr key={a.id}>
                    <td><div className="sk-row" style={{ flexWrap: "nowrap" }}><div className="sk-avatar">{initials(a.candidateName)}</div>
                      <div><b>{a.candidateName}</b><div className="sk-muted sk-small">{a.headline || a.skills.slice(0, 3).join(" · ")}</div></div></div></td>
                    <td>{a.jobTitle}</td>
                    <td><b style={{ color: scoreColor(a.matchScore) }}>{a.matchScore == null ? "—" : `${Math.round(a.matchScore)}%`}</b></td>
                    <td><div className="sk-row" style={{ gap: 6 }}>
                      {a.passportShared && <span title="Skill Passport shared"><Fingerprint size={16} color="#8065DF" /></span>}
                      {a.assessmentShared && <span title="Self-assessment shared"><Brain size={16} color="#C77D65" /></span>}
                      {!a.passportShared && !a.assessmentShared && <span className="sk-muted sk-small">—</span>}</div></td>
                    <td><StatusBadge status={a.status} /></td>
                    <td className="sk-small">{formatDate(a.appliedAt)}</td>
                    <td><Link className="sk-btn soft sm" to={`/recruiter/applications/${a.id}`}>Review</Link></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>)}
    </Page>
  );
}

export default RecruiterApplications;
