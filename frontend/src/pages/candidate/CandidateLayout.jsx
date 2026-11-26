
import { useState } from "react";
import { Link, NavLink, Outlet, useLocation } from "react-router";
import {
    LayoutDashboard,
    BriefcaseBusiness,
    FileText,
    Bookmark,
    UserRound,
    Settings,
    LogOut,
    Search,
    Bell,
    ChevronRight,
    MoreHorizontal,
    Menu,
    X,
} from "lucide-react";

import "./CandidateDashboard.css";

const navigation = [
    { label: "Overview", icon: LayoutDashboard, path: "/candidate/dashboard", end: true },
    { label: "Find Jobs", icon: BriefcaseBusiness, path: "/candidate/jobs" },
    { label: "My Applications", icon: FileText, path: "/candidate/applications" },
    { label: "Saved Jobs", icon: Bookmark, path: "/candidate/saved-jobs" },
    { label: "My Profile", icon: UserRound, path: "/candidate/profile" },
];

const pageTitles = {
    "/candidate/dashboard": "Overview",
    "/candidate/jobs": "Find Jobs",
    "/candidate/applications": "My Applications",
    "/candidate/saved-jobs": "Saved Jobs",
    "/candidate/profile": "My Profile",
    "/candidate/settings": "Settings",
};

function CandidateLayout() {
    const [sidebarOpen, setSidebarOpen] = useState(false);
    const location = useLocation();

    const storedUser = JSON.parse(
        localStorage.getItem("skillupUser") || "{}"
    );

    const candidateName = storedUser.fullName || "Candidate";

    const candidateInitials = candidateName
        .trim()
        .split(/\s+/)
        .slice(0, 2)
        .map((part) => part[0])
        .join("")
        .toUpperCase();

    const currentTitle =
        pageTitles[location.pathname] ||
        (location.pathname.startsWith("/candidate/jobs/")
            ? "Job Details"
            : "Candidate Workspace");

    return (
        <div className="candidate-dashboard">

            {sidebarOpen && (
                <button
                    className="cd-sidebar-overlay"
                    aria-label="Close menu"
                    onClick={() => setSidebarOpen(false)}
                />
            )}

            {/* SIDEBAR */}
            <aside className={`cd-sidebar ${sidebarOpen ? "is-open" : ""}`}>

                <div className="cd-brand">
                    <Link to="/" className="cd-logo">
                        Skill<span>Up</span>
                        <span className="cd-logo-dot" />
                    </Link>

                    <button
                        className="cd-mobile-close"
                        onClick={() => setSidebarOpen(false)}
                        aria-label="Close navigation"
                    >
                        <X size={20} />
                    </button>
                </div>

                <div className="cd-sidebar-label">WORKSPACE</div>

                <nav className="cd-navigation">
                    {navigation.map((item) => {
                        const Icon = item.icon;

                        return (
                            <NavLink
                                key={item.path}
                                to={item.path}
                                end={item.end}
                                className={({ isActive }) =>
                                    `cd-nav-link ${isActive ? "active" : ""}`
                                }
                                onClick={() => setSidebarOpen(false)}
                            >
                                <Icon size={19} strokeWidth={1.8} />
                                <span>{item.label}</span>

                                {item.label === "My Applications" && (
                                    <span className="cd-nav-count">12</span>
                                )}
                            </NavLink>
                        );
                    })}
                </nav>

                <div className="cd-sidebar-bottom">

                    <div className="cd-sidebar-label">PREFERENCES</div>

                    <NavLink
                        to="/candidate/settings"
                        className={({ isActive }) =>
                            `cd-nav-link ${isActive ? "active" : ""}`
                        }
                        onClick={() => setSidebarOpen(false)}
                    >
                        <Settings size={19} />
                        <span>Settings</span>
                    </NavLink>

                    <div className="cd-sidebar-profile">
                        <div className="cd-avatar">{candidateInitials}</div>

                        <div className="cd-sidebar-user">
                            <strong>{candidateName}</strong>
                            <span>Candidate account</span>
                        </div>

                        <button aria-label="Account options">
                            <MoreHorizontal size={19} />
                        </button>
                    </div>

                    <Link to="/login" className="cd-logout">
                        <LogOut size={18} />
                        <span>Log out</span>
                    </Link>
                </div>
            </aside>

            {/* MAIN CONTENT */}
            <main className="cd-main">

                {/* TOPBAR */}
                <header className="cd-topbar">

                    <button
                        className="cd-menu-button"
                        onClick={() => setSidebarOpen(true)}
                        aria-label="Open navigation"
                    >
                        <Menu size={22} />
                    </button>

                    <div className="cd-breadcrumb">
                        <span>Workspace</span>
                        <ChevronRight size={15} />
                        <strong>{currentTitle}</strong>
                    </div>

                    <div className="cd-topbar-actions">

                        <label className="cd-search">
                            <Search size={17} />
                            <input
                                type="search"
                                placeholder="Search anything..."
                            />
                            <kbd>⌘ K</kbd>
                        </label>

                        <button
                            className="cd-notification"
                            aria-label="Notifications"
                        >
                            <Bell size={19} />
                            <span />
                        </button>

                        <div className="cd-top-avatar">
                            {candidateInitials}
                        </div>
                    </div>
                </header>

                {/* PAGE CONTENT CHANGES HERE */}
                <Outlet />

            </main>
        </div>
    );
}

export default CandidateLayout;
