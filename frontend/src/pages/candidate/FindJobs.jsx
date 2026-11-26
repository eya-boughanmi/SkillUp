import { useState } from "react";
import { Search, SlidersHorizontal, BriefcaseBusiness } from "lucide-react";
import { api, qs } from "../../services/api";
import JobCard from "../../components/JobCard";
import { Page, PageHeader, Card, Loader, ErrorState, EmptyState, Button, useAsync, useAction } from "../../components/ui";
import "./candidate.css";

const EMPTY = { q: "", categoryId: "", contractType: "", experienceLevel: "", remote: "", sort: "" };

function FindJobs() {
  const [filters, setFilters] = useState(EMPTY);
  const [applied, setApplied] = useState(EMPTY);
  const [page, setPage] = useState(0);
  const [run] = useAction();
  const categories = useAsync(() => api.get("/api/public/categories"));
  const { data, error, loading, reload, setData } = useAsync(
    () => api.get(`/api/candidate/jobs${qs({ ...applied, page, size: 10 })}`), [applied, page]);

  const set = (k) => (e) => setFilters((f) => ({ ...f, [k]: e.target.value }));
  const submit = (e) => { e.preventDefault(); setPage(0); setApplied(filters); };

  const toggleSave = async (jobId) => {
    const r = await run(() => api.post(`/api/candidate/jobs/${jobId}/save`), "Saved jobs updated");
    if (r) setData((d) => ({ ...d, items: d.items.map((x) => (x.job.id === jobId ? { ...x, saved: r.saved } : x)) }));
  };

  return (
    <Page>
      <PageHeader eyebrow="Opportunities" title="Find your next role"
        subtitle="The skills badge shows how many required skills we found in your profile, CV and Skill Passport." />

      <Card>
        <form className="filters" onSubmit={submit}>
          <div className="sk-field"><label>Keywords</label>
            <div style={{ position: "relative" }}>
              <Search size={16} style={{ position: "absolute", left: 12, top: 13, color: "#A3A1B1" }} />
              <input className="sk-input" style={{ paddingLeft: 36 }} placeholder="Title, company, keyword..." value={filters.q} onChange={set("q")} />
            </div>
          </div>
          <div className="sk-field"><label>Category</label>
            <select className="sk-select" value={filters.categoryId} onChange={set("categoryId")}>
              <option value="">All</option>
              {categories.data?.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
            </select>
          </div>
          <div className="sk-field"><label>Contract</label>
            <select className="sk-select" value={filters.contractType} onChange={set("contractType")}>
              <option value="">All</option><option value="FULL_TIME">Full-time</option><option value="PART_TIME">Part-time</option>
              <option value="CONTRACT">Contract</option><option value="INTERNSHIP">Internship</option>
            </select>
          </div>
          <div className="sk-field"><label>Level</label>
            <select className="sk-select" value={filters.experienceLevel} onChange={set("experienceLevel")}>
              <option value="">All</option><option value="JUNIOR">Junior</option><option value="MID">Mid</option>
              <option value="SENIOR">Senior</option><option value="LEAD">Lead</option>
            </select>
          </div>
          <div className="sk-field"><label>Work mode</label>
            <select className="sk-select" value={filters.remote} onChange={set("remote")}>
              <option value="">Any</option><option value="true">Remote</option><option value="false">On-site</option>
            </select>
          </div>
          <div className="sk-row">
            <Button type="submit" icon={SlidersHorizontal}>Search</Button>
            <Button type="button" variant="ghost" onClick={() => { setFilters(EMPTY); setPage(0); setApplied(EMPTY); }}>Reset</Button>
          </div>
        </form>
      </Card>

      {loading && <Loader text="Searching offers..." />}
      {error && <ErrorState error={error} onRetry={reload} />}
      {data && !loading && (
        <>
          <div className="sk-between">
            <strong>{data.total} offer{data.total === 1 ? "" : "s"} found</strong>
            <select className="sk-select" style={{ width: 190 }} value={applied.sort} onChange={(e) => { setFilters((f) => ({ ...f, sort: e.target.value })); setPage(0); setApplied((a) => ({ ...a, sort: e.target.value })); }}>
              <option value="">Newest first</option><option value="salary">Highest salary</option><option value="deadline">Closing soon</option>
            </select>
          </div>
          {data.items.length === 0
            ? <Card><EmptyState icon={BriefcaseBusiness} title="No offers match these filters" text="Try removing a filter or searching another keyword." /></Card>
            : <div className="sk-stack" style={{ gap: 14 }}>
                {data.items.map((item, i) => <JobCard key={item.job.id} item={item} index={i} to={`/candidate/jobs/${item.job.id}`} onToggleSave={toggleSave} />)}
              </div>}
          {data.totalPages > 1 && (
            <div className="sk-row" style={{ justifyContent: "center" }}>
              <Button variant="secondary" size="sm" disabled={page === 0} onClick={() => setPage((p) => p - 1)}>Previous</Button>
              <span className="sk-small sk-muted">Page {page + 1} / {data.totalPages}</span>
              <Button variant="secondary" size="sm" disabled={page + 1 >= data.totalPages} onClick={() => setPage((p) => p + 1)}>Next</Button>
            </div>
          )}
        </>
      )}
    </Page>
  );
}

export default FindJobs;
