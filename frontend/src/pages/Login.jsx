
import { useState } from "react";
import { Link, useLocation, useNavigate } from "react-router";
import { useAuth } from "../context/AuthContext";
import { homeFor } from "../services/authService";
import {
  UserRound,
  BriefcaseBusiness,
  ShieldCheck,
  ArrowRight,
} from "lucide-react";
import "./Login.css";

function Login() {
  const { login, expired } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(expired ? "Your session has expired. Please sign in again." : "");
  // Statut d'un recruteur non approuvé (RECRUITER_PENDING / RECRUITER_REJECTED)
  const [accountStatus, setAccountStatus] = useState(null);
  const [role, setRole] = useState("Candidate");
  const [showPassword, setShowPassword] = useState(false);
  const [rememberMe, setRememberMe] = useState(false);

  const roles = [
    { name: "Candidate", icon: UserRound },
    { name: "Recruiter", icon: BriefcaseBusiness },
    { name: "Admin", icon: ShieldCheck },
  ];

  const activeIndex = roles.findIndex(
    (item) => item.name === role
  );

  const handleSubmit = async (e) => {
    e.preventDefault();

    setError("");
    setAccountStatus(null);
    setLoading(true);

    try {
      // Le jeton JWT et le profil sont stockés par AuthContext (jamais le mot de passe)
      const user = await login({
        email,
        password,
        role: role.toUpperCase(),
      });

      const from = location.state?.from;
      const target = from && from.startsWith(`/${user.role.toLowerCase()}`) ? from : homeFor(user.role);
      navigate(target, { replace: true });
    } catch (err) {
      if (err.code === "RECRUITER_PENDING" || err.code === "RECRUITER_REJECTED") {
        setAccountStatus({ code: err.code, reason: err.message.includes(" : ") ? err.message.split(" : ").slice(1).join(" : ") : "" });
        setError("");
      } else {
        setAccountStatus(null);
        setError(err.message);
      }
    } finally {
      setLoading(false);
    }
  };
  return (
    <main className="login-page">
      <section className="login-card">

        {/* LEFT SIDE */}
        <div className="login-form-section">

          <div className="login-form-header">
            <h1>Welcome back</h1>
            <p>
              Sign in to your SkillUp account and continue
              your journey.
            </p>
          </div>

          {/* ROLE SELECTION */}
          <div
            className="role-selector"
            style={{
              "--active-index": activeIndex,
            }}
          >
            <div
              className="role-selection-indicator"
              style={{
                transform: `translateX(calc(${activeIndex * 100}% + ${activeIndex * 12}px))`,
              }}
            />

            {roles.map((item) => {
              const Icon = item.icon;

              return (
                <button
                  key={item.name}
                  type="button"
                  onClick={() => setRole(item.name)}
                  className={`role-option ${role === item.name ? "selected" : ""
                    }`}
                  aria-pressed={role === item.name}
                >
                  <Icon
                    className="role-icon"
                    size={25}
                    strokeWidth={1.8}
                  />

                  <span>{item.name}</span>
                </button>
              );
            })}
          </div>

          {/* LOGIN FORM */}
          <form
            onSubmit={handleSubmit}
            className="login-form-animated"
          >
            <div className="login-input-group">
              <label htmlFor="email">Email</label>

              <input
                id="email"
                type="email"
                placeholder="you@example.com"
                autoComplete="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                required
              />
            </div>

            <div className="login-input-group">
              <label htmlFor="password">Password</label>

              <div className="password-wrapper">
                <input
                  id="password"
                  type={showPassword ? "text" : "password"}
                  placeholder="Enter your password"
                  autoComplete="current-password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  required
                />

                <button
                  type="button"
                  className="password-toggle"
                  onClick={() => setShowPassword(!showPassword)}
                >
                  {showPassword ? "Hide" : "Show"}
                </button>
              </div>
            </div>

            <div className="login-options">
              <label className="remember-option">
                <input
                  type="checkbox"
                  checked={rememberMe}
                  onChange={(e) =>
                    setRememberMe(e.target.checked)
                  }
                />
                Remember me
              </label>

              <span title="Password reset by email is not configured yet: contact a SkillUp administrator." style={{ fontSize: ".85rem", color: "#8065DF", cursor: "help" }}>
                Forgot password?
              </span>
            </div>

            <button type="submit" className="login-submit" disabled={loading}>
              <span>{loading ? "Signing in..." : `Sign in as ${role}`}</span>
              <ArrowRight size={19} />
            </button>
          </form>
          {error && (
            <p className="login-error" role="alert">
              {error}
            </p>
          )}
          {accountStatus?.code === "RECRUITER_PENDING" && (
            <div role="status" style={{ marginTop: 12, padding: "14px 16px", borderRadius: 14, background: "#FEF3E2", color: "#8F5A12", fontSize: ".9rem" }}>
              <strong style={{ display: "block", marginBottom: 4 }}>Account awaiting approval</strong>
              Your recruiter account is waiting for approval by a SkillUp administrator.
              You will be able to sign in and use the recruiter space as soon as it is approved.
            </div>
          )}
          {accountStatus?.code === "RECRUITER_REJECTED" && (
            <div role="alert" style={{ marginTop: 12, padding: "14px 16px", borderRadius: 14, background: "#FDECEC", color: "#A93434", fontSize: ".9rem" }}>
              <strong style={{ display: "block", marginBottom: 4 }}>Recruiter request rejected</strong>
              An administrator rejected your recruiter request, so the recruiter space is not available.
              {accountStatus.reason && <span style={{ display: "block", marginTop: 6 }}>Reason: {accountStatus.reason}</span>}
            </div>
          )}

          <div className="login-register">
            New to SkillUp?
            <Link to="/register"> Create an account</Link>
          </div>

          <div className="login-terms">
            By continuing, you agree to SkillUp's
            <Link to="/terms"> Terms of Service</Link>
            {" "}and{" "}
            <Link to="/privacy"> Privacy Policy</Link>.
          </div>

        </div>

        {/* RIGHT SIDE - NORMAL WELCOME PANEL */}
        <div className="login-welcome">

          <div className="welcome-decoration decoration-one" />
          <div className="welcome-decoration decoration-two" />

          <div className="welcome-content">

            <span className="welcome-badge">
              <span className="welcome-dot" />
              AI recruitment, made human
            </span>

            <h2>
              Your talent.
              <br />
              Your opportunity.
              <br />
              Your future.
            </h2>

            <p>
              SkillUp connects talented candidates with
              the right opportunities through smarter
              recruitment.
            </p>

            <div className="welcome-highlight">
              <span className="highlight-icon">✧</span>

              <div>
                <strong>Discover your potential.</strong>
                <p>
                  Make your next career move with confidence.
                </p>
              </div>
            </div>

          </div>

          <div className="welcome-bottom">
            <span>SkillUp.</span>
            <span>Find your talent. Build your future.</span>
          </div>

        </div>

      </section>
    </main>
  );
}

export default Login;
