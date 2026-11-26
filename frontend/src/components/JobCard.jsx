import { Link } from "react-router";
import { motion } from "framer-motion";
import { Bookmark, MapPin, Clock3, Users } from "lucide-react";
import { initials, label, salary, StatusBadge, timeAgo, scoreColor } from "./ui";

/** Carte d'offre (candidat ou public). item = { job, skillMatch, matchedSkills, saved, applicationStatus } ou un JobView. */
function JobCard({ item, to, onToggleSave, index = 0 }) {
  const job = item.job || item;
  const matched = new Set((item.matchedSkills || []).map((s) => s.toLowerCase()));
  return (
    <motion.article className="sk-card hover jobcard" initial={{ opacity: 0, y: 18 }} animate={{ opacity: 1, y: 0 }}
      transition={{ delay: Math.min(index, 8) * 0.05, duration: 0.4 }}>
      <div className="sk-between" style={{ alignItems: "flex-start" }}>
        <div className="sk-row" style={{ flexWrap: "nowrap" }}>
          <div className="sk-avatar">{initials(job.company?.name)}</div>
          <div>
            <Link to={to} className="jobcard-title">{job.title}</Link>
            <div className="sk-muted sk-small">{job.company?.name} · {timeAgo(job.publishedAt)}</div>
          </div>
        </div>
        <div className="sk-row" style={{ flexWrap: "nowrap" }}>
          {item.skillMatch != null && (
            <span className="jobcard-match" style={{ color: scoreColor(item.skillMatch), borderColor: scoreColor(item.skillMatch) }}
              title="Share of the required skills found in your profile, CV or Skill Passport">
              {item.skillMatch}% skills
            </span>
          )}
          {onToggleSave && (
            <motion.button whileTap={{ scale: 0.8 }} className={`sk-btn icon sm ${item.saved ? "soft" : "ghost"}`}
              aria-label={item.saved ? "Remove from saved jobs" : "Save job"} onClick={() => onToggleSave(job.id)}>
              <Bookmark size={16} fill={item.saved ? "currentColor" : "none"} />
            </motion.button>
          )}
        </div>
      </div>
      <div className="sk-row sk-small sk-muted" style={{ margin: "14px 0 12px", gap: 16 }}>
        <span className="sk-row" style={{ gap: 5 }}><MapPin size={14} />{job.remote ? "Remote" : job.location}</span>
        <span className="sk-row" style={{ gap: 5 }}><Clock3 size={14} />{label(job.contractType)}</span>
        {job.applicantsCount != null && <span className="sk-row" style={{ gap: 5 }}><Users size={14} />{job.applicantsCount} applicants</span>}
        <span className="sk-strong" style={{ fontSize: ".84rem" }}>{salary(job)}</span>
      </div>
      <div className="sk-row" style={{ gap: 6 }}>
        {job.skills?.slice(0, 6).map((s) => <span key={s} className={`sk-tag ${matched.has(s.toLowerCase()) ? "match" : ""}`}>{s}</span>)}
        {item.applicationStatus && <span style={{ marginLeft: "auto" }}><StatusBadge status={item.applicationStatus} /></span>}
      </div>
    </motion.article>
  );
}

export default JobCard;
