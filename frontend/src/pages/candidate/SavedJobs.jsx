import { Link } from "react-router";
import { AnimatePresence, motion } from "framer-motion";
import { Bookmark } from "lucide-react";
import { api } from "../../services/api";
import JobCard from "../../components/JobCard";
import { Page, PageHeader, Card, Loader, ErrorState, EmptyState, useAsync, useAction } from "../../components/ui";
import "./candidate.css";

function SavedJobs() {
  const { data, error, loading, reload, setData } = useAsync(() => api.get("/api/candidate/saved-jobs"));
  const [run] = useAction();

  const unsave = async (jobId) => {
    const r = await run(() => api.post(`/api/candidate/jobs/${jobId}/save`), "Removed from saved jobs");
    if (r && !r.saved) setData((list) => list.filter((x) => x.job.id !== jobId));
  };

  return (
    <Page>
      <PageHeader eyebrow="Shortlist" title="Saved jobs" subtitle="Offers you bookmarked to review or apply later." />
      {loading && <Loader />}
      {error && <ErrorState error={error} onRetry={reload} />}
      {data && (data.length === 0
        ? <Card><EmptyState icon={Bookmark} title="No saved jobs" text="Tap the bookmark on any offer to keep it here." action={<Link className="sk-btn primary" to="/candidate/jobs">Explore jobs</Link>} /></Card>
        : <div className="sk-stack" style={{ gap: 14 }}>
            <AnimatePresence>
              {data.map((item, i) => (
                <motion.div key={item.job.id} exit={{ opacity: 0, x: -40 }} layout>
                  <JobCard item={item} index={i} to={`/candidate/jobs/${item.job.id}`} onToggleSave={unsave} />
                </motion.div>
              ))}
            </AnimatePresence>
          </div>)}
    </Page>
  );
}

export default SavedJobs;
