import { useEffect, useRef, useState } from "react";
import { AnimatePresence, motion, useReducedMotion } from "framer-motion";
import { Brain, ArrowLeft, ArrowRight, CheckCircle2, Trash2, ShieldCheck, Sparkles, Compass, Lightbulb, ListChecks } from "lucide-react";
import { api } from "../../services/api";
import {
  Page, PageHeader, Card, Loader, ErrorState, Button, Alert, ProgressBar, Toggle, StatusBadge, formatDate, useAsync, useAction,
} from "../../components/ui";
import "./candidate.css";

function Assessment() {
  const overview = useAsync(() => api.get("/api/candidate/assessment"));
  const [view, setView] = useState(null); // { mode: 'run'|'result', data }
  const [run, busy] = useAction();
  const [consent, setConsent] = useState(false);

  if (overview.loading) return <Loader />;
  if (overview.error) return <Page><ErrorState error={overview.error} onRetry={overview.reload} /></Page>;
  const o = overview.data;
  const inProgress = o.attempts.find((a) => a.status === "IN_PROGRESS");

  const start = async () => {
    const r = await run(() => api.post("/api/candidate/assessment/start", { consent: true }));
    if (r) setView({ mode: "run", data: r });
  };
  const openResult = async (id) => {
    const r = await run(() => api.get(`/api/candidate/assessment/${id}`));
    if (r) setView({ mode: r.status === "COMPLETED" ? "result" : "run", data: r });
  };
  const remove = async (id) => {
    if (!window.confirm("Delete this assessment and all its answers permanently?")) return;
    const ok = await run(() => api.del(`/api/candidate/assessment/${id}`).then(() => true), "Assessment deleted");
    if (ok) { setView(null); overview.reload(); }
  };

  if (view?.mode === "run") {
    return <Runner attempt={view.data} onExit={() => { setView(null); overview.reload(); }}
      onDone={(result) => { setView({ mode: "result", data: result }); overview.reload(); }} />;
  }
  if (view?.mode === "result") {
    return <Results result={view.data} overview={o} onBack={() => setView(null)} onDelete={() => remove(view.data.id)} onShared={overview.reload} />;
  }

  return (
    <Page>
      <PageHeader eyebrow="Professional self-assessment" title={o.test.title} subtitle={o.test.description} />
      <div className="sk-grid sk-grid-main">
        <Card title="Before you start">
          <Alert type="info">{o.notice}</Alert>
          <div className="sk-grid sk-grid-2" style={{ marginTop: 16 }}>
            {o.dimensions.map((d, i) => (
              <motion.div key={d.code} className="criterion" initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: i * 0.04 }}>
                <b className="sk-small">{d.name}</b><p style={{ marginTop: 4 }}>{d.description}</p>
              </motion.div>
            ))}
          </div>
          <div className="sk-stack" style={{ marginTop: 18, gap: 12 }}>
            <div className="sk-muted sk-small">{o.questionCount} statements · about 5 minutes · your progress is saved automatically so you can resume later.</div>
            {inProgress ? (
              <div className="sk-row"><Button icon={ArrowRight} loading={busy} onClick={() => openResult(inProgress.id)}>Resume my assessment</Button>
                <Button variant="ghost" icon={Trash2} onClick={() => remove(inProgress.id)}>Discard</Button></div>
            ) : <>
              <label className="sk-check"><input type="checkbox" checked={consent} onChange={(e) => setConsent(e.target.checked)} />
                <span>I understand this is a non-clinical self-assessment. I agree that my answers are stored in my SkillUp account, private by default, and that I can delete them at any time.</span></label>
              <div><Button icon={Sparkles} disabled={!consent} loading={busy} onClick={start}>Start the assessment</Button></div>
            </>}
          </div>
        </Card>
        <Card title="My history">
          {o.attempts.length === 0 ? <p className="sk-muted sk-small">No assessment yet.</p> : o.attempts.map((a) => (
            <div key={a.id} className="sk-list-item">
              <Brain size={18} color="#8065DF" />
              <div style={{ flex: 1 }}><StatusBadge status={a.status} />
                <div className="sk-muted sk-small">{a.completedAt ? `Completed ${formatDate(a.completedAt)}` : `Started ${formatDate(a.startedAt)}`}</div></div>
              <Button size="sm" variant="soft" onClick={() => openResult(a.id)}>{a.status === "COMPLETED" ? "View" : "Resume"}</Button>
              <button className="sk-btn ghost icon sm" aria-label="Delete" onClick={() => remove(a.id)}><Trash2 size={15} /></button>
            </div>
          ))}
        </Card>
      </div>
    </Page>
  );
}

// ------------------------------------------------------------------ passation

function Runner({ attempt, onExit, onDone }) {
  const questions = attempt.questions;
  const [index, setIndex] = useState(Math.min(attempt.currentIndex || 0, questions.length - 1));
  const [answers, setAnswers] = useState(() => Object.fromEntries(Object.entries(attempt.answers || {}).map(([k, v]) => [k, Number(v)])));
  const [direction, setDirection] = useState(1);
  const [review, setReview] = useState(false);
  const [run, busy] = useAction();
  const reduce = useReducedMotion();
  const saveTimer = useRef(null);

  const answered = Object.keys(answers).length;
  const q = questions[index];

  useEffect(() => {
    clearTimeout(saveTimer.current);
    saveTimer.current = setTimeout(() => {
      api.put(`/api/candidate/assessment/${attempt.id}/progress`, { answers, currentIndex: index }).catch(() => {});
    }, 600);
    return () => clearTimeout(saveTimer.current);
  }, [answers, index, attempt.id]);

  const go = (i) => { setDirection(i > index ? 1 : -1); setIndex(Math.max(0, Math.min(questions.length - 1, i))); };
  const choose = (optionId) => {
    setAnswers((a) => ({ ...a, [q.id]: optionId }));
    if (index < questions.length - 1) setTimeout(() => go(index + 1), reduce ? 0 : 260);
    else setTimeout(() => setReview(true), 260);
  };
  const submit = async () => {
    const r = await run(() => api.post(`/api/candidate/assessment/${attempt.id}/submit`, { answers }), "Your results are ready ✨");
    if (r) onDone(r);
  };

  if (review) {
    const missing = questions.filter((x) => !answers[x.id]);
    return (
      <Page>
        <PageHeader eyebrow="Summary" title="Review your answers" subtitle="Check your answers before submitting. You can change any of them." />
        <Card>
          {missing.length > 0 && <Alert type="warn">{missing.length} statement(s) still need an answer.</Alert>}
          <div className="sk-stack" style={{ gap: 4, marginTop: 10 }}>
            {questions.map((x, i) => {
              const opt = x.options.find((o) => o.id === answers[x.id]);
              return (
                <button key={x.id} className="sk-list-item" style={{ border: 0, background: "none", textAlign: "left", cursor: "pointer", width: "100%" }}
                  onClick={() => { setReview(false); go(i); }}>
                  <span className="sk-avatar" style={{ width: 30, height: 30, fontSize: ".72rem" }}>{i + 1}</span>
                  <span style={{ flex: 1 }} className="sk-small">{x.text}</span>
                  {opt ? <span className="sk-tag match">{opt.label}</span> : <span className="sk-tag miss">Not answered</span>}
                </button>
              );
            })}
          </div>
          <div className="sk-row" style={{ justifyContent: "flex-end", marginTop: 16 }}>
            <Button variant="ghost" onClick={() => setReview(false)}>Back to questions</Button>
            <Button icon={CheckCircle2} disabled={missing.length > 0} loading={busy} onClick={submit}>Submit my answers</Button>
          </div>
        </Card>
      </Page>
    );
  }

  return (
    <Page>
      <div className="assess-wrap sk-stack">
        <div className="sk-between">
          <Button variant="ghost" size="sm" icon={ArrowLeft} onClick={onExit}>Save & exit</Button>
          <span className="sk-small sk-muted">{answered}/{questions.length} answered</span>
        </div>
        <ProgressBar value={(answered / questions.length) * 100} />
        <div className="q-dots" aria-label="Question navigation">
          {questions.map((x, i) => (
            <button key={x.id} aria-label={`Question ${i + 1}`} className={`${answers[x.id] ? "answered" : ""} ${i === index ? "current" : ""}`} onClick={() => go(i)} />
          ))}
        </div>
        <AnimatePresence mode="wait" custom={direction}>
          <motion.div key={q.id} className="question-card"
            initial={reduce ? false : { opacity: 0, x: 60 * direction, rotate: 1.5 * direction }} animate={{ opacity: 1, x: 0, rotate: 0 }}
            exit={reduce ? {} : { opacity: 0, x: -60 * direction }} transition={{ duration: 0.32, ease: [0.22, 1, 0.36, 1] }}>
            <span className="sk-eyebrow">{q.dimension} · {index + 1} / {questions.length}</span>
            <h2>{q.text}</h2>
            <div className="likert" role="radiogroup" aria-label={q.text}>
              {q.options.map((opt) => (
                <motion.button key={opt.id} whileTap={{ scale: 0.94 }} role="radio" aria-checked={answers[q.id] === opt.id}
                  className={answers[q.id] === opt.id ? "selected" : ""} onClick={() => choose(opt.id)}>
                  <span className="bubble" />{opt.label}
                </motion.button>
              ))}
            </div>
          </motion.div>
        </AnimatePresence>
        <div className="sk-between">
          <Button variant="secondary" icon={ArrowLeft} disabled={index === 0} onClick={() => go(index - 1)}>Previous</Button>
          {index < questions.length - 1
            ? <Button variant="secondary" disabled={!answers[q.id]} onClick={() => go(index + 1)}>Next <ArrowRight size={16} /></Button>
            : <Button icon={ListChecks} onClick={() => setReview(true)}>Review & submit</Button>}
        </div>
      </div>
    </Page>
  );
}

// ------------------------------------------------------------------ résultats

function Results({ result, overview, onBack, onDelete, onShared }) {
  const r = result.report || {};
  const [run] = useAction();
  const grants = Object.fromEntries((overview.grants || []).map((g) => [g.companyId, g]));
  const share = async (companyId, granted) => {
    const ok = await run(() => api.post("/api/candidate/assessment/grants", { companyId, granted }), granted ? "Results shared" : "Sharing revoked");
    if (ok) onShared();
  };
  return (
    <Page>
      <PageHeader eyebrow={`Completed ${formatDate(result.completedAt)}`} title="Your working-style profile"
        subtitle="A snapshot of your self-reported preferences. There is no good or bad profile."
        actions={<><Button variant="secondary" icon={ArrowLeft} onClick={onBack}>Back</Button><Button variant="danger" icon={Trash2} onClick={onDelete}>Delete these results</Button></>} />
      <Alert type="info">{r.notice}</Alert>

      <div className="sk-grid sk-grid-3">
        <Card hover title={<span className="sk-row" style={{ gap: 8 }}><Sparkles size={18} color="#8065DF" />Self-reported strengths</span>}>
          {r.strengths?.map((s) => <div key={s.dimension} className="sk-list-item"><div><b className="sk-small">{s.dimension}</b><div className="sk-muted sk-small">{s.statement}</div></div></div>)}
        </Card>
        <Card hover title={<span className="sk-row" style={{ gap: 8 }}><Compass size={18} color="#C77D65" />Environments that may suit you</span>}>
          <ul style={{ margin: 0, paddingLeft: 18 }} className="sk-small">{r.environments?.map((e) => <li key={e} style={{ marginBottom: 6 }}>{e}</li>)}</ul>
        </Card>
        <Card hover title={<span className="sk-row" style={{ gap: 8 }}><Lightbulb size={18} color="#F4A340" />Ideas to explore (optional)</span>}>
          {r.developmentSuggestions?.map((s) => <div key={s.dimension} className="sk-small" style={{ marginBottom: 10 }}><b>{s.dimension}:</b> {s.tip}</div>)}
        </Card>
      </div>

      <Card title="Your preferences, dimension by dimension">
        <div className="sk-grid sk-grid-2">
          {r.dimensions?.map((d, i) => (
            <motion.div key={d.code} className="criterion" initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: i * 0.05 }}>
              <div className="head"><b>{d.name}</b><span className="sk-small sk-muted">{d.band === "BALANCED" ? "Balanced" : "Clear preference"}</span></div>
              <div className="spectrum"><motion.span className="marker" initial={{ left: "50%" }} animate={{ left: `${d.score}%` }} transition={{ duration: 1, delay: 0.2 + i * 0.05 }} /></div>
              <div className="spectrum-labels"><span>{d.lowLabel}</span><span style={{ textAlign: "right" }}>{d.highLabel}</span></div>
              <p>{d.interpretation}</p>
            </motion.div>
          ))}
        </div>
      </Card>

      <Card title="Share with recruiters (optional)" subtitle="Only companies you applied to. Recruiters see this report, never your individual answers.">
        {overview.eligibleCompanies.length === 0 ? <p className="sk-muted sk-small">Apply to a job to be able to share your results with that company.</p> :
          overview.eligibleCompanies.map((c) => (
            <div key={c.id} className="sk-list-item">
              <ShieldCheck size={18} color={grants[c.id]?.active ? "#25A56A" : "#C9C5D6"} />
              <b className="sk-small" style={{ flex: 1 }}>{c.name}</b>
              <Toggle on={!!grants[c.id]?.active} label={`Share with ${c.name}`} onChange={(v) => share(c.id, v)} />
            </div>
          ))}
      </Card>
    </Page>
  );
}

export default Assessment;
