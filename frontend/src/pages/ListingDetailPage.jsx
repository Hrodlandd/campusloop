import { useEffect, useState } from "react";
import { ArrowLeft, ArrowUpRight, Check, Clock3, MapPin, MessageCircle, PackageCheck, ShieldCheck, Sparkles, UserRound } from "lucide-react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { apiRequest, resolveMediaUrl } from "../api";
import { useAuth } from "../auth/AuthContext";
import { TransactionBadge } from "../components/ListingCard";
import { ErrorMessage, Loading, SuccessMessage } from "../components/Feedback";

const categories = { BOOKS: "Books & study", ELECTRONICS: "Electronics", LAB_EQUIPMENT: "Study gear", DORMITORY: "Dorm life", OTHER: "Other" };

export default function ListingDetailPage() {
  const { id } = useParams();
  const { user, token } = useAuth();
  const navigate = useNavigate();
  const [listing, setListing] = useState(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [sent, setSent] = useState(false);

  useEffect(() => {
    let active = true;
    apiRequest(`/api/listings/${id}`)
      .then((result) => { if (active) setListing(result); })
      .catch((cause) => { if (active) setError(cause.message); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [id]);

  async function sendRequest() {
    if (!user) {
      navigate("/login", { state: { from: { pathname: `/listings/${id}` } } });
      return;
    }
    setBusy(true);
    setError("");
    try {
      await apiRequest(`/api/listings/${id}/requests`, {
        method: "POST",
        token,
        body: JSON.stringify({ message: "" }),
      });
      setSent(true);
    } catch (cause) {
      setError(cause.message);
    } finally {
      setBusy(false);
    }
  }

  if (loading) return <div className="page-wrap"><Loading label="Opening this good find..." /></div>;
  if (!listing) return <div className="page-wrap"><Link to="/" className="back-link"><ArrowLeft size={16} /> Back to explore</Link><div className="detail-not-found"><h2>We couldn't find this listing.</h2><ErrorMessage>{error}</ErrorMessage><Link className="button button-primary" to="/">Explore items</Link></div></div>;
  const isOwner = user?.id === listing.ownerId;
  const isAvailable = listing.status === "AVAILABLE";

  return (
    <div className="page-wrap detail-page">
      <Link to="/" className="back-link detail-back"><ArrowLeft size={16} /> Back to explore</Link>
      <ErrorMessage>{error}</ErrorMessage>
      <div className="detail-grid">
        <div className={`detail-photo ${listing.imageUrl ? "" : "detail-photo-empty"}`}>
          {listing.imageUrl ? <img src={resolveMediaUrl(listing.imageUrl)} alt={listing.title} /> : <span className="detail-placeholder">{listing.category === "BOOKS" ? "📚" : listing.category === "ELECTRONICS" ? "🎧" : "✳"}</span>}
          <div className="photo-caption"><span>CampusLoop</span><span>IITU · Almaty</span></div>
        </div>
        <section className="detail-info">
          <div className="detail-badges"><TransactionBadge type={listing.transactionType} /><span className={`availability ${isAvailable ? "available" : ""}`}><span />{listing.status === "AVAILABLE" ? "Available now" : listing.status.toLowerCase()}</span></div>
          <h1>{listing.title}</h1>
          <div className="detail-price">{listing.transactionType === "SALE" ? `₸ ${Number(listing.price).toLocaleString("en-US")}` : listing.transactionType === "FREE" ? "Free" : "Open to exchange"}</div>
          <p className="condition-line"><span>Condition</span><span className="condition-separator">·</span><strong>{listing.condition?.replaceAll("_", " ")}</strong></p>
          <p className="detail-description">{listing.description}</p>
          <div className="detail-divider" />
          <div className="seller-row"><div className="seller-avatar"><UserRound size={20} /></div><div><span className="eyebrow">LISTED BY</span><strong>{listing.ownerName}</strong><span className="seller-campus"><MapPin size={13} /> IITU · Almaty</span></div><div className="seller-trust"><ShieldCheck size={15} /> IITU account</div></div>
          {user?.role === "ADMIN" ? <div className="safe-note"><ShieldCheck size={16} /><span>Administrator view — marketplace actions are unavailable.</span></div> : sent ? <div className="request-sent-box"><Check size={19} /><div><strong>Request sent!</strong><span>The owner will see your request on their dashboard.</span></div></div> : (
            <button className="button button-primary request-button" type="button" disabled={!isAvailable || isOwner || busy} onClick={sendRequest}>{busy ? "Sending your request..." : isOwner ? "This is your listing" : !isAvailable ? "This item is no longer available" : "Send a request"} {!busy && !isOwner && isAvailable && <ArrowUpRight size={18} />}</button>
          )}
          <p className="request-note"><MessageCircle size={15} /> {sent ? "The request is available in your dashboard." : "Chat becomes available after the owner accepts the request."}</p>
          <div className="safe-note"><ShieldCheck size={16} /><span>Meet in a public place on campus.</span></div>
        </section>
      </div>

      <section className="about-item">
        <div className="about-copy"><p className="eyebrow">DETAILS</p><h2>About this item</h2></div>
        <div className="about-facts">
          <div><span className="fact-icon fact-purple"><PackageCheck size={18} /></span><span><small>Category</small><strong>{categories[listing.category] ?? listing.category}</strong></span></div>
          <div><span className="fact-icon fact-green"><MapPin size={18} /></span><span><small>Pickup</small><strong>IITU campus · Almaty</strong></span></div>
          <div><span className="fact-icon fact-yellow"><Clock3 size={18} /></span><span><small>Listing status</small><strong>{listing.status[0] + listing.status.slice(1).toLowerCase()}</strong></span></div>
        </div>
      </section>
      {!isOwner && user?.role !== "ADMIN" && <section className="detail-bottom-cta"><span>✳</span><div><strong>Have something good to pass on?</strong><p>Someone on campus might be looking for exactly what you have.</p></div><Link to={user ? "/create" : "/register"} className="button button-dark">Post an item <ArrowUpRight size={16} /></Link></section>}
    </div>
  );
}
