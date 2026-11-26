import { ProgressBar, ScoreRing, scoreColor } from "./ui";
import "../pages/candidate/candidate.css";

/** Affiche le score ATS critère par critère (poids, points, éléments trouvés / manquants). */
function AtsBreakdown({ score, summary, breakdown, compact }) {
  const components = breakdown?.components || [];
  return (
    <div className="sk-stack" style={{ gap: 16 }}>
      <div className="sk-row" style={{ flexWrap: "nowrap", alignItems: "center" }}>
        <ScoreRing score={score} size={compact ? 80 : 104} caption="match" />
        <div className="sk-small" style={{ color: "#4F4A6B" }}>{summary}</div>
      </div>
      <div className="criteria">
        {components.map((c) => (
          <div key={c.key} className="criterion">
            <div className="head">
              <b>{c.label}</b>
              <span className="sk-small sk-muted">
                {c.applicable ? <>weight {c.effectiveWeight}% · <b style={{ color: scoreColor(c.score) }}>{c.points} pts</b></> : "not applicable"}
              </span>
            </div>
            {c.applicable && <ProgressBar value={c.score} color={scoreColor(c.score)} />}
            <p>{c.explanation}</p>
            {c.key === "skills" && c.details?.skills?.length > 0 && (
              <div className="sk-row" style={{ gap: 6, marginTop: 8 }}>
                {c.details.skills.map((s) => (
                  <span key={s.skill} className={`sk-tag ${s.found ? "match" : "miss"}`} title={s.sources.length ? `Found in: ${s.sources.join(", ")}` : "Not found"}>
                    {s.found ? "✓" : "✗"} {s.skill}{s.sources.length === 1 && s.sources[0] === "PROFILE" ? " (profile)" : ""}
                  </span>
                ))}
              </div>
            )}
            {c.key === "keywords" && !compact && (c.details?.found?.length > 0 || c.details?.missing?.length > 0) && (
              <div className="sk-row" style={{ gap: 6, marginTop: 8 }}>
                {c.details.found.map((k) => <span key={k} className="sk-tag match">{k}</span>)}
                {c.details.missing.map((k) => <span key={k} className="sk-tag miss">{k}</span>)}
              </div>
            )}
          </div>
        ))}
      </div>
      {breakdown?.disclaimer && <div className="sk-small sk-muted">ⓘ {breakdown.disclaimer}</div>}
    </div>
  );
}

export default AtsBreakdown;
