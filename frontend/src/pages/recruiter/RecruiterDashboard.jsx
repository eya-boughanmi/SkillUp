import { Link } from "react-router";
import { BriefcaseBusiness, UsersRound, CalendarDays, Gauge, Plus, ArrowUpRight, Trophy } from "lucide-react";
import { api } from "../../services/api";
import {
  Page, PageHeader, StatCard, Card, Loader, ErrorState, EmptyState, StatusBadge, Reveal, ProgressBar, scoreColor,
  formatDate, initials, label, useAsync,
} from "../../components/ui";
import "../candidate/candidate.css";

const PIPELINE = ["APPLIED", "IN_REVIEW", "SHORTLISTED", "INTERVIEW", "OFFERED", "HIRED", "REJECTED"];

function RecruiterDashboard() {
  const { data, error, loading, reload } = useAsync(() => api.get("/api/recruiter/dashboard"));
  if (loading) return <Loader text="Loading your recruitment overview..." />;
  if (error) return <Page><ErrorState error={error} onRetry={reload} /></Page>;
  const { stats, weekly } = data;
  const maxWeek = Math.max(1, ...weekly.map((w) => w.count));
  const maxStage = Math.max(1, ...PIPELINE.map((s) => stats.byStatus[s]));

  return (
    <Page>
      <PageHeader eyebrow={data.company?.name} title="Recruitment overview" subtitle="Live figures from your job offers and applications."
        actions={<><Link className="sk-btn primary" to="/recruiter/jobs?new=1"><Plus size={16} />Post a job</Link>
          <Link className="sk-btn secondary" to="/recruiter/applications">Review applications</Link></>} />

      <div className="sk-grid sk-grid-4">
        <StatCard icon={BriefcaseBusiness} label="Active job offers" value={stats.activeJobs} hint={`${stats.draftJobs} draft · ${stats.closedJobs} closed`} />
        <StatCard icon={UsersRound} label="Total applications" value={stats.totalApplications} hint={`+${stats.newThisWeek} this week`} tone="lavender" delay={0.05} />
        <StatCard icon={CalendarDays} label="In interview" value={stats.interviews} hint={`${stats.hired} hired`} tone="peach" delay={0.1} />
        <StatCard icon={Gauge} label="Average ATS match" value={stats.averageMatch} decimals={1} suffix="%" tone="green" delay={0.15} />
      </div>

      <div className="sk-grid sk-grid-main">
        <div className="sk-stack">
          <Reveal><Card title="Applications per week" subtitle="Last 8 weeks">
            {weekly.every((w) => w.count === 0) ? <p className="sk-muted sk-small">No applications received yet.</p> : (
              <div className="sk-bars">
                {weekly.map((w, i) => (
                  <div key={w.week} className="col">
                    <span className="num">{w.count || ""}</span>
                    <div className="bar" style={{ height: `${(w.count / maxWeek) * 100}%`, transition: `height .8s ease ${i * 0.05}s` }} />
                    <span className="lbl">{w.week}</span>
                  </div>
                ))}
              </div>
            )}
          </Card></Reveal>
          <Reveal><Card title="Your job offers" action={<Link className="sk-link sk-small" to="/recruiter/jobs">Manage <ArrowUpRight size={13} /></Link>}>
            {data.jobs.length === 0 ? <EmptyState icon={BriefcaseBusiness} title="No job offers yet" action={<Link className="sk-btn primary" to="/recruiter/jobs?new=1">Create your first offer</Link>} /> :
              data.jobs.map((j) => (
                <div key={j.id} className="sk-list-item">
                  <div className="sk-avatar">{initials(j.title)}</div>
                  <div style={{ flex: 1 }}><Link className="jobcard-title" to={`/recruiter/applications?jobId=${j.id}`}>{j.title}</Link>
                    <div className="sk-muted sk-small">{j.location} · {label(j.contractType)} · {j.applicants} applicant(s)</div></div>
                  <StatusBadge status={j.status} />
                </div>
              ))}
          </Card></Reveal>
        </div>
        <div className="sk-stack">
          <Reveal><Card title="Pipeline">
            <div className="sk-stack" style={{ gap: 10 }}>
              {PIPELINE.map((s) => (
                <div key={s}><div className="sk-between sk-small"><StatusBadge status={s} /><b>{stats.byStatus[s]}</b></div>
                  <div style={{ marginTop: 6 }}><ProgressBar value={(stats.byStatus[s] / maxStage) * 100} /></div></div>
              ))}
            </div>
          </Card></Reveal>
          <Reveal><Card title={<span className="sk-row" style={{ gap: 8 }}><Trophy size={18} color="#F4A340" />Top matches</span>} subtitle="Highest ATS scores among active applications — a starting point for human review">
            {data.topCandidates.length === 0 ? <p className="sk-muted sk-small">No scored applications yet.</p> :
              data.topCandidates.map((c) => (
                <Link key={c.applicationId} to={`/recruiter/applications/${c.applicationId}`} className="sk-list-item" style={{ textDecoration: "none" }}>
                  <div className="sk-avatar">{initials(c.candidateName)}</div>
                  <div style={{ flex: 1 }}><b className="sk-small" style={{ color: "#17152F" }}>{c.candidateName}</b><div className="sk-muted sk-small">{c.jobTitle}</div></div>
                  <b style={{ color: scoreColor(c.matchScore) }}>{Math.round(c.matchScore)}%</b>
                </Link>
              ))}
          </Card></Reveal>
          <Reveal><Card title="Latest applications">
            {data.recentApplications.map((a) => (
              <Link key={a.id} to={`/recruiter/applications/${a.id}`} className="sk-list-item" style={{ textDecoration: "none" }}>
                <div style={{ flex: 1 }}><b className="sk-small" style={{ color: "#17152F" }}>{a.candidateName}</b><div className="sk-muted sk-small">{a.jobTitle} · {formatDate(a.appliedAt)}</div></div>
                <StatusBadge status={a.status} />
              </Link>
            ))}
            {data.recentApplications.length === 0 && <p className="sk-muted sk-small">Nothing yet.</p>}
          </Card></Reveal>
        </div>
      </div>
    </Page>
  );
}

export default RecruiterDashboard;
