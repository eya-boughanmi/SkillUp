import { useEffect, useRef, useState } from "react";
import { Link, NavLink, Outlet, useLocation, useNavigate } from "react-router";
import { AnimatePresence, motion } from "framer-motion";
import {
  LayoutDashboard, BriefcaseBusiness, FileText, Bookmark, UserRound, Settings, LogOut, Bell, ChevronRight,
  Menu, X, Fingerprint, Brain, UsersRound, Building2, ShieldCheck, Tags, ClipboardList, CheckCheck,
} from "lucide-react";
import { useAuth } from "../../context/AuthContext";
import { api } from "../../services/api";
import { initials, timeAgo } from "../ui";
import "../../pages/candidate/CandidateDashboard.css";
import "./workspace.css";

const NAV = {
  CANDIDATE: {
    label: "Candidate account",
    sections: [
      { title: "WORKSPACE", items: [
        { label: "Overview", icon: LayoutDashboard, path: "/candidate/dashboard", end: true },
        { label: "Find Jobs", icon: BriefcaseBusiness, path: "/candidate/jobs" },
        { label: "My Applications", icon: FileText, path: "/candidate/applications" },
        { label: "Saved Jobs", icon: Bookmark, path: "/candidate/saved-jobs" },
      ] },
      { title: "MY SKILLS", items: [
        { label: "My Profile & CV", icon: UserRound, path: "/candidate/profile" },
        { label: "Skill Passport", icon: Fingerprint, path: "/candidate/passport" },
        { label: "Working Styles", icon: Brain, path: "/candidate/assessment" },
      ] },
    ],
    settings: "/candidate/settings",
  },
  RECRUITER: {
    label: "Recruiter account",
    sections: [
      { title: "RECRUITMENT", items: [
        { label: "Overview", icon: LayoutDashboard, path: "/recruiter/dashboard", end: true },
        { label: "My Jobs", icon: BriefcaseBusiness, path: "/recruiter/jobs" },
        { label: "Applications", icon: FileText, path: "/recruiter/applications" },
        { label: "Candidates", icon: UsersRound, path: "/recruiter/candidates" },
      ] },
      { title: "COMPANY", items: [
        { label: "Company & Profile", icon: Building2, path: "/recruiter/company" },
      ] },
    ],
    settings: "/recruiter/settings",
  },
  ADMIN: {
    label: "Administrator",
    sections: [
      { title: "PLATFORM", items: [
        { label: "Overview", icon: LayoutDashboard, path: "/admin/dashboard", end: true },
        { label: "Users", icon: UsersRound, path: "/admin/users" },
        { label: "Verifications", icon: ShieldCheck, path: "/admin/verifications" },
        { label: "Companies", icon: Building2, path: "/admin/companies" },
        { label: "Jobs & Applications", icon: BriefcaseBusiness, path: "/admin/jobs" },
      ] },
      { title: "CONTENT", items: [
        { label: "Categories & Skills", icon: Tags, path: "/admin/taxonomy" },
        { label: "Assessment", icon: ClipboardList, path: "/admin/assessment" },
      ] },
    ],
    settings: "/admin/settings",
  },
};

function titleFor(pathname, sections) {
  for (const s of sections) for (const i of s.items) if (pathname === i.path || pathname.startsWith(i.path + "/")) return i.label;
  if (pathname.endsWith("/settings")) return "Settings";
  if (pathname.endsWith("/notifications")) return "Notifications";
  return "Workspace";
}

function WorkspaceLayout({ role }) {
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [notifOpen, setNotifOpen] = useState(false);
  const [unread, setUnread] = useState(0);
  const [notifs, setNotifs] = useState([]);
  const { user, logout } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();
  const panelRef = useRef(null);
  const config = NAV[role];
  const name = user?.fullName || "SkillUp user";

  useEffect(() => {
    let alive = true;
    const tick = () => api.get("/api/notifications/unread-count").then((r) => alive && setUnread(r.unread)).catch(() => {});
    tick();
    const id = setInterval(tick, 45000);
    return () => { alive = false; clearInterval(id); };
  }, [location.pathname]);

  useEffect(() => {
    if (!notifOpen) return;
    api.get("/api/notifications?size=8").then((r) => { setNotifs(r.items); setUnread(r.unread); }).catch(() => {});
    const close = (e) => panelRef.current && !panelRef.current.contains(e.target) && setNotifOpen(false);
    document.addEventListener("mousedown", close);
    return () => document.removeEventListener("mousedown", close);
  }, [notifOpen]);

  const openNotification = async (n) => {
    if (!n.read) await api.put(`/api/notifications/${n.id}/read`).catch(() => {});
    setNotifOpen(false);
    if (n.link) navigate(n.link);
  };

  const readAll = async () => {
    await api.put("/api/notifications/read-all").catch(() => {});
    setNotifs((l) => l.map((n) => ({ ...n, read: true })));
    setUnread(0);
  };

  const doLogout = () => {
    logout();
    navigate("/login");
  };

  return (
    <div className="candidate-dashboard workspace">
      {sidebarOpen && <button className="cd-sidebar-overlay" aria-label="Close menu" onClick={() => setSidebarOpen(false)} />}

      <aside className={`cd-sidebar ${sidebarOpen ? "is-open" : ""}`}>
        <div className="cd-brand">
          <Link to="/" className="cd-logo">Skill<span>Up</span><span className="cd-logo-dot" /></Link>
          <button className="cd-mobile-close" onClick={() => setSidebarOpen(false)} aria-label="Close navigation"><X size={20} /></button>
        </div>

        <div className="ws-nav-scroll">
          {config.sections.map((section) => (
            <div key={section.title}>
              <div className="cd-sidebar-label">{section.title}</div>
              <nav className="cd-navigation">
                {section.items.map((item) => {
                  const Icon = item.icon;
                  return (
                    <NavLink key={item.path} to={item.path} end={item.end}
                      className={({ isActive }) => `cd-nav-link ${isActive ? "active" : ""}`} onClick={() => setSidebarOpen(false)}>
                      <Icon size={19} strokeWidth={1.8} /><span>{item.label}</span>
                    </NavLink>
                  );
                })}
              </nav>
            </div>
          ))}
        </div>

        <div className="cd-sidebar-bottom">
          <div className="cd-sidebar-label">PREFERENCES</div>
          <NavLink to={config.settings} className={({ isActive }) => `cd-nav-link ${isActive ? "active" : ""}`} onClick={() => setSidebarOpen(false)}>
            <Settings size={19} /><span>Settings</span>
          </NavLink>
          <div className="cd-sidebar-profile">
            <div className="cd-avatar">{initials(name)}</div>
            <div className="cd-sidebar-user">
              <strong>{name}</strong>
              <span>{role === "RECRUITER" && user?.companyName ? user.companyName : config.label}</span>
            </div>
          </div>
          <button type="button" className="cd-logout ws-logout" onClick={doLogout}><LogOut size={18} /><span>Log out</span></button>
        </div>
      </aside>

      <main className="cd-main">
        <header className="cd-topbar">
          <button className="cd-menu-button" onClick={() => setSidebarOpen(true)} aria-label="Open navigation"><Menu size={22} /></button>
          <div className="cd-breadcrumb">
            <span>Workspace</span><ChevronRight size={15} /><strong>{titleFor(location.pathname, config.sections)}</strong>
          </div>
          <div className="cd-topbar-actions">
            <div className="ws-notif-wrap" ref={panelRef}>
              <button className="cd-notification ws-bell" aria-label={`Notifications (${unread} unread)`} onClick={() => setNotifOpen((o) => !o)}>
                <Bell size={19} />
                {unread > 0 && <motion.b className="ws-bell-count" initial={{ scale: 0 }} animate={{ scale: 1 }}>{unread > 9 ? "9+" : unread}</motion.b>}
              </button>
              <AnimatePresence>
                {notifOpen && (
                  <motion.div className="ws-notif-panel" initial={{ opacity: 0, y: -8, scale: 0.97 }} animate={{ opacity: 1, y: 0, scale: 1 }} exit={{ opacity: 0, y: -8 }}>
                    <div className="ws-notif-head">
                      <strong>Notifications</strong>
                      <button className="sk-btn ghost sm" onClick={readAll}><CheckCheck size={14} /> Mark all read</button>
                    </div>
                    {notifs.length === 0 && <p className="sk-muted sk-small" style={{ padding: "18px 16px" }}>You're all caught up ✨</p>}
                    {notifs.map((n) => (
                      <button key={n.id} className={`ws-notif-item ${n.read ? "" : "unread"}`} onClick={() => openNotification(n)}>
                        <strong>{n.title}</strong>
                        {n.message && <span>{n.message}</span>}
                        <small>{timeAgo(n.createdAt)}</small>
                      </button>
                    ))}
                  </motion.div>
                )}
              </AnimatePresence>
            </div>
            <div className="cd-top-avatar">{initials(name)}</div>
          </div>
        </header>

        <AnimatePresence mode="wait">
          <motion.div key={location.pathname} initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} transition={{ duration: 0.18 }}>
            <Outlet />
          </motion.div>
        </AnimatePresence>
      </main>
    </div>
  );
}

export default WorkspaceLayout;
