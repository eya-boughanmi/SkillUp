import { Link, useParams } from "react-router";
import { Lock } from "lucide-react";
import { api } from "../../services/api";
import PassportView from "../../components/PassportView";
import { Loader, EmptyState, Card, useAsync } from "../../components/ui";

/** Lien partageable du passeport : visible seulement si le candidat l'a activé. */
function PublicPassport() {
  const { token } = useParams();
  const { data, error, loading } = useAsync(() => api.get(`/api/public/passports/${token}`), [token]);
  return (
    <main style={{ maxWidth: 1080, margin: "0 auto", padding: "40px 20px 80px" }}>
      {loading && <Loader text="Opening passport..." />}
      {error && <Card><EmptyState icon={Lock} title="This passport is private" text="The candidate has not enabled public sharing, or the link has been renewed."
        action={<Link className="sk-btn primary" to="/">Discover SkillUp</Link>} /></Card>}
      {data && <PassportView passport={data} />}
    </main>
  );
}

export default PublicPassport;
