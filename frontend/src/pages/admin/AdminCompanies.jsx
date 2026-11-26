import { useState } from "react";
import { Search, Pencil } from "lucide-react";
import { api, qs } from "../../services/api";
import { Page, PageHeader, Card, Loader, ErrorState, EmptyState, Button, Modal, Field, initials, useAsync, useAction, useToast } from "../../components/ui";
import { urlError } from "../../utils/validation";

function AdminCompanies() {
  const [q, setQ] = useState("");
  const [query, setQuery] = useState("");
  const { data, error, loading, reload } = useAsync(() => api.get(`/api/admin/companies${qs({ q: query })}`), [query]);
  const [edit, setEdit] = useState(null);
  const [run, busy] = useAction();
  const { notify } = useToast();
  const set = (k) => (e) => setEdit({ ...edit, [k]: e.target.value });

  const save = async (e) => {
    e.preventDefault();
    const err = urlError(edit.website, { label: "Website" });
    if (err) return notify(err, "error");
    const { id, ...body } = edit;
    const r = await run(() => api.put(`/api/admin/companies/${id}`, body), "Company updated");
    if (r) { setEdit(null); reload(); }
  };

  return (
    <Page>
      <PageHeader eyebrow="Employers" title="Companies" subtitle="All companies registered by recruiters." />
      <form className="sk-row" onSubmit={(e) => { e.preventDefault(); setQuery(q); }}>
        <div style={{ position: "relative" }}><Search size={16} style={{ position: "absolute", left: 12, top: 13, color: "#A3A1B1" }} />
          <input className="sk-input" style={{ paddingLeft: 36, width: 280 }} placeholder="Company name" value={q} onChange={(e) => setQ(e.target.value)} /></div>
        <Button type="submit" variant="secondary">Search</Button>
      </form>
      {loading && <Loader />}
      {error && <ErrorState error={error} onRetry={reload} />}
      {data && (data.items.length === 0 ? <Card><EmptyState title="No companies" /></Card> : <Card><div className="sk-table-wrap"><table className="sk-table">
        <thead><tr><th>Company</th><th>Industry</th><th>Recruiters</th><th>Published jobs</th><th>Applications</th><th /></tr></thead>
        <tbody>{data.items.map(({ company: c, recruiters, publishedJobs, applications }) => (
          <tr key={c.id}>
            <td><div className="sk-row" style={{ flexWrap: "nowrap" }}><div className="sk-avatar">{initials(c.name)}</div><div><b>{c.name}</b><div className="sk-muted sk-small">{c.city || c.address}</div></div></div></td>
            <td className="sk-small">{c.industry || "—"}</td><td>{recruiters}</td><td>{publishedJobs}</td><td>{applications}</td>
            <td><Button size="sm" variant="ghost" icon={Pencil} onClick={() => setEdit({ id: c.id, name: c.name || "", address: c.address || "", website: c.website || "",
              description: c.description || "", industry: c.industry || "", logoUrl: c.logoUrl || "", city: c.city || "", country: c.country || "", companySize: c.companySize || "" })}>Edit</Button></td>
          </tr>))}</tbody></table></div></Card>)}
      <Modal open={!!edit} onClose={() => setEdit(null)} title="Edit company">
        {edit && <form className="sk-form-grid" onSubmit={save}>
          <Field label="Name"><input className="sk-input" value={edit.name} onChange={set("name")} required /></Field>
          <Field label="Industry"><input className="sk-input" value={edit.industry} onChange={set("industry")} /></Field>
          <Field label="Address" full><input className="sk-input" value={edit.address} onChange={set("address")} required /></Field>
          <Field label="Website"><input className="sk-input" value={edit.website} onChange={set("website")} /></Field>
          <Field label="City"><input className="sk-input" value={edit.city} onChange={set("city")} /></Field>
          <Field label="Description" full><textarea className="sk-textarea" value={edit.description} onChange={set("description")} /></Field>
          <div className="full sk-row" style={{ justifyContent: "flex-end" }}><Button type="button" variant="ghost" onClick={() => setEdit(null)}>Cancel</Button><Button type="submit" loading={busy}>Save</Button></div>
        </form>}
      </Modal>
    </Page>
  );
}

export default AdminCompanies;
