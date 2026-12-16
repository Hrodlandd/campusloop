import { useCallback, useEffect, useState } from "react";
import { ArrowLeft, ArrowLeft as Previous, ArrowRight, ShieldCheck, Trash2 } from "lucide-react";
import { Link } from "react-router-dom";
import { apiRequest, queryString, resolveMediaUrl } from "../api";
import { useAuth } from "../auth/AuthContext";
import { ErrorMessage, Loading, SuccessMessage } from "../components/Feedback";
import { TransactionBadge } from "../components/ListingCard";

export default function ModerationPage() {
  const { token } = useAuth();
  const [page, setPage] = useState(0);
  const [result, setResult] = useState(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(null);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");

  const load = useCallback(async () => {
    setLoading(true);
    setError("");
    try {
      setResult(await apiRequest(`/api/admin/listings${queryString({ page, size: 24, sort: "createdAt,desc" })}`, { token }));
    } catch (cause) {
      setError(cause.message);
    } finally {
      setLoading(false);
    }
  }, [page, token]);

  useEffect(() => { load(); }, [load]);

  async function removeListing(listing) {
    if (!window.confirm(`Remove "${listing.title}" and its requests?`)) return;
    setBusy(listing.id);
    setError("");
    setNotice("");
    try {
      await apiRequest(`/api/admin/listings/${listing.id}`, { method: "DELETE", token });
      setNotice("Listing and its requests were removed.");
      await load();
    } catch (cause) {
      setError(cause.message);
    } finally {
      setBusy(null);
    }
  }

  return (
    <div className="page-wrap moderation-page">
      <Link to="/dashboard" className="back-link"><ArrowLeft size={16} /> Back to dashboard</Link>
      <header className="moderation-heading"><span className="moderation-icon"><ShieldCheck size={21} /></span><div><p className="eyebrow">CAMPUSLOOP STAFF</p><h1>Listing moderation</h1><p>Review listings shared with the campus community.</p></div></header>
      <ErrorMessage>{error}</ErrorMessage><SuccessMessage>{notice}</SuccessMessage>
      {loading ? <Loading label="Loading campus listings..." /> : result?.content?.length ? (
        <>
          <div className="moderation-summary"><strong>{result.totalElements} listings</strong><span>Page {result.number + 1} of {Math.max(result.totalPages, 1)}</span></div>
          <div className="moderation-list">{result.content.map((listing) => (
            <article className="moderation-row" key={listing.id}>
              <Link to={`/listings/${listing.id}`} className="moderation-thumb">
                {listing.imageUrl ? <img src={resolveMediaUrl(listing.imageUrl)} alt="" /> : <span aria-hidden="true">{listing.category === "BOOKS" ? "📚" : "✳"}</span>}
              </Link>
              <div className="moderation-copy"><Link to={`/listings/${listing.id}`}><strong>{listing.title}</strong></Link><span>{listing.ownerName} · {listing.category.replaceAll("_", " ").toLowerCase()}</span></div>
              <TransactionBadge type={listing.transactionType} />
              <span className={`status-pill status-${listing.status.toLowerCase()}`}><span />{listing.status.toLowerCase()}</span>
              <button type="button" className="moderation-delete" aria-label={`Remove ${listing.title}`} disabled={busy === listing.id} onClick={() => removeListing(listing)}><Trash2 size={16} />{busy === listing.id ? "Removing..." : "Remove"}</button>
            </article>
          ))}</div>
          <div className="moderation-pagination"><button type="button" className="button button-secondary" disabled={result.first} onClick={() => setPage((value) => Math.max(0, value - 1))}><Previous size={15} /> Previous</button><button type="button" className="button button-secondary" disabled={result.last} onClick={() => setPage((value) => value + 1)}>Next <ArrowRight size={15} /></button></div>
        </>
      ) : !error ? <div className="empty-dashboard"><span className="empty-dashboard-icon"><ShieldCheck size={22} /></span><h2>No listings to review</h2><p>New campus listings will appear here.</p></div> : null}
    </div>
  );
}
