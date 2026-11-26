import { useState } from "react";
import { Link } from "react-router";
import { Search, UserCheck, UserX, Eye } from "lucide-react";
import { api, qs } from "../../services/api";
import {
  Page, PageHeader, Card, Loader, ErrorState, EmptyState, Button, Modal, Tabs, Badge, StatusBadge, formatDate, initials, label, useAsync, useAction,
} from "../../components/ui";

const RECRUITER_TONES = { PENDING: ["amber", "Pending approval"], ACTIVE: ["green", "Approved"], REJECTED: ["red", "Rejected"], DEACTIVATED: ["gray", "Deactivated"] };

function RecruiterStatusBadge({ status }) {
  const [tone, text] = RECRUITER_TONES[status] || ["gray", status];
  return <Badge tone={tone}>{text}</Badge>;
}

function AdminUsers() {
  const [role, setRole] = useState("");
  const [q, setQ] = useState("");
  const [query, setQuery] = useState("");
  const [page, setPage] = useState(0);
  const [detail, setDetail] = useState(null);
  const { data, error, loading, reload, setData } = useAsync(() => api.get(`/api/admin/users${qs({ role, q: query, page, size: 15 })}`), [role, query, page]);
  const [run, busy] = useAction();

  const toggle = async (u) => {
    if (u.active && !window.confirm(`Deactivate ${u.fullName}? They will be signed out immediately. No data is deleted.`)) return;
    const r = await run(() => api.put(`/api/admin/users/${u.id}/active`, { active: !u.active }), u.active ? "Account deactivated" : "Account activated");
    if (r) setData((d) => ({ ...d, items: d.items.map((x) => (x.id === u.id ? r : x)) }));
  };
  const open = async (u) => { const r = await run(() => api.get(`/api/admin/users/${u.id}`)); if (r) setDetail(r); };

  return (
    <Page>
      <PageHeader eyebrow="Accounts" title="Users" subtitle="Deactivation is a soft delete: the account is blocked and all records are preserved." />
      <div className="sk-between">
        <Tabs value={role} onChange={(v) => { setRole(v); setPage(0); }} tabs={[{ value: "", label: "All" }, { value: "CANDIDATE", label: "Candidates" }, { value: "RECRUITER", label: "Recruiters" }, { value: "ADMIN", label: "Admins" }]} />
        <form className="sk-row" onSubmit={(e) => { e.preventDefault(); setQuery(q); setPage(0); }}>
          <div style={{ position: "relative" }}><Search size={16} style={{ position: "absolute", left: 12, top: 13, color: "#A3A1B1" }} />
            <input className="sk-input" style={{ paddingLeft: 36, width: 260 }} placeholder="Name or email" value={q} onChange={(e) => setQ(e.target.value)} /></div>
          <Button type="submit" variant="secondary">Search</Button>
        </form>
      </div>
      {loading && <Loader />}
      {error && <ErrorState error={error} onRetry={reload} />}
      {data && (data.items.length === 0 ? <Card><EmptyState title="No users found" /></Card> : <Card>
        <div className="sk-table-wrap"><table className="sk-table">
          <thead><tr><th>User</th><th>Role</th><th>Company</th><th>Joined</th><th>Last login</th><th>Status</th><th /></tr></thead>
          <tbody>{data.items.map((u) => (
            <tr key={u.id}>
              <td><div className="sk-row" style={{ flexWrap: "nowrap" }}><div className="sk-avatar">{initials(u.fullName)}</div><div><b>{u.fullName}</b><div className="sk-muted sk-small">{u.email}</div></div></div></td>
              <td><Badge tone={u.role === "ADMIN" ? "peach" : u.role === "RECRUITER" ? "blue" : "violet"}>{label(u.role)}</Badge></td>
              <td className="sk-small">{u.companyName || "—"}</td>
              <td className="sk-small">{formatDate(u.createdAt)}</td>
              <td className="sk-small">{formatDate(u.lastLoginAt)}</td>
              <td><div className="sk-row" style={{ gap: 4 }}>{u.active ? <Badge tone="green">Active</Badge> : <Badge tone="gray">Inactive</Badge>}
                {u.recruiterStatus && <RecruiterStatusBadge status={u.recruiterStatus} />}</div></td>
              <td><div className="sk-row" style={{ gap: 4, flexWrap: "nowrap" }}>
                <button className="sk-btn ghost icon sm" aria-label="Details" onClick={() => open(u)}><Eye size={15} /></button>
                {/* Un recruteur en attente ou refusé ne s'active que par l'approbation de sa demande (Verifications) */}
                {u.recruiterStatus === "PENDING" || u.recruiterStatus === "REJECTED"
                  ? <Link className="sk-btn soft sm" to="/admin/verifications">Review request</Link>
                  : <Button size="sm" variant={u.active ? "danger" : "soft"} icon={u.active ? UserX : UserCheck} loading={busy} onClick={() => toggle(u)}>{u.active ? "Deactivate" : "Activate"}</Button>}
              </div></td>
            </tr>))}</tbody>
        </table></div>
        {data.totalPages > 1 && <div className="sk-row" style={{ justifyContent: "center", marginTop: 14 }}>
          <Button size="sm" variant="secondary" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</Button>
          <span className="sk-small sk-muted">Page {page + 1} / {data.totalPages}</span>
          <Button size="sm" variant="secondary" disabled={page + 1 >= data.totalPages} onClick={() => setPage(page + 1)}>Next</Button></div>}
      </Card>)}
      <Modal open={!!detail} onClose={() => setDetail(null)} title={detail?.user.fullName} subtitle={detail?.user.email}>
        {detail && <div className="sk-stack" style={{ gap: 12 }}>
          <dl className="sk-kv"><dt>Role</dt><dd>{label(detail.user.role)}</dd><dt>Joined</dt><dd>{formatDate(detail.user.createdAt, true)}</dd>
            {detail.candidate && <><dt>Education</dt><dd>{label(detail.candidate.educationLevel)} · {detail.candidate.fieldOfStudy}</dd><dt>University</dt><dd>{detail.candidate.university}</dd>
              <dt>Applications</dt><dd>{detail.applications}</dd><dt>Skills</dt><dd>{detail.candidate.skills.join(", ") || "—"}</dd></>}
            {detail.recruiter && <><dt>Company</dt><dd>{detail.recruiter.company.name}</dd><dt>Job title</dt><dd>{detail.recruiter.jobTitle}</dd><dt>Phone</dt><dd>{detail.recruiter.phone}</dd></>}
          </dl>
          {detail.documents?.map((d) => <div key={d.id} className="sk-between sk-small"><span>{d.originalFilename}</span><StatusBadge status={d.status} /></div>)}
        </div>}
      </Modal>
    </Page>
  );
}

export default AdminUsers;
