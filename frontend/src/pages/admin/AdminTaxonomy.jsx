import { useState } from "react";
import { Plus, Pencil, Trash2, Search } from "lucide-react";
import { api } from "../../services/api";
import { Page, PageHeader, Card, Loader, ErrorState, Button, Modal, Field, Badge, useAsync, useAction } from "../../components/ui";

const CATEGORIES = ["LANGUAGE", "FRAMEWORK", "DATABASE", "TOOL", "CLOUD", "SOFT", "OTHER"];

function AdminTaxonomy() {
  const cats = useAsync(() => api.get("/api/admin/categories"));
  const skills = useAsync(() => api.get("/api/admin/skills"));
  const [catName, setCatName] = useState("");
  const [editCat, setEditCat] = useState(null);
  const [skill, setSkill] = useState(null);
  const [filter, setFilter] = useState("");
  const [run, busy] = useAction();

  const saveCat = async (id, name) => {
    const r = await run(() => (id ? api.put(`/api/admin/categories/${id}`, { name }) : api.post("/api/admin/categories", { name })), "Category saved");
    if (r) { cats.setData(r); setCatName(""); setEditCat(null); }
  };
  const delCat = async (c) => {
    if (!window.confirm(`Delete category "${c.name}"?`)) return;
    const r = await run(() => api.del(`/api/admin/categories/${c.id}`), "Category deleted");
    if (r) cats.setData(r);
  };
  const saveSkill = async (e) => {
    e.preventDefault();
    const body = { name: skill.name, category: skill.category, aliases: skill.aliases };
    const r = await run(() => (skill.id ? api.put(`/api/admin/skills/${skill.id}`, body) : api.post("/api/admin/skills", body)), "Skill saved");
    if (r) { skills.setData(r); setSkill(null); }
  };
  const delSkill = async (s) => {
    if (!window.confirm(`Delete skill "${s.name}"?`)) return;
    const r = await run(() => api.del(`/api/admin/skills/${s.id}`), "Skill deleted");
    if (r) skills.setData(r);
  };
  const visible = (skills.data || []).filter((s) => !filter || s.name.toLowerCase().includes(filter.toLowerCase()) || (s.aliases || "").includes(filter.toLowerCase()));

  return (
    <Page>
      <PageHeader eyebrow="Reference data" title="Categories & skills"
        subtitle="The skills dictionary (with aliases) powers CV detection, job matching and the Skill Passport." />
      <div className="sk-grid sk-grid-main">
        <Card title={`Skills dictionary (${skills.data?.length || 0})`} action={<Button size="sm" icon={Plus} onClick={() => setSkill({ name: "", category: "OTHER", aliases: "" })}>New skill</Button>}>
          {skills.loading ? <Loader /> : skills.error ? <ErrorState error={skills.error} onRetry={skills.reload} /> : <>
            <div style={{ position: "relative", marginBottom: 12 }}><Search size={16} style={{ position: "absolute", left: 12, top: 13, color: "#A3A1B1" }} />
              <input className="sk-input" style={{ paddingLeft: 36 }} placeholder="Filter skills" value={filter} onChange={(e) => setFilter(e.target.value)} /></div>
            <div className="sk-table-wrap" style={{ maxHeight: 560, overflowY: "auto" }}><table className="sk-table">
              <thead><tr><th>Skill</th><th>Category</th><th>Aliases (ATS)</th><th>Jobs</th><th>Profiles</th><th /></tr></thead>
              <tbody>{visible.map((s) => (
                <tr key={s.id}><td><b>{s.name}</b></td><td><Badge tone="violet">{s.category || "OTHER"}</Badge></td>
                  <td className="sk-small sk-muted" style={{ maxWidth: 260 }}>{s.aliases || "—"}</td><td>{s.jobs}</td><td>{s.candidates}</td>
                  <td><div className="sk-row" style={{ gap: 2, flexWrap: "nowrap" }}>
                    <button className="sk-btn ghost icon sm" aria-label="Edit" onClick={() => setSkill({ ...s, aliases: s.aliases || "" })}><Pencil size={15} /></button>
                    <button className="sk-btn ghost icon sm" aria-label="Delete" disabled={s.jobs > 0 || s.candidates > 0} title={s.jobs || s.candidates ? "In use" : "Delete"} onClick={() => delSkill(s)}><Trash2 size={15} /></button>
                  </div></td></tr>))}</tbody></table></div>
          </>}
        </Card>
        <Card title="Job categories">
          {cats.loading ? <Loader /> : cats.error ? <ErrorState error={cats.error} onRetry={cats.reload} /> : <>
            {cats.data.map((c) => (
              <div key={c.id} className="sk-list-item">
                {editCat?.id === c.id
                  ? <form className="sk-row" style={{ flex: 1 }} onSubmit={(e) => { e.preventDefault(); saveCat(c.id, editCat.name); }}>
                      <input className="sk-input" style={{ flex: 1 }} value={editCat.name} onChange={(e) => setEditCat({ ...editCat, name: e.target.value })} autoFocus />
                      <Button size="sm" type="submit" loading={busy}>Save</Button></form>
                  : <><div style={{ flex: 1 }}><b className="sk-small">{c.name}</b><div className="sk-muted sk-small">{c.jobs} job(s)</div></div>
                      <button className="sk-btn ghost icon sm" aria-label="Rename" onClick={() => setEditCat({ id: c.id, name: c.name })}><Pencil size={15} /></button>
                      <button className="sk-btn ghost icon sm" aria-label="Delete" disabled={c.jobs > 0} onClick={() => delCat(c)}><Trash2 size={15} /></button></>}
              </div>
            ))}
            <form className="sk-row" style={{ marginTop: 12 }} onSubmit={(e) => { e.preventDefault(); saveCat(null, catName); }}>
              <input className="sk-input" style={{ flex: 1 }} placeholder="New category" value={catName} onChange={(e) => setCatName(e.target.value)} required />
              <Button size="sm" icon={Plus} type="submit" loading={busy}>Add</Button>
            </form>
          </>}
        </Card>
      </div>
      <Modal open={!!skill} onClose={() => setSkill(null)} title={skill?.id ? "Edit skill" : "New skill"}>
        {skill && <form className="sk-stack" style={{ gap: 12 }} onSubmit={saveSkill}>
          <Field label="Name"><input className="sk-input" value={skill.name} onChange={(e) => setSkill({ ...skill, name: e.target.value })} required maxLength={100} /></Field>
          <Field label="Category"><select className="sk-select" value={skill.category} onChange={(e) => setSkill({ ...skill, category: e.target.value })}>{CATEGORIES.map((c) => <option key={c}>{c}</option>)}</select></Field>
          <Field label="Aliases" hint="Comma-separated synonyms detected in CVs, e.g. 'reactjs, react.js'."><input className="sk-input" value={skill.aliases} onChange={(e) => setSkill({ ...skill, aliases: e.target.value })} maxLength={500} /></Field>
          <div className="sk-row" style={{ justifyContent: "flex-end" }}><Button type="button" variant="ghost" onClick={() => setSkill(null)}>Cancel</Button><Button type="submit" loading={busy}>Save</Button></div>
        </form>}
      </Modal>
    </Page>
  );
}

export default AdminTaxonomy;
