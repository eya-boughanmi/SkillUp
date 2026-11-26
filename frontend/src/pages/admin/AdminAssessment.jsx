import { useState } from "react";
import { Plus, Pencil, Trash2 } from "lucide-react";
import { api } from "../../services/api";
import {
  Page, PageHeader, Card, Loader, ErrorState, Button, Modal, Field, Tabs, Toggle, Badge, StatusBadge, Alert, formatDate, useAsync, useAction,
} from "../../components/ui";

const DEFAULT_OPTIONS = [["Strongly disagree", 1], ["Disagree", 2], ["Neutral", 3], ["Agree", 4], ["Strongly agree", 5]].map(([label, score]) => ({ label, score }));

function AdminAssessment() {
  const [tab, setTab] = useState("questions");
  const { data, error, loading, reload, setData } = useAsync(() => api.get("/api/admin/assessment"));
  const results = useAsync(() => (tab === "results" ? api.get("/api/admin/assessment/results") : Promise.resolve(null)), [tab]);
  const [question, setQuestion] = useState(null);
  const [dimension, setDimension] = useState(null);
  const [run, busy] = useAction();

  if (loading) return <Loader />;
  if (error) return <Page><ErrorState error={error} onRetry={reload} /></Page>;
  const testId = data.testId;
  const dimName = Object.fromEntries((data.dimensions || []).map((d) => [d.code, d.name]));

  const saveQuestion = async (e) => {
    e.preventDefault();
    const body = { text: question.text, dimension: question.dimension, displayOrder: question.displayOrder ? Number(question.displayOrder) : null,
      active: question.active, reverseScored: question.reverseScored, options: question.options.map((o) => ({ label: o.label, score: Number(o.score) })) };
    const r = await run(() => (question.id ? api.put(`/api/admin/assessment/tests/${testId}/questions/${question.id}`, body)
      : api.post(`/api/admin/assessment/tests/${testId}/questions`, body)), "Question saved");
    if (r) { setData(r); setQuestion(null); }
  };
  const toggleQuestion = async (q) => {
    const r = await run(() => api.put(`/api/admin/assessment/questions/${q.id}/active`, { active: !q.active }), q.active ? "Question deactivated" : "Question activated");
    if (r) setData(r);
  };
  const saveDimension = async (e) => {
    e.preventDefault();
    const { id, ...body } = dimension;
    body.displayOrder = Number(body.displayOrder) || 0;
    const r = await run(() => (id ? api.put(`/api/admin/assessment/tests/${testId}/dimensions/${id}`, body)
      : api.post(`/api/admin/assessment/tests/${testId}/dimensions`, body)), "Dimension saved");
    if (r) { setData(r); setDimension(null); }
  };
  const deleteResult = async (id) => {
    if (!window.confirm("Delete this result permanently?")) return;
    const ok = await run(() => api.del(`/api/admin/assessment/results/${id}`).then(() => true), "Result deleted");
    if (ok) results.reload();
  };

  return (
    <Page>
      <PageHeader eyebrow="Self-assessment" title={data.tests?.[0]?.title || "Assessment"}
        subtitle={`${data.stats.completed} completed · ${data.stats.inProgress} in progress. Questions are stored in the database — never hard-coded in the UI.`} />
      <Alert type="info">Keep statements neutral and non-clinical. Prefer deactivating a question over editing its meaning once candidates have answered it.</Alert>
      <Tabs value={tab} onChange={setTab} tabs={[{ value: "questions", label: "Questions", count: data.questions?.length }, { value: "dimensions", label: "Dimensions", count: data.dimensions?.length }, { value: "results", label: "Results" }]} />

      {tab === "questions" && (
        <Card action={<Button size="sm" icon={Plus} onClick={() => setQuestion({ text: "", dimension: data.dimensions[0]?.code || "", active: true, reverseScored: false, displayOrder: "", options: DEFAULT_OPTIONS })}>New question</Button>}
          title="Questions">
          <div className="sk-table-wrap"><table className="sk-table">
            <thead><tr><th>#</th><th>Statement</th><th>Dimension</th><th>Scoring</th><th>Active</th><th /></tr></thead>
            <tbody>{data.questions.map((q) => (
              <tr key={q.id} style={{ opacity: q.active ? 1 : 0.5 }}><td>{q.displayOrder}</td><td>{q.text}</td><td><Badge tone="violet">{dimName[q.dimension] || q.dimension}</Badge></td>
                <td className="sk-small">{q.reverseScored ? "Reversed" : "Direct"} · {q.options.length} options</td>
                <td><Toggle on={q.active} label="Active" onChange={() => toggleQuestion(q)} /></td>
                <td><button className="sk-btn ghost icon sm" aria-label="Edit" onClick={() => setQuestion({ ...q })}><Pencil size={15} /></button></td></tr>))}</tbody>
          </table></div>
        </Card>
      )}

      {tab === "dimensions" && (
        <Card title="Dimensions" action={<Button size="sm" icon={Plus} onClick={() => setDimension({ code: "", name: "", description: "", lowLabel: "", highLabel: "", highText: "", lowText: "", environmentHigh: "", environmentLow: "", developmentTip: "", displayOrder: data.dimensions.length + 1, active: true })}>New dimension</Button>}>
          <div className="sk-grid sk-grid-2">{data.dimensions.map((d) => (
            <div key={d.id} className="criterion">
              <div className="head"><b>{d.name}</b><div className="sk-row" style={{ gap: 4 }}>{!d.active && <Badge tone="gray">inactive</Badge>}
                <button className="sk-btn ghost icon sm" aria-label="Edit" onClick={() => setDimension({ ...d })}><Pencil size={15} /></button></div></div>
              <div className="sk-small sk-muted">{d.code} · {d.lowLabel} ↔ {d.highLabel}</div><p>{d.description}</p>
            </div>))}</div>
        </Card>
      )}

      {tab === "results" && (
        <Card title="Results" subtitle="Administrators see metadata only; reports belong to candidates.">
          {results.loading ? <Loader /> : results.data && <div className="sk-table-wrap"><table className="sk-table">
            <thead><tr><th>Candidate</th><th>Status</th><th>Consent</th><th>Completed</th><th /></tr></thead>
            <tbody>{results.data.items.map((r) => (
              <tr key={r.id}><td>{r.candidate}</td><td><StatusBadge status={r.status} /></td><td className="sk-small">{formatDate(r.consentGivenAt, true)}</td>
                <td className="sk-small">{formatDate(r.completedAt, true)}</td>
                <td><button className="sk-btn ghost icon sm" aria-label="Delete" onClick={() => deleteResult(r.id)}><Trash2 size={15} /></button></td></tr>))}</tbody>
          </table></div>}
        </Card>
      )}

      <Modal wide open={!!question} onClose={() => setQuestion(null)} title={question?.id ? "Edit question" : "New question"}>
        {question && <form className="sk-form-grid" onSubmit={saveQuestion}>
          <Field label="Statement" full><textarea className="sk-textarea" style={{ minHeight: 70 }} maxLength={500} value={question.text} onChange={(e) => setQuestion({ ...question, text: e.target.value })} required /></Field>
          <Field label="Dimension"><select className="sk-select" value={question.dimension} onChange={(e) => setQuestion({ ...question, dimension: e.target.value })}>
            {data.dimensions.map((d) => <option key={d.code} value={d.code}>{d.name}</option>)}</select></Field>
          <Field label="Display order"><input className="sk-input" type="number" value={question.displayOrder} onChange={(e) => setQuestion({ ...question, displayOrder: e.target.value })} /></Field>
          <label className="sk-check"><input type="checkbox" checked={question.reverseScored} onChange={(e) => setQuestion({ ...question, reverseScored: e.target.checked })} />Reverse-scored (agreeing points to the low pole)</label>
          <label className="sk-check"><input type="checkbox" checked={question.active} onChange={(e) => setQuestion({ ...question, active: e.target.checked })} />Active</label>
          <div className="full"><div className="sk-strong sk-small" style={{ marginBottom: 8 }}>Answer options</div>
            {question.options.map((o, i) => (
              <div key={i} className="sk-row" style={{ marginBottom: 6 }}>
                <input className="sk-input" style={{ flex: 1 }} value={o.label} onChange={(e) => setQuestion({ ...question, options: question.options.map((x, j) => (j === i ? { ...x, label: e.target.value } : x)) })} required />
                <input className="sk-input" style={{ width: 80 }} type="number" min="1" max="5" value={o.score} aria-label="Score" onChange={(e) => setQuestion({ ...question, options: question.options.map((x, j) => (j === i ? { ...x, score: e.target.value } : x)) })} required />
                <button type="button" className="sk-btn ghost icon sm" aria-label="Remove option" disabled={question.options.length <= 2} onClick={() => setQuestion({ ...question, options: question.options.filter((_, j) => j !== i) })}><Trash2 size={15} /></button>
              </div>))}
            {question.options.length < 7 && <Button type="button" size="sm" variant="ghost" icon={Plus} onClick={() => setQuestion({ ...question, options: [...question.options, { label: "", score: 3 }] })}>Add option</Button>}
          </div>
          <div className="full sk-row" style={{ justifyContent: "flex-end" }}><Button type="button" variant="ghost" onClick={() => setQuestion(null)}>Cancel</Button><Button type="submit" loading={busy}>Save question</Button></div>
        </form>}
      </Modal>

      <Modal wide open={!!dimension} onClose={() => setDimension(null)} title={dimension?.id ? "Edit dimension" : "New dimension"}>
        {dimension && <form className="sk-form-grid" onSubmit={saveDimension}>
          <Field label="Code" hint="UPPERCASE_WITH_UNDERSCORES"><input className="sk-input" value={dimension.code} disabled={!!dimension.id} onChange={(e) => setDimension({ ...dimension, code: e.target.value.toUpperCase() })} required /></Field>
          <Field label="Name"><input className="sk-input" value={dimension.name} onChange={(e) => setDimension({ ...dimension, name: e.target.value })} required /></Field>
          <Field label="Description" full><input className="sk-input" value={dimension.description || ""} onChange={(e) => setDimension({ ...dimension, description: e.target.value })} /></Field>
          {[["lowLabel", "Low pole label"], ["highLabel", "High pole label"], ["lowText", "Low interpretation"], ["highText", "High interpretation"],
            ["environmentLow", "Environment (low)"], ["environmentHigh", "Environment (high)"]].map(([k, l]) => (
            <Field key={k} label={l}><input className="sk-input" value={dimension[k] || ""} onChange={(e) => setDimension({ ...dimension, [k]: e.target.value })} /></Field>))}
          <Field label="Development tip" full><textarea className="sk-textarea" value={dimension.developmentTip || ""} onChange={(e) => setDimension({ ...dimension, developmentTip: e.target.value })} /></Field>
          <Field label="Order"><input className="sk-input" type="number" value={dimension.displayOrder} onChange={(e) => setDimension({ ...dimension, displayOrder: e.target.value })} /></Field>
          <label className="sk-check" style={{ alignSelf: "end" }}><input type="checkbox" checked={dimension.active} onChange={(e) => setDimension({ ...dimension, active: e.target.checked })} />Active</label>
          <div className="full sk-row" style={{ justifyContent: "flex-end" }}><Button type="button" variant="ghost" onClick={() => setDimension(null)}>Cancel</Button><Button type="submit" loading={busy}>Save dimension</Button></div>
        </form>}
      </Modal>
    </Page>
  );
}

export default AdminAssessment;
