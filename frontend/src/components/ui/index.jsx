/* eslint-disable react-refresh/only-export-components */
import { createContext, useCallback, useContext, useEffect, useRef, useState } from "react";
import { AnimatePresence, animate, motion, useInView, useReducedMotion } from "framer-motion";
import { CheckCircle2, AlertCircle, X, Inbox } from "lucide-react";
import "./ui.css";

// ------------------------------------------------------------------ helpers

export function formatDate(value, withTime = false) {
  if (!value) return "—";
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return "—";
  return d.toLocaleDateString("en-GB", { day: "2-digit", month: "short", year: "numeric",
    ...(withTime ? { hour: "2-digit", minute: "2-digit" } : {}) });
}

export function timeAgo(value) {
  if (!value) return "";
  const diff = (Date.now() - new Date(value).getTime()) / 1000;
  if (diff < 60) return "just now";
  if (diff < 3600) return `${Math.floor(diff / 60)} min ago`;
  if (diff < 86400) return `${Math.floor(diff / 3600)} h ago`;
  if (diff < 86400 * 30) return `${Math.floor(diff / 86400)} d ago`;
  return formatDate(value);
}

export function initials(name = "") {
  return name.trim().split(/\s+/).slice(0, 2).map((p) => p[0] || "").join("").toUpperCase() || "SU";
}

export const label = (v) => (v ? String(v).replace(/_/g, " ").toLowerCase().replace(/^\w/, (c) => c.toUpperCase()) : "—");

export function salary(job) {
  if (!job?.salaryMin && !job?.salaryMax) return "Salary not specified";
  const fmt = (n) => Number(n).toLocaleString("en-US");
  const cur = job.salaryCurrency || "";
  const per = job.salaryPeriod === "YEAR" ? "/year" : job.salaryPeriod === "MONTH" ? "/month" : "";
  if (job.salaryMin && job.salaryMax) return `${fmt(job.salaryMin)} – ${fmt(job.salaryMax)} ${cur}${per}`;
  return `${fmt(job.salaryMin || job.salaryMax)} ${cur}${per}`;
}

const STATUS_TONES = {
  APPLIED: ["b-blue", "Applied"], IN_REVIEW: ["b-violet", "In review"], SHORTLISTED: ["b-peach", "Shortlisted"],
  INTERVIEW: ["b-amber", "Interview"], OFFERED: ["b-green", "Offer"], HIRED: ["b-green", "Hired"],
  REJECTED: ["b-red", "Not selected"], WITHDRAWN: ["b-gray", "Withdrawn"],
  DRAFT: ["b-gray", "Draft"], PUBLISHED: ["b-green", "Published"], CLOSED: ["b-amber", "Closed"], ARCHIVED: ["b-gray", "Archived"],
  PENDING: ["b-amber", "Pending"], APPROVED: ["b-green", "Approved"],
  COMPLETED: ["b-green", "Completed"], IN_PROGRESS: ["b-violet", "In progress"], FAILED: ["b-red", "Failed"],
  DETECTED: ["b-gray", "Detected"], MULTIPLE_PROJECTS: ["b-violet", "Used in multiple projects"], STRONG_EVIDENCE: ["b-green", "Strong evidence"],
};

export function StatusBadge({ status, text }) {
  const [tone, lbl] = STATUS_TONES[status] || ["b-gray", label(status)];
  return <span className={`sk-badge ${tone}`}><span className="dot" />{text || lbl}</span>;
}

export function Badge({ tone = "violet", children }) {
  return <span className={`sk-badge b-${tone}`}>{children}</span>;
}

// ------------------------------------------------------------------ data hook

/** Charge des données asynchrones ; reload() pour rafraîchir après une action. */
export function useAsync(fn, deps = []) {
  const [state, setState] = useState({ data: null, error: null, loading: true });
  const [version, setVersion] = useState(0);
  useEffect(() => {
    let alive = true; // ignore les réponses d'une requête devenue obsolète
    fn()
      .then((data) => alive && setState({ data, error: null, loading: false }))
      .catch((error) => alive && setState({ data: null, error, loading: false }));
    return () => { alive = false; };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...deps, version]);
  const reload = useCallback(() => setVersion((v) => v + 1), []);
  const setData = useCallback((updater) => setState((s) => ({ ...s, data: typeof updater === "function" ? updater(s.data) : updater })), []);
  return { ...state, reload, setData };
}

// ------------------------------------------------------------------ layout

export function Page({ children }) {
  const reduce = useReducedMotion();
  return (
    <motion.div className="sk-page sk-stack"
      initial={reduce ? false : { opacity: 0, y: 14 }} animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.4, ease: [0.22, 1, 0.36, 1] }}>
      {children}
    </motion.div>
  );
}

export function PageHeader({ eyebrow, title, subtitle, actions, children }) {
  const reduce = useReducedMotion();
  return (
    <section className="sk-header">
      <motion.span className="sk-blob b1" animate={reduce ? {} : { y: [0, 14, 0], x: [0, -8, 0] }} transition={{ duration: 9, repeat: Infinity }} />
      <motion.span className="sk-blob b2" animate={reduce ? {} : { y: [0, -10, 0] }} transition={{ duration: 7, repeat: Infinity }} />
      <motion.span className="sk-blob b3" animate={reduce ? {} : { scale: [1, 1.4, 1] }} transition={{ duration: 3, repeat: Infinity }} />
      {eyebrow && <span className="sk-eyebrow">{eyebrow}</span>}
      <h1>{title}</h1>
      {subtitle && <p>{subtitle}</p>}
      {children}
      {actions && <div className="sk-header-actions">{actions}</div>}
    </section>
  );
}

/** Apparition au scroll. */
export function Reveal({ children, delay = 0, className = "", as = "div" }) {
  const ref = useRef(null);
  const inView = useInView(ref, { once: true, margin: "-40px" });
  const reduce = useReducedMotion();
  const M = motion[as];
  return (
    <M ref={ref} className={className} initial={reduce ? false : { opacity: 0, y: 22 }}
      animate={inView || reduce ? { opacity: 1, y: 0 } : {}} transition={{ duration: 0.5, delay, ease: [0.22, 1, 0.36, 1] }}>
      {children}
    </M>
  );
}

export function Card({ title, subtitle, action, children, hover = false, className = "", ...rest }) {
  return (
    <div className={`sk-card ${hover ? "hover" : ""} ${className}`} {...rest}>
      {(title || action) && (
        <div className="sk-card-head">
          <div>{title && <h2>{title}</h2>}{subtitle && <div className="sk-muted sk-small">{subtitle}</div>}</div>
          {action}
        </div>
      )}
      {children}
    </div>
  );
}

export function Counter({ value, decimals = 0, suffix = "" }) {
  const ref = useRef(null);
  const reduce = useReducedMotion();
  useEffect(() => {
    const node = ref.current;
    const target = Number(value) || 0;
    if (!node) return;
    if (reduce) { node.textContent = target.toFixed(decimals) + suffix; return; }
    const controls = animate(0, target, { duration: 1.1, ease: "easeOut",
      onUpdate: (v) => { node.textContent = v.toFixed(decimals) + suffix; } });
    return () => controls.stop();
  }, [value, decimals, suffix, reduce]);
  return <span ref={ref}>0</span>;
}

export function StatCard({ icon: Icon, label: lbl, value, hint, tone = "violet", decimals = 0, suffix = "", delay = 0 }) {
  return (
    <Reveal delay={delay}>
      <div className={`sk-card hover sk-stat tone-${tone}`}>
        <div className="icon">{Icon && <Icon size={20} />}</div>
        <div className="value"><Counter value={value} decimals={decimals} suffix={suffix} /></div>
        <div className="label">{lbl}</div>
        {hint && <div className="hint">{hint}</div>}
      </div>
    </Reveal>
  );
}

export function ProgressBar({ value = 0, color }) {
  const reduce = useReducedMotion();
  return (
    <div className="sk-progress">
      <motion.div style={color ? { background: color } : undefined} initial={{ width: reduce ? `${value}%` : 0 }}
        animate={{ width: `${Math.max(0, Math.min(100, value))}%` }} transition={{ duration: 1, ease: "easeOut" }} />
    </div>
  );
}

export function scoreColor(score) {
  if (score == null) return "#C9C5D6";
  if (score >= 75) return "#25A56A";
  if (score >= 50) return "#8065DF";
  return "#F4A58C";
}

export function ScoreRing({ score, size = 96, stroke = 9, caption = "score" }) {
  const reduce = useReducedMotion();
  const r = (size - stroke) / 2;
  const c = 2 * Math.PI * r;
  const pct = score == null ? 0 : Math.max(0, Math.min(100, score));
  return (
    <div className="sk-ring" style={{ width: size, height: size }}>
      <svg width={size} height={size} style={{ transform: "rotate(-90deg)" }} aria-hidden="true">
        <circle cx={size / 2} cy={size / 2} r={r} fill="none" stroke="#F0EDF7" strokeWidth={stroke} />
        <motion.circle cx={size / 2} cy={size / 2} r={r} fill="none" stroke={scoreColor(score)} strokeWidth={stroke}
          strokeLinecap="round" strokeDasharray={c} initial={{ strokeDashoffset: reduce ? c * (1 - pct / 100) : c }}
          animate={{ strokeDashoffset: c * (1 - pct / 100) }} transition={{ duration: 1.2, ease: "easeOut" }} />
      </svg>
      <div className="val" style={{ fontSize: size * 0.24 }}>
        {score == null ? "—" : <Counter value={score} />}
        <small>{caption}</small>
      </div>
    </div>
  );
}

// ------------------------------------------------------------------ controls

export function Button({ variant = "primary", size, icon: Icon, children, loading, className = "", ...rest }) {
  return (
    <motion.button whileTap={{ scale: 0.96 }} className={`sk-btn ${variant} ${size || ""} ${className}`} disabled={loading || rest.disabled} {...rest}>
      {loading ? <Spinner /> : Icon && <Icon size={16} />}
      {children}
    </motion.button>
  );
}

function Spinner() {
  return (
    <motion.span style={{ width: 14, height: 14, borderRadius: "50%", border: "2px solid currentColor", borderTopColor: "transparent", display: "inline-block" }}
      animate={{ rotate: 360 }} transition={{ duration: 0.8, repeat: Infinity, ease: "linear" }} />
  );
}

export function Toggle({ on, onChange, label: lbl, disabled }) {
  return (
    <button type="button" role="switch" aria-checked={!!on} aria-label={lbl} disabled={disabled}
      className={`sk-toggle ${on ? "on" : ""}`} onClick={() => onChange(!on)} />
  );
}

export function Field({ label: lbl, hint, error, children, full }) {
  return (
    <div className={`sk-field ${full ? "full" : ""}`}>
      {lbl && <label>{lbl}</label>}
      {children}
      {error ? <span className="err">{error}</span> : hint && <span className="hint">{hint}</span>}
    </div>
  );
}

export function TagInput({ value = [], onChange, suggestions = [], placeholder = "Type and press Enter" }) {
  const [text, setText] = useState("");
  const add = (t) => {
    const v = t.trim();
    if (!v || value.some((x) => x.toLowerCase() === v.toLowerCase())) return;
    onChange([...value, v]);
    setText("");
  };
  const matches = text
    ? suggestions.filter((s) => s.toLowerCase().includes(text.toLowerCase()) && !value.includes(s)).slice(0, 8)
    : [];
  return (
    <div>
      <div className="sk-taginput">
        {value.map((t) => (
          <span key={t} className="sk-tag">{t}
            <button type="button" aria-label={`Remove ${t}`} onClick={() => onChange(value.filter((x) => x !== t))}><X size={13} /></button>
          </span>
        ))}
        <input value={text} placeholder={placeholder} onChange={(e) => setText(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === "Enter" || e.key === ",") { e.preventDefault(); add(text); }
            if (e.key === "Backspace" && !text && value.length) onChange(value.slice(0, -1));
          }} />
      </div>
      {matches.length > 0 && (
        <div className="sk-suggest">{matches.map((s) => <button type="button" key={s} onClick={() => add(s)}>+ {s}</button>)}</div>
      )}
    </div>
  );
}

export function Tabs({ tabs, value, onChange }) {
  return (
    <div className="sk-tabs" role="tablist">
      {tabs.map((t) => (
        <button key={t.value} role="tab" aria-selected={value === t.value} className={value === t.value ? "active" : ""} onClick={() => onChange(t.value)}>
          {value === t.value && <motion.span layoutId="sk-tab-pill" className="pill" transition={{ type: "spring", stiffness: 400, damping: 32 }} />}
          <span>{t.label}{t.count != null ? ` · ${t.count}` : ""}</span>
        </button>
      ))}
    </div>
  );
}

// ------------------------------------------------------------------ états

export function Loader({ text = "Loading..." }) {
  const reduce = useReducedMotion();
  const colors = ["#8065DF", "#B49CF5", "#F4A58C"];
  return (
    <div className="sk-loader" role="status">
      <div className="dots">
        {colors.map((c, i) => (
          <motion.span key={c} style={{ background: c }} animate={reduce ? {} : { y: [0, -12, 0] }}
            transition={{ duration: 0.7, repeat: Infinity, delay: i * 0.12 }} />
        ))}
      </div>
      {text}
    </div>
  );
}

export function EmptyState({ icon: Icon = Inbox, title, text, action }) {
  return (
    <div className="sk-empty">
      <motion.div className="art" initial={{ scale: 0.6, rotate: -10 }} animate={{ scale: 1, rotate: 0 }} transition={{ type: "spring", stiffness: 260, damping: 14 }}>
        <Icon size={30} />
      </motion.div>
      <h3>{title}</h3>
      {text && <p style={{ margin: "0 auto 14px", maxWidth: 420 }}>{text}</p>}
      {action}
    </div>
  );
}

export function Alert({ type = "info", children }) {
  const Icon = type === "success" ? CheckCircle2 : AlertCircle;
  return <div className={`sk-alert ${type}`} role={type === "error" ? "alert" : "status"}><Icon size={17} style={{ flex: "none", marginTop: 1 }} /><div>{children}</div></div>;
}

export function ErrorState({ error, onRetry }) {
  return (
    <Alert type="error">
      {error?.message || "Something went wrong."}{" "}
      {onRetry && <button className="sk-btn ghost sm" onClick={onRetry}>Retry</button>}
    </Alert>
  );
}

export function Modal({ open, onClose, title, subtitle, children, wide }) {
  useEffect(() => {
    if (!open) return;
    const onKey = (e) => e.key === "Escape" && onClose?.();
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [open, onClose]);
  return (
    <AnimatePresence>
      {open && (
        <motion.div className="sk-modal-backdrop" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} onMouseDown={onClose}>
          <motion.div className={`sk-modal ${wide ? "wide" : ""}`} role="dialog" aria-modal="true" aria-label={title}
            initial={{ opacity: 0, y: 30, scale: 0.96 }} animate={{ opacity: 1, y: 0, scale: 1 }} exit={{ opacity: 0, y: 20, scale: 0.97 }}
            transition={{ type: "spring", stiffness: 320, damping: 28 }} onMouseDown={(e) => e.stopPropagation()}>
            <div className="sk-modal-head">
              <div><h2>{title}</h2>{subtitle && <div className="sk-muted sk-small">{subtitle}</div>}</div>
              <button className="sk-btn ghost icon" onClick={onClose} aria-label="Close"><X size={18} /></button>
            </div>
            {children}
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  );
}

// ------------------------------------------------------------------ toasts

const ToastContext = createContext({ notify: () => {} });

export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([]);
  const notify = useCallback((message, type = "success") => {
    const id = Math.random().toString(36).slice(2);
    setToasts((t) => [...t, { id, message, type }]);
    setTimeout(() => setToasts((t) => t.filter((x) => x.id !== id)), 3800);
  }, []);
  return (
    <ToastContext.Provider value={{ notify }}>
      {children}
      <div className="sk-toasts" aria-live="polite">
        <AnimatePresence>
          {toasts.map((t) => (
            <motion.div key={t.id} className={`sk-toast ${t.type}`} layout initial={{ opacity: 0, x: 60, scale: 0.9 }}
              animate={{ opacity: 1, x: 0, scale: 1 }} exit={{ opacity: 0, x: 60 }}>
              {t.type === "error" ? <AlertCircle size={18} /> : <CheckCircle2 size={18} />}{t.message}
            </motion.div>
          ))}
        </AnimatePresence>
      </div>
    </ToastContext.Provider>
  );
}

export function useToast() {
  return useContext(ToastContext);
}

/** Exécute une action avec retour visuel (toast succès / erreur). */
export function useAction() {
  const { notify } = useToast();
  const [busy, setBusy] = useState(false);
  const run = useCallback(async (fn, success) => {
    setBusy(true);
    try {
      const r = await fn();
      if (success) notify(success, "success");
      return r;
    } catch (e) {
      notify(e.message || "Action failed", "error");
      return undefined;
    } finally {
      setBusy(false);
    }
  }, [notify]);
  return [run, busy];
}
