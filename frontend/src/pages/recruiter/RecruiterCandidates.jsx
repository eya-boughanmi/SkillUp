import { useState } from "react";
import { Link } from "react-router";
import { motion } from "framer-motion";
import { Search, UsersRound } from "lucide-react";
import { api, qs } from "../../services/api";
import { Page, PageHeader, Card, Loader, ErrorState, EmptyState, StatusBadge, Button, initials, label, scoreColor, useAsync } from "../../components/ui";

function RecruiterCandidates() {
  const [form, setForm] = useState({ q: "", skill: "" });
  const [filters, setFilters] = useState({ q: "", skill: "" });
  const { data, error, loading, reload } = useAsync(() => api.get(`/api/recruiter/candidates${qs(filters)}`), [filters]);
  return (
    <Page>
      <PageHeader eyebrow="Talent pool" title="Candidates" subtitle="Search among candidates who applied to your company. Profiles of other candidates are never exposed." />
      <Card>
        <form className="sk-row" onSubmit={(e) => { e.preventDefault(); setFilters(form); }}>
          <div style={{ position: "relative", flex: 2, minWidth: 200 }}>
            <Search size={16} style={{ position: "absolute", left: 12, top: 13, color: "#A3A1B1" }} />
            <input className="sk-input" style={{ paddingLeft: 36 }} placeholder="Name, headline, field of study" value={form.q} onChange={(e) => setForm({ ...form, q: e.target.value })} />
          </div>
          <input className="sk-input" style={{ flex: 1, minWidth: 150 }} placeholder="Skill (e.g. React)" value={form.skill} onChange={(e) => setForm({ ...form, skill: e.target.value })} />
          <Button type="submit">Search</Button>
        </form>
      </Card>
      {loading && <Loader />}
      {error && <ErrorState error={error} onRetry={reload} />}
      {data && (data.length === 0 ? <Card><EmptyState icon={UsersRound} title="No candidates found" /></Card> :
        <div className="sk-grid sk-grid-3">
          {data.map((c, i) => (
            <motion.div key={c.candidateId} className="sk-card hover" initial={{ opacity: 0, y: 14 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: i * 0.04 }}>
              <div className="sk-row" style={{ flexWrap: "nowrap" }}>
                <div className="sk-avatar">{initials(c.fullName)}</div>
                <div style={{ flex: 1, minWidth: 0 }}><b>{c.fullName}</b><div className="sk-muted sk-small">{c.headline || c.fieldOfStudy}</div></div>
                {c.bestMatch != null && <b style={{ color: scoreColor(c.bestMatch) }}>{Math.round(c.bestMatch)}%</b>}
              </div>
              <div className="sk-small sk-muted" style={{ margin: "10px 0" }}>{label(c.educationLevel)}{c.city ? ` · ${c.city}` : ""} · {c.applications} application(s)</div>
              <div className="sk-row" style={{ gap: 5 }}>{c.skills.slice(0, 6).map((s) => <span key={s} className="sk-tag">{s}</span>)}</div>
              <div className="sk-between" style={{ marginTop: 14 }}><StatusBadge status={c.latestStatus} />
                <Link className="sk-btn soft sm" to={`/recruiter/applications/${c.bestApplicationId}`}>Open</Link></div>
            </motion.div>
          ))}
        </div>)}
    </Page>
  );
}

export default RecruiterCandidates;
