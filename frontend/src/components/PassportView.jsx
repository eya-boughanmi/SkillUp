import { motion } from "framer-motion";
import { ExternalLink, Star, BookOpen, GitBranch } from "lucide-react";
import { Card, StatusBadge, ProgressBar, scoreColor, formatDate, label, Reveal } from "./ui";
import "../pages/candidate/candidate.css";

const LANG_COLORS = ["#8065DF", "#F4A58C", "#B49CF5", "#25A56A", "#4A90E2", "#F4A340", "#C77D65", "#17152F"];
const CATEGORY_ORDER = ["LANGUAGE", "FRAMEWORK", "DATABASE", "TOOL", "CLOUD", "OTHER", "SOFT"];

/** Rendu du Digital Skill Passport (candidat, recruteur autorisé ou lien public). */
function PassportView({ passport }) {
  const p = passport;
  const a = p.activity || {};
  const byCat = {};
  (p.skills || []).forEach((s) => { (byCat[s.category] = byCat[s.category] || []).push(s); });
  const langs = (a.topLanguages || []).filter((l) => l.share != null);

  return (
    <div className="sk-stack">
      <motion.div className="passport-card" initial={{ opacity: 0, rotateX: 12, y: 20 }} animate={{ opacity: 1, rotateX: 0, y: 0 }} transition={{ duration: 0.7, ease: [0.22, 1, 0.36, 1] }}>
        <div className="sk-row" style={{ gap: 18, flexWrap: "nowrap" }}>
          {p.github?.avatarUrl && <img className="passport-avatar" src={p.github.avatarUrl} alt="" referrerPolicy="no-referrer" />}
          <div>
            <div className="muted sk-small" style={{ letterSpacing: ".14em", fontWeight: 700 }}>SKILLUP — DIGITAL SKILL PASSPORT</div>
            <h2 style={{ color: "#fff", margin: "4px 0", fontSize: "1.7rem" }}>{p.identity?.fullName}</h2>
            <div className="muted">{p.identity?.headline || p.identity?.fieldOfStudy}{p.identity?.city ? ` · ${p.identity.city}` : ""}</div>
            {p.github && <a href={p.github.profileUrl} target="_blank" rel="noreferrer" className="sk-row sk-small" style={{ color: "#F4A58C", gap: 5, marginTop: 6, textDecoration: "none" }}>
              <GitBranch size={14} />github.com/{p.github.username}<ExternalLink size={12} /></a>}
          </div>
        </div>
        <div className="pp-stats">
          <div><b>{p.skills?.length || 0}</b><span>skills evidenced</span></div>
          <div><b>{a.ownRepositories ?? "—"}</b><span>own repositories</span></div>
          <div><b>{a.activeLast12Months ?? "—"}</b><span>active in 12 months</span></div>
          <div><b>{a.documentationRate != null ? `${a.documentationRate}%` : "—"}</b><span>documented</span></div>
          <div><b>{a.languageDiversity ?? "—"}</b><span>languages</span></div>
        </div>
        <div className="muted sk-small" style={{ marginTop: 16 }}>Last synchronised {formatDate(p.github?.lastSyncedAt, true)} · generated {formatDate(p.generatedAt, true)}</div>
        <div className="stamp">EVIDENCE<br />BASED<br />✦</div>
      </motion.div>

      <div className="sk-alert info sk-small">ⓘ {p.methodology}</div>

      {langs.length > 0 && (
        <Reveal><Card title="Main programming languages" subtitle="Share of code bytes across analysed repositories">
          <div className="lang-bar">
            {langs.map((l, i) => <motion.div key={l.name} title={`${l.name} ${l.share}%`} initial={{ width: 0 }} animate={{ width: `${l.share}%` }} transition={{ duration: 1, delay: i * 0.08 }} style={{ background: LANG_COLORS[i % LANG_COLORS.length] }} />)}
          </div>
          <div className="lang-legend">{langs.map((l, i) => <span key={l.name}><i style={{ background: LANG_COLORS[i % LANG_COLORS.length] }} />{l.name} {l.share}% · {l.repositories} repo(s)</span>)}</div>
        </Card></Reveal>
      )}

      {CATEGORY_ORDER.filter((c) => byCat[c]).map((cat) => (
        <Reveal key={cat}><Card title={`${label(cat)}s`} subtitle="Evidence level and confidence come from public repositories — not a measure of mastery">
          <div className="sk-grid sk-grid-3">
            {byCat[cat].map((s, i) => (
              <motion.div key={s.name} className="skill-chip" initial={{ opacity: 0, scale: 0.92 }} animate={{ opacity: 1, scale: 1 }} transition={{ delay: i * 0.03 }}>
                <div className="top"><b>{s.name}</b><StatusBadge status={s.evidenceLevel} /></div>
                <div className="sk-between sk-small sk-muted"><span>{s.projectCount} project(s)</span><span>Confidence: <b style={{ color: scoreColor(s.confidence) }}>{s.confidenceLabel}</b> ({Math.round(s.confidence)})</span></div>
                <ProgressBar value={s.confidence} color={scoreColor(s.confidence)} />
                {s.evidence?.length > 0 && (
                  <details className="sk-small"><summary className="sk-link" style={{ cursor: "pointer" }}>Evidence</summary>
                    <ul style={{ margin: "6px 0 0", paddingLeft: 18, color: "#4F4A6B" }}>
                      {s.evidence.map((e) => <li key={e.repo}><a className="sk-link" href={e.url} target="_blank" rel="noreferrer">{e.repo}</a>: {e.sources.map((x) => x.detail).join("; ")}</li>)}
                    </ul>
                  </details>
                )}
              </motion.div>
            ))}
          </div>
        </Card></Reveal>
      ))}

      {p.projects?.length > 0 && (
        <Reveal><Card title="Relevant projects" subtitle={`${p.repositoryCount} public repositories retrieved`}>
          <div className="sk-grid sk-grid-3">
            {p.projects.map((r) => (
              <div key={r.url} className="repo">
                <a href={r.url} target="_blank" rel="noreferrer">{r.name} <ExternalLink size={12} /></a>
                <div className="sk-small sk-muted" style={{ minHeight: 34 }}>{r.description || "No description"}</div>
                <div className="sk-row" style={{ gap: 5 }}>{r.technologies.slice(0, 5).map((t) => <span key={t} className="sk-tag">{t}</span>)}</div>
                <div className="sk-row sk-small sk-muted" style={{ gap: 12 }}>
                  <span className="sk-row" style={{ gap: 4 }}><Star size={13} />{r.stars}</span>
                  {r.hasReadme && <span className="sk-row" style={{ gap: 4 }}><BookOpen size={13} />README</span>}
                  <span>updated {formatDate(r.pushedAt)}</span>
                </div>
              </div>
            ))}
          </div>
        </Card></Reveal>
      )}
    </div>
  );
}

export default PassportView;
