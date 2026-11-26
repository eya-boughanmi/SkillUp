
import { Sparkles } from "lucide-react";

function CandidatePlaceholder({ title, description }) {
  return (
    <div className="cd-content">
      <div className="cd-placeholder">
        <div className="cd-placeholder-icon">
          <Sparkles size={30} />
        </div>

        <span className="cd-section-eyebrow">
          CANDIDATE WORKSPACE
        </span>

        <h1>{title}</h1>
        <p>{description}</p>

        <span className="cd-placeholder-note">
          This page is coming soon.
        </span>
      </div>
    </div>
  );
}

export default CandidatePlaceholder;
