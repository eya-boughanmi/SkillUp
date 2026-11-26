import { useState } from "react";
import { useNavigate } from "react-router";
import { KeyRound, LogOut, ShieldCheck } from "lucide-react";
import { api } from "../../services/api";
import { useAuth } from "../../context/AuthContext";
import { Page, PageHeader, Card, Field, Button, Alert, label, useAction, useToast } from "../../components/ui";
import { passwordError, PASSWORD_HINT } from "../../utils/validation";

function AccountSettings() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({ currentPassword: "", newPassword: "", confirmPassword: "" });
  const [run, busy] = useAction();
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });
  const { notify } = useToast();
  const submit = async (e) => {
    e.preventDefault();
    const err = passwordError(form.newPassword, user?.email)
      || (form.newPassword !== form.confirmPassword ? "The two passwords do not match." : "")
      || (form.newPassword === form.currentPassword ? "The new password must be different from the current one." : "");
    if (err) return notify(err, "error");
    const r = await run(() => api.post("/api/auth/password", form), "Password changed");
    if (r) setForm({ currentPassword: "", newPassword: "", confirmPassword: "" });
  };
  return (
    <Page>
      <PageHeader eyebrow="Account" title="Settings" subtitle="Manage your security and privacy." />
      <div className="sk-grid sk-grid-2">
        <Card title={<span className="sk-row" style={{ gap: 8 }}><KeyRound size={18} color="#8065DF" />Change password</span>}>
          <form className="sk-stack" style={{ gap: 12 }} onSubmit={submit}>
            <Field label="Current password"><input className="sk-input" type="password" autoComplete="current-password" value={form.currentPassword} onChange={set("currentPassword")} required /></Field>
            <Field label="New password" hint={PASSWORD_HINT}><input className="sk-input" type="password" autoComplete="new-password" minLength={8} value={form.newPassword} onChange={set("newPassword")} required /></Field>
            <Field label="Confirm new password"><input className="sk-input" type="password" autoComplete="new-password" value={form.confirmPassword} onChange={set("confirmPassword")} required /></Field>
            <div><Button type="submit" loading={busy}>Update password</Button></div>
          </form>
        </Card>
        <Card title={<span className="sk-row" style={{ gap: 8 }}><ShieldCheck size={18} color="#25A56A" />Account & privacy</span>}>
          <dl className="sk-kv">
            <dt>Name</dt><dd>{user?.fullName}</dd>
            <dt>Email</dt><dd>{user?.email}</dd>
            <dt>Role</dt><dd>{label(user?.role)}</dd>
            {user?.companyName && <><dt>Company</dt><dd>{user.companyName}</dd></>}
          </dl>
          {user?.role === "CANDIDATE" && (
            <Alert type="info">Your CVs, self-assessment results and Skill Passport are private by default. Manage sharing from the
              Skill Passport and Working Styles pages; you can delete assessment results there at any time.</Alert>
          )}
          <div style={{ marginTop: 14 }}><Button variant="secondary" icon={LogOut} onClick={() => { logout(); navigate("/login"); }}>Log out</Button></div>
        </Card>
      </div>
    </Page>
  );
}

export default AccountSettings;
