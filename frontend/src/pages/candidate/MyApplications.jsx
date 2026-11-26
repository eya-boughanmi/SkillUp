import { useState } from "react";
import { Link } from "react-router";
import { motion, AnimatePresence } from "framer-motion";
import { FileText, ChevronDown } from "lucide-react";
import { api } from "../../services/api";
import {
  Page, PageHeader, Card, Loader, ErrorState, EmptyState, StatusBadge, Tabs, Button, formatDate, initials, useAsync, useAction,
} from "../../components/ui";
import "./candidate.css";

const STEPS = ["APPLIED", "IN_REVIEW", "SHORTLISTED", "INTERVIEW", "OFFERED", "HIRED"];
const GROUPS = {
  all: () => true,
  active: (a) => !["HIRED", "REJECTED", "WITHDRAWN"].includes(a.status),
  interview: (a) => ["INTERVIEW", "OFFERED"].includes(a.status),
  closed: (a) => ["HIRED", "REJECTED", "WITHDRAWN"].includes(a.status),
};

function MyApplications() {
  const { data, error, loading, reload, setData } = useAsync(() => api.get("/api/candidate/applications"));
  const [tab, setTab] = useState("all");
  const [openId, setOpenId] = useState(null);
  const [run, busy] = useAction();

  if (loading) return <Loader text="Loading your applications..." />;
  if (error) return <Page><ErrorState error={error} onRetry={reload} /></Page>;

  const withdraw = async (id) => {
    if (!window.confirm("Withdraw this application? The recruiter will be notified.")) return;
    const r = await run(() => api.post(`/api/candidate/applications/${id}/withdraw`), "Application withdrawn");
    if (r) setData((list) => list.map((a) => (a.id === id ? r : a)));
  };

  const list = data.filter(GROUPS[tab]);
  const count = (k) => data.filter(GROUPS[k]).length;

  return (
    <Page>
      <PageHeader eyebrow="Tracking" title="My applications" subtitle="Follow every step of your applications in real time." />
      <Tabs value={tab} onChange={setTab} tabs={[
        { value: "all", label: "All", count: count("all") }, { value: "active", label: "In progress", count: count("active") },
        { value: "interview", label: "Interviews & offers", count: count("interview") }, { value: "closed", label: "Closed", count: count("closed") },
      ]} />

      {list.length === 0 ? (
        <Card><EmptyState icon={FileText} title="Nothing here yet" text="Your applications will appear here." action={<Link className="sk-btn primary" to="/candidate/jobs">Browse jobs</Link>} /></Card>
      ) : list.map((a, i) => {
        const stepIndex = STEPS.indexOf(a.status);
        const rejected = a.status === "REJECTED" || a.status === "WITHDRAWN";
        const reached = rejected ? STEPS.indexOf(a.history.filter((h) => STEPS.includes(h.toStatus)).at(-1)?.toStatus || "APPLIED") : stepIndex;
        return (
          <motion.div key={a.id} className="sk-card hover" initial={{ opacity: 0, y: 14 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: i * 0.04 }}>
            <div className="app-row">
              <div className="sk-avatar">{initials(a.job.company?.name)}</div>
              <div style={{ minWidth: 0 }}>
                <Link to={`/candidate/jobs/${a.job.id}`} className="jobcard-title">{a.job.title}</Link>
                <div className="sk-muted sk-small">{a.job.company?.name} · applied {formatDate(a.appliedAt)}{a.cv ? ` · ${a.cv.filename}` : ""}</div>
              </div>
              <StatusBadge status={a.status} />
              <button className="sk-btn ghost icon" aria-label="Details" onClick={() => setOpenId(openId === a.id ? null : a.id)}>
                <motion.span animate={{ rotate: openId === a.id ? 180 : 0 }} style={{ display: "grid" }}><ChevronDown size={18} /></motion.span>
              </button>
            </div>
            <div className={`stepper ${rejected ? "rejected" : ""}`}>
              {STEPS.map((s, idx) => <span key={s} className={idx <= reached ? "on" : ""} title={s} />)}
            </div>
            <AnimatePresence>
              {openId === a.id && (
                <motion.div initial={{ height: 0, opacity: 0 }} animate={{ height: "auto", opacity: 1 }} exit={{ height: 0, opacity: 0 }} style={{ overflow: "hidden" }}>
                  <div className="sk-grid sk-grid-2" style={{ marginTop: 18 }}>
                    <div>
                      <div className="sk-strong sk-small" style={{ marginBottom: 10 }}>Timeline</div>
                      <ul className="sk-timeline">
                        {a.history.map((h, idx) => (
                          <li key={idx}><StatusBadge status={h.toStatus} /> <span className="sk-muted sk-small">{formatDate(h.changedAt, true)}</span></li>
                        ))}
                      </ul>
                    </div>
                    <div className="sk-stack" style={{ gap: 10 }}>
                      {a.matchSummary && <div><div className="sk-strong sk-small">ATS summary</div><div className="sk-small sk-muted">{a.matchSummary}</div></div>}
                      {a.missingSkills?.length > 0 && (
                        <div><div className="sk-strong sk-small" style={{ marginBottom: 6 }}>Skills to develop for this role</div>
                          <div className="sk-row" style={{ gap: 6 }}>{a.missingSkills.map((s) => <span key={s} className="sk-tag miss">{s}</span>)}</div></div>
                      )}
                      {a.canWithdraw && <div><Button variant="danger" size="sm" loading={busy} onClick={() => withdraw(a.id)}>Withdraw application</Button></div>}
                    </div>
                  </div>
                </motion.div>
              )}
            </AnimatePresence>
          </motion.div>
        );
      })}
    </Page>
  );
}

export default MyApplications;
