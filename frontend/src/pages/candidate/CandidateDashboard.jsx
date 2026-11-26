import { Link } from "react-router";
import { motion } from "framer-motion";
import { FileText, CalendarDays, Bookmark, Bell, ArrowUpRight, CheckCircle2, Circle, Fingerprint, Brain, Upload, Sparkles } from "lucide-react";
import { api } from "../../services/api";
import { useAuth } from "../../context/AuthContext";
import JobCard from "../../components/JobCard";
import {
  Page, PageHeader, StatCard, Card, Loader, ErrorState, EmptyState, ScoreRing, StatusBadge, formatDate,
  Reveal, ProgressBar, useAsync, useAction,
} from "../../components/ui";
import "./candidate.css";

function CandidateDashboard() {
  const { user } = useAuth();
  const { data, error, loading, reload, setData } = useAsync(() => api.get("/api/candidate/dashboard"));
  const [run] = useAction();

  const toggleSave = async (jobId) => {
    const r = await run(() => api.post(`/api/candidate/jobs/${jobId}/save`), "Saved jobs updated");
    if (!r) return;
    setData((d) => ({
      ...d,
      stats: { ...d.stats, savedJobs: d.stats.savedJobs + (r.saved ? 1 : -1) },
      recommendations: d.recommendations.map((x) => (x.job.id === jobId ? { ...x, saved: r.saved } : x)),
    }));
  };

  if (loading) return <Loader text="Preparing your dashboard..." />;
  if (error) return <Page><ErrorState error={error} onRetry={reload} /></Page>;

  const { stats, checklist, profileCompletion } = data;
  const firstName = (user?.fullName || "there").split(" ")[0];
  const next = checklist.find((c) => !c.done);

  return (
    <Page>
      <PageHeader eyebrow="Your career cockpit" title={`Hello ${firstName} 👋`}
        subtitle="Everything below comes from your real profile, applications and analyses."
        actions={<>
          <Link className="sk-btn primary" to="/candidate/jobs"><Sparkles size={16} /> Find matching jobs</Link>
          <Link className="sk-btn secondary" to="/candidate/profile"><Upload size={16} /> Update my CV</Link>
        </>}>
        <div className="cand-hero-ring">
          <ScoreRing score={profileCompletion} size={110} caption="profile" />
          {next && <div className="sk-small"><strong>Next step</strong><br />{next.label}</div>}
        </div>
      </PageHeader>

      <div className="sk-grid sk-grid-4">
        <StatCard icon={FileText} label="Applications sent" value={stats.applications} hint={`${stats.activeApplications} in progress`} tone="violet" />
        <StatCard icon={CalendarDays} label="Interviews & offers" value={stats.interviews} tone="peach" delay={0.05} />
        <StatCard icon={Bookmark} label="Saved jobs" value={stats.savedJobs} tone="lavender" delay={0.1} />
        <StatCard icon={Bell} label="Unread notifications" value={stats.unreadNotifications} tone="green" delay={0.15} />
      </div>

      <div className="sk-grid sk-grid-main">
        <div className="sk-stack">
          <Reveal>
            <Card title="Recommended for you" subtitle="Ranked by overlap between the required skills and your profile, CV and Skill Passport"
              action={<Link className="sk-link sk-small" to="/candidate/jobs">See all <ArrowUpRight size={13} /></Link>}>
              {data.recommendations.length === 0
                ? <EmptyState title="No open jobs yet" text="New offers will appear here as soon as recruiters publish them." />
                : <div className="sk-stack" style={{ gap: 14 }}>
                    {data.recommendations.map((r, i) => <JobCard key={r.job.id} item={r} index={i} to={`/candidate/jobs/${r.job.id}`} onToggleSave={toggleSave} />)}
                  </div>}
            </Card>
          </Reveal>

          <Reveal>
            <Card title="Recent applications" action={<Link className="sk-link sk-small" to="/candidate/applications">Track all</Link>}>
              {data.recentApplications.length === 0
                ? <EmptyState icon={FileText} title="No applications yet" text="Apply to an offer and follow every step here." />
                : data.recentApplications.map((a) => (
                  <div key={a.id} className="sk-list-item">
                    <div className="sk-avatar">{a.company.slice(0, 2).toUpperCase()}</div>
                    <div style={{ flex: 1, minWidth: 0 }}>
                      <div className="sk-strong">{a.jobTitle}</div>
                      <div className="sk-muted sk-small">{a.company} · {formatDate(a.appliedAt)}</div>
                    </div>
                    <StatusBadge status={a.status} />
                  </div>
                ))}
            </Card>
          </Reveal>
        </div>

        <div className="sk-stack">
          <Reveal>
            <Card title="Profile checklist" subtitle={`${checklist.filter((c) => c.done).length}/${checklist.length} completed`}>
              <ProgressBar value={profileCompletion} />
              <ul className="cand-checklist">
                {checklist.map((c, i) => (
                  <motion.li key={c.key} initial={{ opacity: 0, x: -8 }} animate={{ opacity: 1, x: 0 }} transition={{ delay: i * 0.04 }} className={c.done ? "done" : ""}>
                    {c.done ? <CheckCircle2 size={17} /> : <Circle size={17} />}{c.label}
                  </motion.li>
                ))}
              </ul>
            </Card>
          </Reveal>

          <Reveal>
            <Card hover title="CV analysis (ATS)">
              {data.cv ? (
                <div className="sk-row">
                  <ScoreRing score={data.cv.atsScore} size={84} caption="ATS" />
                  <div className="sk-small"><div className="sk-strong">{data.cv.filename}</div><div className="sk-muted">Analysed {formatDate(data.cv.analyzedAt)}</div>
                    <Link className="sk-link" to="/candidate/profile">See recommendations</Link></div>
                </div>
              ) : <div className="sk-small sk-muted">Upload a PDF CV to get an explainable ATS analysis.<br /><Link className="sk-link" to="/candidate/profile">Upload now</Link></div>}
            </Card>
          </Reveal>

          <Reveal>
            <div className="sk-card hover cand-feature passport">
              <Fingerprint size={26} />
              <h3>Digital Skill Passport</h3>
              {data.passport
                ? <p>{data.passport.skills} skills evidenced from GitHub <b>@{data.passport.username}</b> · {data.passport.sharingEnabled ? "Shared" : "Private"}</p>
                : <p>Turn your public GitHub projects into verifiable skill evidence.</p>}
              <Link className="sk-btn secondary sm" to="/candidate/passport">{data.passport ? "Open passport" : "Connect GitHub"}</Link>
            </div>
          </Reveal>

          <Reveal>
            <div className="sk-card hover cand-feature styles">
              <Brain size={26} />
              <h3>Working styles</h3>
              <p>{data.assessment?.status === "COMPLETED" ? `Completed ${formatDate(data.assessment.completedAt)} — private unless you share it.`
                : data.assessment?.status === "IN_PROGRESS" ? "You have an assessment in progress." : "A 5-minute, non-clinical self-reflection on how you like to work."}</p>
              <Link className="sk-btn secondary sm" to="/candidate/assessment">
                {data.assessment?.status === "IN_PROGRESS" ? "Resume" : data.assessment ? "View results" : "Start"}
              </Link>
            </div>
          </Reveal>
        </div>
      </div>
    </Page>
  );
}

export default CandidateDashboard;
