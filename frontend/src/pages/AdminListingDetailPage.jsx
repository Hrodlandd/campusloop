import { useEffect, useState } from "react";
import { ArrowLeft, Image, ShieldCheck } from "lucide-react";
import { Link, useParams } from "react-router-dom";
import { apiRequest, resolveMediaUrl } from "../api";
import { ErrorMessage, Loading } from "../components/Feedback";
import { TransactionBadge } from "../components/ListingCard";
import { useAuth } from "../auth/AuthContext";

export default function AdminListingDetailPage() {
  const { token } = useAuth();
  const { id } = useParams();
  const [listing, setListing] = useState(null);
  const [history, setHistory] = useState([]);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    Promise.all([
      apiRequest(`/api/admin/listings/${id}`, { token }),
      apiRequest(`/api/admin/listings/${id}/history`, { token }),
    ])
      .then(([value, entries]) => { if (active) { setListing(value); setHistory(entries); } })
      .catch((cause) => { if (active) setError(cause.message); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [id, token]);

  if (loading) return <Loading label="Loading listing details..." />;
  if (!listing) return <div><ErrorMessage>{error}</ErrorMessage><Link to="/admin">Back to admin dashboard</Link></div>;

  return (
    <div className="admin-detail-page">
      <Link to="/admin" className="back-link"><ArrowLeft size={16} /> Admin dashboard</Link>
      <div className="admin-detail-card">
        <div className="admin-detail-image">{listing.imageUrl ? <img src={resolveMediaUrl(listing.imageUrl)} alt={listing.title} /> : <Image size={42} strokeWidth={1.5} aria-label="No listing image" />}</div>
        <div className="admin-detail-copy"><p className="eyebrow">LISTING #{listing.id}</p><div className="detail-badges"><TransactionBadge type={listing.transactionType} /><span className={`status-pill status-${listing.status.toLowerCase()}`}><span />{listing.status === "COMPLETED" ? "archived" : listing.status.toLowerCase()}</span></div><h1>{listing.title}</h1><p>{listing.description}</p><dl><div><dt>Category</dt><dd>{listing.category.replaceAll("_", " ").toLowerCase()}</dd></div><div><dt>Condition</dt><dd>{listing.condition.replaceAll("_", " ").toLowerCase()}</dd></div><div><dt>Owner</dt><dd>{listing.ownerName}</dd></div><div><dt>Price</dt><dd>{listing.transactionType === "SALE" ? `₸ ${Number(listing.price).toLocaleString("en-US")}` : listing.transactionType.toLowerCase()}</dd></div></dl>{listing.status === "COMPLETED" && <p className="admin-archived-label"><ShieldCheck size={15} /> Archived · read only</p>}{listing.deletedAt && <p className="admin-archived-label"><ShieldCheck size={15} /> Removed from public listings</p>}{history.length > 0 && <section className="admin-history"><h2>Moderation history</h2>{history.map((entry) => <article key={entry.id}><strong>{entry.action}</strong><time>{new Date(entry.createdAt).toLocaleString()}</time><p>{entry.reason}</p><small>Administrator #{entry.adminId}</small></article>)}</section>}</div>
      </div>
    </div>
  );
}
