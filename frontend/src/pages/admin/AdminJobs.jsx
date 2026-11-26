import { useState } from "react";
import { Lock, Archive, Send } from "lucide-react";
import { api, qs } from "../../services/api";
import {
  Page, PageHeader, Card, Loader, ErrorState, EmptyState, Button, Tabs, StatusBadge, formatDate, scoreColor, label, useAsync, useAction,
} from "../../components/ui";

function AdminJobs() {
  const [tab, setTab] = useState("jobs");
  const [status, setStatus] = useState("");
  const [page, setPage] = useState(0);
  const jobs = useAsync(() => (tab === "jobs" ? api.get(`/api/admin/jobs${qs({ status, page })}`) : Promise.resolve(null)), [tab, status, page]);
  const apps = useAsync(() => (tab === "applications" ? api.get(`/api/admin/applications?page=${page}`) : Promise.resolve(null)), [tab, page]);
  const [run] = useAction();

  const moderate = async (job, action) => {
    if (action === "archive" && !window.confirm("Archive this offer? The company will be notified.")) return;
    const r = await run(() => api.post(`/api/admin/jobs/${job.id}/status`, { action }), "Offer updated");
    if (r) jobs.reload();
  };
  const current = tab === "jobs" ? jobs : apps;

  return (
    <Page>
      <PageHeader eyebrow="Moderation" title="Jobs & applications" subtitle="Monitor every offer and application on the platform." />
      <div className="sk-between">
        <Tabs value={tab} onChange={(v) => { setTab(v); setPage(0); }} tabs={[{ value: "jobs", label: "Job offers" }, { value: "applications", label: "Applications" }]} />
        {tab === "jobs" && <select className="sk-select" style={{ width: 180 }} value={status} onChange={(e) => { setStatus(e.target.value); setPage(0); }} aria-label="Status">
          <option value="">All statuses</option>{["DRAFT", "PUBLISHED", "CLOSED", "ARCHIVED"].map((s) => <option key={s} value={s}>{label(s)}</option>)}</select>}
      </div>
      {current.loading && <Loader />}
      {current.error && <ErrorState error={current.error} onRetry={current.reload} />}
      {tab === "jobs" && jobs.data && (jobs.data.items.length === 0 ? <Card><EmptyState title="No offers" /></Card> : <Card><div className="sk-table-wrap"><table className="sk-table">
        <thead><tr><th>Offer</th><th>Company</th><th>Applicants</th><th>Created</th><th>Status</th><th /></tr></thead>
        <tbody>{jobs.data.items.map((j) => (
          <tr key={j.id}><td><b>{j.title}</b><div className="sk-muted sk-small">{j.remote ? "Remote" : j.location} · {label(j.contractType)}</div></td>
            <td>{j.company?.name}</td><td>{j.applicantsCount}</td><td className="sk-small">{formatDate(j.createdAt)}</td><td><StatusBadge status={j.status} /></td>
            <td><div className="sk-row" style={{ gap: 4, flexWrap: "nowrap" }}>
              {j.status === "PUBLISHED" && <Button size="sm" variant="soft" icon={Lock} onClick={() => moderate(j, "close")}>Close</Button>}
              {j.status === "CLOSED" && <Button size="sm" variant="soft" icon={Send} onClick={() => moderate(j, "reopen")}>Re-open</Button>}
              {j.status !== "ARCHIVED" && <Button size="sm" variant="ghost" icon={Archive} onClick={() => moderate(j, "archive")}>Archive</Button>}
            </div></td></tr>))}</tbody></table></div></Card>)}
      {tab === "applications" && apps.data && (apps.data.items.length === 0 ? <Card><EmptyState title="No applications" /></Card> : <Card><div className="sk-table-wrap"><table className="sk-table">
        <thead><tr><th>Candidate</th><th>Offer</th><th>Company</th><th>ATS</th><th>Status</th><th>Applied</th></tr></thead>
        <tbody>{apps.data.items.map((a) => (
          <tr key={a.id}><td><b>{a.candidateName}</b></td><td>{a.jobTitle}</td><td>{a.company}</td>
            <td><b style={{ color: scoreColor(a.matchScore) }}>{a.matchScore == null ? "—" : `${Math.round(a.matchScore)}%`}</b></td>
            <td><StatusBadge status={a.status} /></td><td className="sk-small">{formatDate(a.appliedAt)}</td></tr>))}</tbody></table></div></Card>)}
      {current.data?.totalPages > 1 && <div className="sk-row" style={{ justifyContent: "center" }}>
        <Button size="sm" variant="secondary" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</Button>
        <span className="sk-small sk-muted">Page {page + 1} / {current.data.totalPages}</span>
        <Button size="sm" variant="secondary" disabled={page + 1 >= current.data.totalPages} onClick={() => setPage(page + 1)}>Next</Button></div>}
    </Page>
  );
}

export default AdminJobs;
