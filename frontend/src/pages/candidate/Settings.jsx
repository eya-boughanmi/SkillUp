
import { useState } from "react";
import { motion } from "framer-motion";
import {
  UserRound,
  LockKeyhole,
  Bell,
  ShieldCheck,
  Eye,
  EyeOff,
  Mail,
  Smartphone,
  BriefcaseBusiness,
  CalendarDays,
  Save,
  CheckCircle2,
  AlertTriangle,
  Trash2,
  ChevronRight,
} from "lucide-react";

import "./Settings.css";

function Settings() {
  const [activeTab, setActiveTab] = useState("account");
  const [showPassword, setShowPassword] = useState(false);
  const [showNewPassword, setShowNewPassword] = useState(false);
  const [saved, setSaved] = useState(false);

  const [notifications, setNotifications] = useState({
    applicationUpdates: true,
    jobRecommendations: true,
    interviewReminders: true,
    newsletter: false,
    emailNotifications: true,
    pushNotifications: false,
  });

  const [passwords, setPasswords] = useState({
    current: "",
    new: "",
    confirm: "",
  });

  const [account, setAccount] = useState({
    language: "English",
    timezone: "Africa/Tunis",
  });

  const tabs = [
    { id: "account", label: "Account", icon: UserRound },
    { id: "password", label: "Password", icon: LockKeyhole },
    { id: "notifications", label: "Notifications", icon: Bell },
    { id: "privacy", label: "Privacy & Security", icon: ShieldCheck },
  ];

  const toggleNotification = (key) => {
    setNotifications((previous) => ({
      ...previous,
      [key]: !previous[key],
    }));
  };

  const handleSave = () => {
    localStorage.setItem(
      "skillupNotifications",
      JSON.stringify(notifications)
    );

    localStorage.setItem("skillupSettings", JSON.stringify(account));

    setSaved(true);
    setTimeout(() => setSaved(false), 3000);
  };

  const handlePasswordSave = (event) => {
    event.preventDefault();

    if (!passwords.current || !passwords.new || !passwords.confirm) {
      alert("Please complete all password fields.");
      return;
    }

    if (passwords.new.length < 8) {
      alert("Your new password must contain at least 8 characters.");
      return;
    }

    if (passwords.new !== passwords.confirm) {
      alert("The new passwords do not match.");
      return;
    }

    alert(
      "Password validation successful. Connect this form to your backend to update your password."
    );

    setPasswords({ current: "", new: "", confirm: "" });
  };

  const renderToggle = (key, title, description) => (
    <div className="st-toggle-row" key={key}>
      <div className="st-toggle-info">
        <h4>{title}</h4>
        <p>{description}</p>
      </div>

      <button
        type="button"
        className={`st-switch ${notifications[key] ? "st-switch-on" : ""}`}
        onClick={() => toggleNotification(key)}
        aria-label={`Toggle ${title}`}
        aria-pressed={notifications[key]}
      >
        <span />
      </button>
    </div>
  );

  return (
    <div className="cd-content st-page">
      <motion.div
        className="st-page-header"
        initial={{ opacity: 0, y: 12 }}
        animate={{ opacity: 1, y: 0 }}
      >
        <div>
          <span className="st-eyebrow">PREFERENCES & CONTROL</span>
          <h1>Settings</h1>
          <p>Manage your account, notifications and privacy preferences.</p>
        </div>
      </motion.div>

      {saved && (
        <div className="st-success">
          <CheckCircle2 size={17} />
          Your preferences have been saved successfully.
        </div>
      )}

      <div className="st-layout">
        {/* SETTINGS NAVIGATION */}
        <aside className="st-navigation">
          <span className="st-nav-title">SETTINGS MENU</span>

          {tabs.map((tab) => {
            const Icon = tab.icon;

            return (
              <button
                key={tab.id}
                className={`st-nav-item ${
                  activeTab === tab.id ? "st-nav-active" : ""
                }`}
                onClick={() => setActiveTab(tab.id)}
              >
                <Icon size={18} />
                <span>{tab.label}</span>
                <ChevronRight size={15} />
              </button>
            );
          })}
        </aside>

        {/* SETTINGS CONTENT */}
        <main className="st-content">
          {activeTab === "account" && (
            <section className="st-panel">
              <div className="st-panel-heading">
                <div className="st-heading-icon">
                  <UserRound size={19} />
                </div>
                <div>
                  <h2>Account Preferences</h2>
                  <p>Customize your SkillUp experience.</p>
                </div>
              </div>

              <div className="st-setting-block">
                <div>
                  <h3>Language</h3>
                  <p>Choose the language used across the platform.</p>
                </div>

                <select
                  value={account.language}
                  onChange={(e) =>
                    setAccount({ ...account, language: e.target.value })
                  }
                >
                  <option>English</option>
                  <option>Français</option>
                  <option>العربية</option>
                </select>
              </div>

              <div className="st-setting-block">
                <div>
                  <h3>Timezone</h3>
                  <p>Set your local timezone.</p>
                </div>

                <select
                  value={account.timezone}
                  onChange={(e) =>
                    setAccount({ ...account, timezone: e.target.value })
                  }
                >
                  <option value="Africa/Tunis">Africa / Tunis (GMT+1)</option>
                  <option value="Europe/Paris">Europe / Paris</option>
                  <option value="Europe/London">Europe / London</option>
                </select>
              </div>

              <div className="st-info-box">
                <Mail size={18} />
                <div>
                  <h4>Email preferences</h4>
                  <p>
                    Your account email is managed through your profile.
                    Contact support if you need to change it.
                  </p>
                </div>
              </div>
            </section>
          )}

          {activeTab === "password" && (
            <section className="st-panel">
              <div className="st-panel-heading">
                <div className="st-heading-icon st-icon-peach">
                  <LockKeyhole size={19} />
                </div>
                <div>
                  <h2>Change Password</h2>
                  <p>Keep your account protected with a strong password.</p>
                </div>
              </div>

              <form className="st-password-form" onSubmit={handlePasswordSave}>
                <div className="st-password-field">
                  <label>Current password</label>
                  <div>
                    <input
                      type={showPassword ? "text" : "password"}
                      value={passwords.current}
                      onChange={(e) =>
                        setPasswords({
                          ...passwords,
                          current: e.target.value,
                        })
                      }
                      placeholder="Enter current password"
                    />
                    <button
                      type="button"
                      onClick={() => setShowPassword(!showPassword)}
                    >
                      {showPassword ? <EyeOff size={17} /> : <Eye size={17} />}
                    </button>
                  </div>
                </div>

                <div className="st-password-field">
                  <label>New password</label>
                  <div>
                    <input
                      type={showNewPassword ? "text" : "password"}
                      value={passwords.new}
                      onChange={(e) =>
                        setPasswords({
                          ...passwords,
                          new: e.target.value,
                        })
                      }
                      placeholder="Enter new password"
                    />
                    <button
                      type="button"
                      onClick={() => setShowNewPassword(!showNewPassword)}
                    >
                      {showNewPassword ? (
                        <EyeOff size={17} />
                      ) : (
                        <Eye size={17} />
                      )}
                    </button>
                  </div>
                </div>

                <div className="st-password-field">
                  <label>Confirm new password</label>
                  <input
                    type="password"
                    value={passwords.confirm}
                    onChange={(e) =>
                      setPasswords({
                        ...passwords,
                        confirm: e.target.value,
                      })
                    }
                    placeholder="Confirm your new password"
                  />
                </div>

                <div className="st-password-hint">
                  <LockKeyhole size={16} />
                  Your password should contain at least 8 characters.
                </div>

                <button className="st-primary-btn" type="submit">
                  <Save size={16} />
                  Update password
                </button>
              </form>
            </section>
          )}

          {activeTab === "notifications" && (
            <section className="st-panel">
              <div className="st-panel-heading">
                <div className="st-heading-icon st-icon-peach">
                  <Bell size={19} />
                </div>
                <div>
                  <h2>Notification Preferences</h2>
                  <p>Choose what updates you want to receive.</p>
                </div>
              </div>

              <div className="st-notification-group">
                <span className="st-group-label">JOB & APPLICATIONS</span>

                {renderToggle(
                  "applicationUpdates",
                  "Application updates",
                  "Get notified when your application status changes."
                )}

                {renderToggle(
                  "jobRecommendations",
                  "Job recommendations",
                  "Receive opportunities matching your profile."
                )}

                {renderToggle(
                  "interviewReminders",
                  "Interview reminders",
                  "Never miss an upcoming interview."
                )}

                {renderToggle(
                  "newsletter",
                  "SkillUp newsletter",
                  "Receive news, tips and career advice."
                )}
              </div>

              <div className="st-notification-group">
                <span className="st-group-label">DELIVERY CHANNELS</span>

                {renderToggle(
                  "emailNotifications",
                  "Email notifications",
                  "Receive updates directly in your inbox."
                )}

                {renderToggle(
                  "pushNotifications",
                  "Push notifications",
                  "Receive notifications in your browser."
                )}
              </div>
            </section>
          )}

          {activeTab === "privacy" && (
            <section className="st-panel">
              <div className="st-panel-heading">
                <div className="st-heading-icon st-icon-green">
                  <ShieldCheck size={19} />
                </div>
                <div>
                  <h2>Privacy & Security</h2>
                  <p>Control how your profile and information are shared.</p>
                </div>
              </div>

              <div className="st-security-card">
                <div className="st-security-icon">
                  <Eye size={19} />
                </div>
                <div>
                  <h3>Profile visibility</h3>
                  <p>
                    Your profile visibility settings will be configurable
                    when connected to the backend.
                  </p>
                  <span className="st-coming-badge">Coming soon</span>
                </div>
              </div>

              <div className="st-security-card">
                <div className="st-security-icon">
                  <Smartphone size={19} />
                </div>
                <div>
                  <h3>Active sessions</h3>
                  <p>Manage the devices connected to your account.</p>
                  <span className="st-coming-badge">Coming soon</span>
                </div>
              </div>

              <div className="st-danger-zone">
                <div className="st-danger-heading">
                  <AlertTriangle size={19} />
                  <h3>Danger Zone</h3>
                </div>

                <p>
                  Account deletion is permanent and cannot be undone.
                  This action is currently unavailable in this demo.
                </p>

                <button
                  type="button"
                  className="st-delete-btn"
                  onClick={() =>
                    alert("Account deletion is not available yet.")
                  }
                >
                  <Trash2 size={16} />
                  Delete account
                </button>
              </div>
            </section>
          )}

          <div className="st-footer">
            <span>
              <ShieldCheck size={15} />
              Your preferences are stored locally in this demo.
            </span>

            {activeTab !== "password" && activeTab !== "privacy" && (
              <button className="st-primary-btn" onClick={handleSave}>
                <Save size={16} />
                Save preferences
              </button>
            )}
          </div>
        </main>
      </div>
    </div>
  );
}

export default Settings;
