import { Link } from "react-router";
import { UsersRound, Building2, BriefcaseBusiness, FileText, ShieldCheck, Fingerprint, Brain, ScanText } from "lucide-react";
import { api } from "../../services/api";
import {
  Page, PageHeader, StatCard, Card, Loader, ErrorState, StatusBadge, ProgressBar, Reveal, formatDate, initials, label, useAsync,
} from "../../components/ui";

function AdminDashboard() {
  const { data, error, loading, reload } = useAsync(() => api.get("/api/admin/dashboard"));
  if (loading) return <Loader text="Loading platform statistics..." />;
  if (error) return <Page><ErrorState error={error} onRetry={reload} /></Page>;
  const s = data.stats;
  const maxMonth = Math.max(1, ...data.monthly.map((m) => m.candidates + m.recruiters + m.applications));
  const totalApps = Math.max(1, Object.values(data.applicationsByStatus).reduce((a, b) => a + b, 0));
  const maxSkill = Math.max(1, ...data.topSkills.map((t) => t.jobs));

  return (
    <Page>
      <PageHeader eyebrow="Administration" title="Platform overview" subtitle="Live data from the SkillUp database."
        actions={s.pendingRecruiters > 0 && <Link className="sk-btn coral" to="/admin/verifications"><ShieldCheck size={16} />{s.pendingRecruiters} recruiter(s) to verify</Link>} />
      <div className="sk-grid sk-grid-4">
        <StatCard icon={UsersRound} label="Candidates" value={s.candidates} />
        <StatCard icon={Building2} label="Active recruiters" value={s.recruiters} hint={`${s.companies} companies`} tone="peach" delay={0.05} />
        <StatCard icon={BriefcaseBusiness} label="Published jobs" value={s.publishedJobs} hint={`${s.totalJobs} in total`} tone="lavender" delay={0.1} />
        <StatCard icon={FileText} label="Applications" value={s.applications} tone="green" delay={0.15} />
      </div>
      <div className="sk-grid sk-grid-3">
        <StatCard icon={ScanText} label="CVs analysed by the ATS" value={s.cvAnalyses} tone="blue" />
        <StatCard icon={Fingerprint} label="GitHub passports" value={s.githubProfiles} tone="violet" delay={0.05} />
        <StatCard icon={Brain} label="Self-assessments completed" value={s.assessmentsCompleted} tone="peach" delay={0.1} />
      </div>
      <div className="sk-grid sk-grid-main">
        <div className="sk-stack">
          <Reveal><Card title="Activity over 6 months" subtitle="New candidates, recruiters and applications">
            <div className="sk-bars" style={{ height: 190 }}>
              {data.monthly.map((m) => {
                const total = m.candidates + m.recruiters + m.applications;
                return (
                  <div key={m.month} className="col" title={`${m.candidates} candidates · ${m.recruiters} recruiters · ${m.applications} applications`}>
                    <span className="num">{total || ""}</span>
                    <div style={{ width: "100%", maxWidth: 40, height: `${(total / maxMonth) * 100}%`, display: "flex", flexDirection: "column", borderRadius: 10, overflow: "hidden", minHeight: 4 }}>
                      <div style={{ flex: m.applications, background: "#8065DF" }} /><div style={{ flex: m.candidates, background: "#B49CF5" }} /><div style={{ flex: m.recruiters, background: "#F4A58C" }} />
                    </div>
                    <span className="lbl">{m.month}</span>
                  </div>
                );
              })}
            </div>
            <div className="lang-legend"><span><i style={{ background: "#8065DF" }} />Applications</span><span><i style={{ background: "#B49CF5" }} />Candidates</span><span><i style={{ background: "#F4A58C" }} />Recruiters</span></div>
          </Card></Reveal>
          <Reveal><Card title="Most requested skills" subtitle="In published job offers">
            {data.topSkills.length === 0 ? <p className="sk-muted sk-small">No published offers yet.</p> :
              <div className="sk-stack" style={{ gap: 10 }}>{data.topSkills.map((t) => (
                <div key={t.skill}><div className="sk-between sk-small"><span>{t.skill}</span><b>{t.jobs}</b></div><ProgressBar value={(t.jobs / maxSkill) * 100} /></div>))}</div>}
          </Card></Reveal>
        </div>
        <div className="sk-stack">
          <Reveal><Card title="Applications by status">
            <div className="sk-stack" style={{ gap: 8 }}>{Object.entries(data.applicationsByStatus).map(([k, v]) => (
              <div key={k} className="sk-between"><StatusBadge status={k} /><span className="sk-small"><b>{v}</b> · {Math.round((v / totalApps) * 100)}%</span></div>))}</div>
          </Card></Reveal>
          <Reveal><Card title="Pending verifications" action={<Link className="sk-link sk-small" to="/admin/verifications">Open</Link>}>
            {data.pendingVerifications.length === 0 ? <p className="sk-muted sk-small">Nothing to review 🎉</p> :
              data.pendingVerifications.map((v) => (
                <div key={v.id} className="sk-list-item"><div className="sk-avatar">{initials(v.company.name)}</div>
                  <div><b className="sk-small">{v.recruiter.fullName}</b><div className="sk-muted sk-small">{v.company.name} · {formatDate(v.uploadedAt)}</div></div></div>))}
          </Card></Reveal>
          <Reveal><Card title="Newest accounts" action={<Link className="sk-link sk-small" to="/admin/users">All users</Link>}>
            {data.recentUsers.map((u) => (
              <div key={u.id} className="sk-list-item"><div className="sk-avatar">{initials(u.fullName)}</div>
                <div style={{ flex: 1 }}><b className="sk-small">{u.fullName}</b><div className="sk-muted sk-small">{label(u.role)} · {formatDate(u.createdAt)}</div></div>
                {!u.active && <StatusBadge status="PENDING" text="Inactive" />}</div>))}
          </Card></Reveal>
        </div>
      </div>
    </Page>
  );
}

export default AdminDashboard;
