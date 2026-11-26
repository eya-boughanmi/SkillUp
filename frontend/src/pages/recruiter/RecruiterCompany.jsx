import { useState } from "react";
import { Building2, UserRound, Save } from "lucide-react";
import { api } from "../../services/api";
import { useAuth } from "../../context/AuthContext";
import { Page, PageHeader, Card, Loader, ErrorState, Field, Button, initials, useAsync, useAction, useToast } from "../../components/ui";
import { nameError, normalizePhone, phoneError, sanitizePhoneInput, urlError, withTunisianPrefix, PHONE_HINT } from "../../utils/validation";

function RecruiterCompany() {
  const { data, error, loading, reload } = useAsync(() => api.get("/api/recruiter/profile"));
  if (error) return <Page><ErrorState error={error} onRetry={reload} /></Page>;
  if (loading) return <Loader />;
  return <CompanyForms data={data} />;
}

function CompanyForms({ data }) {
  const { updateUser } = useAuth();
  const c = data.company;
  const [company, setCompany] = useState({ name: c.name || "", address: c.address || "", website: c.website || "", description: c.description || "",
    industry: c.industry || "", logoUrl: c.logoUrl || "", city: c.city || "", country: c.country || "", companySize: c.companySize || "" });
  const [me, setMe] = useState({ fullName: data.fullName, jobTitle: data.jobTitle, phone: withTunisianPrefix(data.phone) });
  const { notify } = useToast();
  const invalid = (msg) => { if (msg) notify(msg, "error"); return !!msg; };
  const [run, busy] = useAction();

  const setC = (k) => (e) => setCompany({ ...company, [k]: e.target.value });
  const setM = (k) => (e) => setMe({ ...me, [k]: e.target.value });

  return (
    <Page>
      <PageHeader eyebrow="Employer brand" title={company.name} subtitle="This information is shown to candidates on every job offer." />
      <div className="sk-grid sk-grid-main">
        <Card title={<span className="sk-row" style={{ gap: 8 }}><Building2 size={18} color="#8065DF" />Company profile</span>}>
          <form className="sk-form-grid" onSubmit={async (e) => { e.preventDefault();
            if (invalid(urlError(company.website, { label: "Website" }) || urlError(company.logoUrl, { label: "Logo URL" }))) return;
            const r = await run(() => api.put("/api/recruiter/company", company), "Company updated"); if (r) updateUser({ companyName: r.name }); }}>
            <Field label="Company name"><input className="sk-input" value={company.name} onChange={setC("name")} required /></Field>
            <Field label="Industry"><input className="sk-input" value={company.industry} onChange={setC("industry")} /></Field>
            <Field label="Description" full><textarea className="sk-textarea" value={company.description} onChange={setC("description")} /></Field>
            <Field label="Website"><input className="sk-input" placeholder="https://" value={company.website} onChange={setC("website")} /></Field>
            <Field label="Logo URL"><input className="sk-input" placeholder="https://" value={company.logoUrl} onChange={setC("logoUrl")} /></Field>
            <Field label="Address" full><input className="sk-input" value={company.address} onChange={setC("address")} required /></Field>
            <Field label="City"><input className="sk-input" value={company.city} onChange={setC("city")} /></Field>
            <Field label="Country"><input className="sk-input" value={company.country} onChange={setC("country")} /></Field>
            <Field label="Company size"><select className="sk-select" value={company.companySize} onChange={setC("companySize")}>
              <option value="">—</option>{["1-10", "11-50", "51-200", "201-500", "500+"].map((s) => <option key={s}>{s}</option>)}</select></Field>
            <div className="full sk-row" style={{ justifyContent: "flex-end" }}><Button type="submit" icon={Save} loading={busy}>Save company</Button></div>
          </form>
        </Card>
        <div className="sk-stack">
          <Card title={<span className="sk-row" style={{ gap: 8 }}><UserRound size={18} color="#C77D65" />My recruiter profile</span>}>
            <form className="sk-stack" style={{ gap: 12 }} onSubmit={async (e) => { e.preventDefault();
              if (invalid(nameError(me.fullName) || phoneError(me.phone))) return;
              const r = await run(() => api.put("/api/recruiter/profile", { ...me, phone: normalizePhone(me.phone) }), "Profile updated"); if (r) updateUser({ fullName: r.fullName }); }}>
              <Field label="Full name"><input className="sk-input" value={me.fullName} onChange={setM("fullName")} required /></Field>
              <Field label="Job title"><input className="sk-input" value={me.jobTitle} onChange={setM("jobTitle")} required /></Field>
              <Field label="Phone" hint={PHONE_HINT}><input className="sk-input" type="tel" placeholder="+216 XX XXX XXX" value={me.phone}
                onChange={(e) => setMe({ ...me, phone: sanitizePhoneInput(e.target.value) })} required /></Field>
              <div><Button type="submit" size="sm" loading={busy}>Save profile</Button></div>
            </form>
          </Card>
          <Card title="Colleagues on SkillUp">
            {data.colleagues.length === 0 ? <p className="sk-muted sk-small">You are the only recruiter of this company.</p> :
              data.colleagues.map((c) => <div key={c.fullName} className="sk-list-item"><div className="sk-avatar">{initials(c.fullName)}</div><div><b className="sk-small">{c.fullName}</b><div className="sk-muted sk-small">{c.jobTitle}</div></div></div>)}
          </Card>
        </div>
      </div>
    </Page>
  );
}

export default RecruiterCompany;
