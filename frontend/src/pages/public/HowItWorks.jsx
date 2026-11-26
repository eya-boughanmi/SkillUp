
import {
  ArrowRight,
  ArrowUpRight,
  BriefcaseBusiness,
  Building2,
  CheckCircle2,
  FileText,
  Search,
  Sparkles,
  Target,
  UserRound,
  Users,
  Zap,
} from "lucide-react";

import { Link } from "react-router";
import "./HowItWorks.css";

const candidateSteps = [
  {
    number: "01",
    icon: UserRound,
    title: "Create your profile",
    description:
      "Build your professional profile, highlight your skills and let recruiters discover your potential.",
  },
  {
    number: "02",
    icon: Search,
    title: "Explore opportunities",
    description:
      "Discover opportunities that match your interests, skills and career goals.",
  },
  {
    number: "03",
    icon: FileText,
    title: "Apply with confidence",
    description:
      "Submit your applications, track your progress and take the next step in your career.",
  },
];

const recruiterSteps = [
  {
    number: "01",
    icon: Building2,
    title: "Set up your company",
    description:
      "Create your company profile and introduce your organization to ambitious talent.",
  },
  {
    number: "02",
    icon: BriefcaseBusiness,
    title: "Publish your offers",
    description:
      "Share your job opportunities and reach candidates with the skills you need.",
  },
  {
    number: "03",
    icon: Users,
    title: "Find the right talent",
    description:
      "Explore applications, discover promising profiles and connect with future team members.",
  },
];

function StepCard({ step }) {
  const Icon = step.icon;

  return (
    <article className="hiw-step-card">
      <div className="hiw-step-top">
        <div className="hiw-step-icon">
          <Icon size={23} strokeWidth={1.8} />
        </div>
        <span className="hiw-step-number">{step.number}</span>
      </div>

      <h3>{step.title}</h3>
      <p>{step.description}</p>
      <div className="hiw-card-line" />
    </article>
  );
}

function JourneySection({ label, title, description, steps, type }) {
  return (
    <section className={`hiw-journey hiw-${type}`}>
      <div className="hiw-journey-heading">
        <span className="hiw-label">{label}</span>
        <h2>{title}</h2>
        <p>{description}</p>
      </div>

      <div className="hiw-steps-grid">
        {steps.map((step) => (
          <StepCard key={step.number} step={step} />
        ))}
      </div>
    </section>
  );
}

function HowItWorks() {
  return (
    <main className="hiw-page">
      {/* HERO */}
      <section className="hiw-hero">
        <div className="hiw-hero-inner">
          <div className="hiw-hero-content">
            <span className="hiw-eyebrow">
              <span className="hiw-eyebrow-dot" />
              SIMPLE. SMART. CONNECTED.
            </span>

            <h1>
              Great opportunities.
              <br />
              <span>Clear next steps.</span>
            </h1>

            <p>
              Whether you're building your career or growing your team,
              SkillUp makes every step simpler. Discover how it works.
            </p>

            <div className="hiw-hero-actions">
              <Link to="/register" className="hiw-btn hiw-btn-primary">
                Get started <ArrowRight size={18} />
              </Link>

              <Link to="/jobs" className="hiw-btn hiw-btn-secondary">
                Explore jobs <ArrowUpRight size={18} />
              </Link>
            </div>

            <div className="hiw-hero-note">
              <span className="hiw-note-icon">
                <CheckCircle2 size={17} />
              </span>
              One platform. Two journeys. More possibilities.
            </div>
          </div>

          {/* VISUAL */}
          <div className="hiw-hero-visual">
            <div className="hiw-visual-glow" />

            <div className="hiw-visual-card">
              <div className="hiw-visual-header">
                <div>
                  <span className="hiw-visual-overline">THE SKILLUP JOURNEY</span>
                  <h3>Your next move starts here.</h3>
                </div>
                <span className="hiw-visual-icon">
                  <Target size={22} />
                </span>
              </div>

              <div className="hiw-journey-preview">
                <div className="hiw-preview-line" />

                <div className="hiw-preview-item">
                  <span className="hiw-preview-icon purple">
                    <UserRound size={19} />
                  </span>
                  <div>
                    <strong>Build your profile</strong>
                    <small>Show what makes you unique</small>
                  </div>
                  <CheckCircle2 className="hiw-preview-check" size={19} />
                </div>

                <div className="hiw-preview-item">
                  <span className="hiw-preview-icon peach">
                    <Search size={19} />
                  </span>
                  <div>
                    <strong>Discover your match</strong>
                    <small>Find opportunities that fit</small>
                  </div>
                  <CheckCircle2 className="hiw-preview-check" size={19} />
                </div>

                <div className="hiw-preview-item">
                  <span className="hiw-preview-icon mint">
                    <Zap size={19} />
                  </span>
                  <div>
                    <strong>Make your move</strong>
                    <small>Turn potential into progress</small>
                  </div>
                  <ArrowUpRight className="hiw-preview-arrow" size={19} />
                </div>
              </div>

              <div className="hiw-visual-footer">
                <span>YOUR FUTURE, YOUR WAY.</span>
                <Sparkles size={17} />
              </div>
            </div>

            <div className="hiw-floating-tag">
              <span><Users size={17} /></span>
              Connecting people & opportunities
            </div>
          </div>
        </div>

        <div className="hiw-hero-bottom">
          <span>DISCOVER THE EXPERIENCE</span>
          <span className="hiw-bottom-line" />
        </div>
      </section>

      {/* INTRO */}
      <section className="hiw-intro">
        <span className="hiw-label">ONE PLATFORM, TWO JOURNEYS</span>
        <h2>
          Built for people.
          <br />
          <span>Designed for progress.</span>
        </h2>
        <p>
          SkillUp brings candidates and recruiters together through a
          straightforward experience that helps everyone move forward.
        </p>
      </section>

      {/* CANDIDATE JOURNEY */}
      <JourneySection
        type="candidate"
        label="FOR CANDIDATES"
        title="Your career journey, made simpler."
        description="From creating your profile to landing your next opportunity, take every step with confidence."
        steps={candidateSteps}
      />

      {/* RECRUITER JOURNEY */}
      <JourneySection
        type="recruiter"
        label="FOR RECRUITERS"
        title="Find talent that moves you forward."
        description="Make recruitment more straightforward. Present your company, publish opportunities and connect with the right people."
        steps={recruiterSteps}
      />

      {/* FINAL CTA */}
      <section className="hiw-final-cta">
        <div className="hiw-cta-content">
          <span className="hiw-label">YOUR NEXT CHAPTER STARTS HERE</span>
          <h2>
            Ready to make
            <br />
            <span>your next move?</span>
          </h2>
          <p>
            Join SkillUp and turn opportunities into real progress.
          </p>

          <div className="hiw-cta-actions">
            <Link to="/register" className="hiw-btn hiw-btn-primary">
              Join SkillUp <ArrowRight size={18} />
            </Link>
            <Link to="/jobs" className="hiw-btn hiw-btn-secondary">
              Browse opportunities <ArrowUpRight size={18} />
            </Link>
          </div>
        </div>
      </section>
    </main>
  );
}

export default HowItWorks;
