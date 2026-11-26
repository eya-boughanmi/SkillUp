import { useState } from "react";
import { motion } from "framer-motion";
import { GitBranch, RefreshCw, Link2, Copy, Unplug, ShieldCheck, Fingerprint } from "lucide-react";
import { api } from "../../services/api";
import PassportView from "../../components/PassportView";
import {
  Page, PageHeader, Card, Loader, ErrorState, Button, Toggle, Alert, EmptyState, formatDate, useAsync, useAction, useToast,
} from "../../components/ui";
import "./candidate.css";

function Generating() {
  const colors = ["#8065DF", "#F4A58C", "#B49CF5", "#25A56A", "#4A90E2", "#F4A340"];
  return (
    <Card>
      <div style={{ textAlign: "center", padding: "20px 0" }}>
        <div className="gen-orbit">
          {colors.map((c, i) => (
            <motion.span key={c} style={{ background: c, left: 61, top: 61 }}
              animate={{ x: [0, Math.cos((i / 6) * 6.28) * 55, 0], y: [0, Math.sin((i / 6) * 6.28) * 55, 0], rotate: [0, 180, 360] }}
              transition={{ duration: 2.2, repeat: Infinity, delay: i * 0.1, ease: "easeInOut" }} />
          ))}
          <motion.div style={{ position: "absolute", inset: 45, display: "grid", placeItems: "center", color: "#8065DF" }}
            animate={{ scale: [1, 1.15, 1] }} transition={{ duration: 1.2, repeat: Infinity }}><Fingerprint size={44} /></motion.div>
        </div>
        <h3 style={{ margin: "8px 0 4px" }}>Generating your Digital Skill Passport</h3>
        <p className="sk-muted sk-small">Reading public repositories, languages, dependency files and READMEs...</p>
      </div>
    </Card>
  );
}

function SkillPassport() {
  const { data, error, loading, reload, setData } = useAsync(() => api.get("/api/candidate/passport"));
  const [username, setUsername] = useState("");
  const [syncing, setSyncing] = useState(false);
  const [notes, setNotes] = useState([]);
  const [run, busy] = useAction();
  const { notify } = useToast();

  if (loading) return <Loader text="Opening your passport..." />;
  if (error) return <Page><ErrorState error={error} onRetry={reload} /></Page>;

  const sync = async (fn) => {
    setSyncing(true);
    const r = await run(fn, "Skill Passport updated");
    setSyncing(false);
    if (r) { setData(r); setNotes(r.syncNotes || []); }
  };
  const settings = async (patch) => {
    const r = await run(() => api.put("/api/candidate/passport/settings", patch), "Sharing settings saved");
    if (r) setData(r);
  };
  const grant = async (companyId, granted) => {
    const r = await run(() => api.post("/api/candidate/passport/grants", { companyId, granted }), granted ? "Access granted" : "Access revoked");
    if (r) reload();
  };
  const shareUrl = data.sharing ? `${window.location.origin}/passport/${data.sharing.shareToken}` : "";
  const grantsByCompany = Object.fromEntries((data.sharing?.grants || []).filter((g) => g.resourceType === "PASSPORT").map((g) => [g.companyId, g]));

  return (
    <Page>
      <PageHeader eyebrow="SkillUp — Digital Skill Passport" title="Prove your skills with your projects"
        subtitle="We analyse your PUBLIC GitHub repositories to build evidence-based skill cards. Nothing private is read, and you decide who can see the result."
        actions={data.connected && <>
          <Button icon={RefreshCw} loading={syncing} onClick={() => sync(() => api.post("/api/candidate/github/sync"))}>Refresh from GitHub</Button>
          <Button variant="ghost" icon={Unplug} onClick={async () => {
            if (!window.confirm("Disconnect GitHub? Your passport data will be removed.")) return;
            const ok = await run(() => api.del("/api/candidate/github").then(() => true), "GitHub disconnected");
            if (ok) reload();
          }}>Disconnect</Button>
        </>} />

      {!data.connected && !syncing && (
        <Card>
          <EmptyState icon={GitBranch} title="Connect your GitHub account" text="Enter your GitHub username. We verify that the profile exists and retrieve only public information." />
          <form className="sk-row" style={{ justifyContent: "center" }} onSubmit={(e) => { e.preventDefault(); sync(() => api.post("/api/candidate/github/connect", { username })); }}>
            <input className="sk-input" style={{ maxWidth: 300 }} placeholder="github-username" value={username} onChange={(e) => setUsername(e.target.value)} required aria-label="GitHub username" />
            <Button type="submit" icon={GitBranch} loading={busy}>Generate my passport</Button>
          </form>
        </Card>
      )}

      {syncing && <Generating />}
      {notes.length > 0 && <Alert type="warn">{notes.join(" ")}</Alert>}
      {data.github?.syncStatus === "PARTIAL" && notes.length === 0 && data.github.syncMessage && <Alert type="warn">{data.github.syncMessage}</Alert>}
      {data.connected && !data.generated && !syncing && <Alert type="info">No skills could be evidenced yet. Push some public projects and refresh!</Alert>}

      {data.generated && !syncing && (
        <div className="sk-grid sk-grid-main">
          <PassportView passport={data} />
          <div className="sk-stack">
            <Card title="Sharing & privacy" subtitle="Your passport is private by default.">
              <div className="sk-stack" style={{ gap: 14 }}>
                <div className="sk-between"><div><b className="sk-small">Allow sharing</b><div className="sk-muted sk-small">Master switch: off = nobody sees it.</div></div>
                  <Toggle on={data.sharing.sharingEnabled} label="Allow sharing" onChange={(v) => settings({ sharingEnabled: v })} /></div>
                <div className="sk-between"><div><b className="sk-small">Public link</b><div className="sk-muted sk-small">Anyone with the link (no email or phone shown).</div></div>
                  <Toggle on={data.sharing.publicLinkEnabled} disabled={!data.sharing.sharingEnabled} label="Public link" onChange={(v) => settings({ publicLinkEnabled: v })} /></div>
                {data.sharing.publicLinkEnabled && (
                  <div className="sk-row">
                    <input className="sk-input sk-small" readOnly value={shareUrl} style={{ flexBasis: "100%" }} aria-label="Share link" />
                    <Button size="sm" variant="soft" icon={Copy} onClick={() => navigator.clipboard.writeText(shareUrl).then(() => notify("Link copied"))}>Copy</Button>
                    <Button size="sm" variant="ghost" icon={Link2} onClick={() => settings({ regenerateToken: true })} title="Invalidate the old link">New link</Button>
                  </div>
                )}
                <hr className="sk-divider" />
                <div className="sk-strong sk-small">What is shared</div>
                <div className="sk-between"><span className="sk-small">GitHub statistics (followers, repos, stars)</span><Toggle on={data.sharing.shareGithubStats} label="Share GitHub statistics" onChange={(v) => settings({ shareGithubStats: v })} /></div>
                <div className="sk-between"><span className="sk-small">Repository list & evidence links</span><Toggle on={data.sharing.shareRepositories} label="Share repositories" onChange={(v) => settings({ shareRepositories: v })} /></div>
                <div className="sk-muted sk-small">Always shared when enabled: your name, headline, skills with evidence levels and activity indicators. Never shared: email, phone, private repositories.</div>
              </div>
            </Card>
            <Card title="Recruiter access" subtitle="Authorise companies you applied to.">
              {data.eligibleCompanies.length === 0 ? <p className="sk-muted sk-small">Apply to a job to be able to share your passport with that company.</p> :
                data.eligibleCompanies.map((c) => {
                  const g = grantsByCompany[c.id];
                  const active = g?.active;
                  return (
                    <div key={c.id} className="sk-list-item">
                      <ShieldCheck size={18} color={active ? "#25A56A" : "#C9C5D6"} />
                      <div style={{ flex: 1 }}><b className="sk-small">{c.name}</b>
                        <div className="sk-muted sk-small">{active ? `Authorised ${formatDate(g.grantedAt)}` : g ? `Revoked ${formatDate(g.revokedAt)}` : "Not authorised"}</div></div>
                      <Toggle on={!!active} label={`Share with ${c.name}`} onChange={(v) => grant(c.id, v)} />
                    </div>
                  );
                })}
            </Card>
          </div>
        </div>
      )}
    </Page>
  );
}

export default SkillPassport;
