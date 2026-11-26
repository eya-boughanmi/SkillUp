import { useState } from "react";
import { motion } from "framer-motion";
import { FileText, Check, X, ShieldCheck, Globe } from "lucide-react";
import { api, openPdf } from "../../services/api";
import {
  Page, PageHeader, Card, Loader, ErrorState, EmptyState, Button, Modal, Field, Tabs, StatusBadge, Badge, formatDate, initials, useAsync, useAction,
} from "../../components/ui";

function AdminVerifications() {
  const [status, setStatus] = useState("PENDING");
  const { data, error, loading, reload } = useAsync(() => api.get(`/api/admin/verifications${status ? `?status=${status}` : ""}`), [status]);
  const [rejecting, setRejecting] = useState(null);
  const [reason, setReason] = useState("");
  const [run, busy] = useAction();

  const review = async (doc, approve) => {
    const r = await run(() => api.post(`/api/admin/verifications/${doc.id}/review`, { approve, reason }), approve ? "Recruiter approved and notified" : "Request rejected");
    if (r) { setRejecting(null); setReason(""); reload(); }
  };

  return (
    <Page>
      <PageHeader eyebrow="Trust & safety" title="Recruiter verification" subtitle="Check each company authorisation document before activating a recruiter account." />
      <Tabs value={status} onChange={setStatus} tabs={[{ value: "PENDING", label: "Pending" }, { value: "APPROVED", label: "Approved" }, { value: "REJECTED", label: "Rejected" }, { value: "", label: "All" }]} />
      {loading && <Loader />}
      {error && <ErrorState error={error} onRetry={reload} />}
      {data && (data.length === 0 ? <Card><EmptyState icon={ShieldCheck} title="Nothing to review" text="New recruiter requests will appear here." /></Card> :
        <div className="sk-grid sk-grid-2">
          {data.map((d, i) => (
            <motion.div key={d.id} className="sk-card hover" initial={{ opacity: 0, y: 14 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: i * 0.05 }}>
              <div className="sk-between" style={{ alignItems: "flex-start" }}>
                <div className="sk-row" style={{ flexWrap: "nowrap" }}><div className="sk-avatar">{initials(d.company.name)}</div>
                  <div><b>{d.company.name}</b><div className="sk-muted sk-small">{d.company.address}</div></div></div>
                <StatusBadge status={d.status} />
              </div>
              <dl className="sk-kv" style={{ marginTop: 14 }}>
                <dt>Recruiter</dt><dd>{d.recruiter.fullName} · {d.recruiter.jobTitle}</dd>
                <dt>Email</dt><dd>{d.recruiter.email}</dd>
                <dt>Account</dt><dd>{{ PENDING: <Badge tone="amber">PENDING</Badge>, ACTIVE: <Badge tone="green">ACTIVE</Badge>, REJECTED: <Badge tone="red">REJECTED</Badge>,
                  DEACTIVATED: <Badge tone="gray">DEACTIVATED</Badge> }[d.recruiter.status] || d.recruiter.status}</dd>
                <dt>Phone</dt><dd>{d.recruiter.phone}</dd>
                <dt>Submitted</dt><dd>{formatDate(d.uploadedAt, true)}</dd>
                {d.reviewedAt && <><dt>Reviewed</dt><dd>{formatDate(d.reviewedAt, true)} by {d.reviewedBy}</dd></>}
                {d.rejectionReason && <><dt>Reason</dt><dd>{d.rejectionReason}</dd></>}
              </dl>
              <div className="sk-row" style={{ marginTop: 14 }}>
                <Button size="sm" variant="secondary" icon={FileText} onClick={() => run(() => openPdf(`/api/admin/verifications/${d.id}/document`))}>View document</Button>
                {d.company.website && <a className="sk-btn ghost sm" href={d.company.website} target="_blank" rel="noreferrer"><Globe size={15} />Website</a>}
                {d.status !== "APPROVED" && <Button size="sm" icon={Check} loading={busy} onClick={() => review(d, true)}>Approve</Button>}
                {d.status === "PENDING" && <Button size="sm" variant="danger" icon={X} onClick={() => setRejecting(d)}>Reject</Button>}
              </div>
            </motion.div>
          ))}
        </div>)}
      <Modal open={!!rejecting} onClose={() => setRejecting(null)} title="Reject this request" subtitle={rejecting?.company.name}>
        <div className="sk-stack" style={{ gap: 12 }}>
          <Field label="Reason (sent to the recruiter)"><textarea className="sk-textarea" maxLength={500} value={reason} onChange={(e) => setReason(e.target.value)} placeholder="e.g. The document does not mention the company name." /></Field>
          <div className="sk-row" style={{ justifyContent: "flex-end" }}><Button variant="ghost" onClick={() => setRejecting(null)}>Cancel</Button>
            <Button variant="danger" disabled={!reason.trim()} loading={busy} onClick={() => review(rejecting, false)}>Reject request</Button></div>
        </div>
      </Modal>
    </Page>
  );
}

export default AdminVerifications;
