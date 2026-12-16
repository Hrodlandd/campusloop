import { useEffect, useMemo, useState } from "react";
import { ArrowUpRight, Check, Clock3, MessageCircle, Package, Pencil, Plus, Sparkles, Trash2, UserRound, X } from "lucide-react";
import { Link, useSearchParams } from "react-router-dom";
import { apiRequest } from "../api";
import { useAuth } from "../auth/AuthContext";
import { ErrorMessage, Loading, SuccessMessage } from "../components/Feedback";
import ListingCard from "../components/ListingCard";

export default function DashboardPage() {
  const { user, token, updateProfile } = useAuth();
  const [searchParams, setSearchParams] = useSearchParams();
  const [listings, setListings] = useState([]);
  const [sent, setSent] = useState([]);
  const [received, setReceived] = useState([]);
  const [loading, setLoading] = useState(true);
  const [busyRequest, setBusyRequest] = useState(null);
  const [editingProfile, setEditingProfile] = useState(false);
  const [profileName, setProfileName] = useState(user?.fullName ?? "");
  const [profileBusy, setProfileBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const activeTab = searchParams.get("tab") ?? "listings";

  async function load() {
    setError("");
    try {
      const [owned, incoming, outgoing] = await Promise.all([
        apiRequest("/api/listings/mine", { token }),
        apiRequest("/api/users/me/requests/received", { token }),
        apiRequest("/api/users/me/requests/sent", { token }),
      ]);
      setListings(owned);
      setReceived(incoming);
      setSent(outgoing);
    } catch (cause) {
      setError(cause.message);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => { load(); }, [token]);

  const pendingCount = useMemo(() => received.filter((request) => request.status === "PENDING").length, [received]);

  async function decide(id, decision) {
    setBusyRequest(id);
    setError("");
    setNotice("");
    try {
      await apiRequest(`/api/requests/${id}/${decision}`, { method: "POST", token });
      setNotice(decision === "accept" ? "Request accepted. The listing is now reserved." : "Request declined.");
      await load();
    } catch (cause) {
      setError(cause.message);
    } finally {
      setBusyRequest(null);
    }
  }

  async function complete(id) {
    setBusyRequest(id);
    setError("");
    try {
      await apiRequest(`/api/listings/${id}/complete`, { method: "POST", token });
      setNotice("Item marked as completed. Thanks for passing it on!");
      await load();
    } catch (cause) {
      setError(cause.message);
    } finally {
      setBusyRequest(null);
    }
  }

  async function saveProfile(event) {
    event.preventDefault();
    setProfileBusy(true);
    setError("");
    setNotice("");
    try {
      await updateProfile({ fullName: profileName });
      setNotice("Your profile has been updated.");
      setEditingProfile(false);
    } catch (cause) {
      setError(cause.message);
    } finally {
      setProfileBusy(false);
    }
  }

  async function deleteListing(id) {
    if (!window.confirm("Delete this listing? This will also remove its requests.")) return;
    setBusyRequest(id);
    setError("");
    try {
      await apiRequest(`/api/listings/${id}`, { method: "DELETE", token });
      setNotice("Listing deleted.");
      await load();
    } catch (cause) {
      setError(cause.message);
    } finally {
      setBusyRequest(null);
    }
  }

  function tab(name) {
    setSearchParams(name === "listings" ? {} : { tab: name });
  }

  return (
    <div className="page-wrap dashboard-page">
      <div className="dashboard-welcome"><div><p className="eyebrow">YOUR LITTLE CORNER OF CAMPUS</p><h1>Hey, {user?.fullName?.split(" ")[0] ?? "there"} <span>✳</span></h1><p>Here’s what’s happening with your good things.</p></div><div className="dashboard-welcome-actions"><button className="button button-secondary" type="button" onClick={() => { setProfileName(user?.fullName ?? ""); setEditingProfile((value) => !value); }}><UserRound size={15} /> Edit profile</button><Link className="button button-primary" to="/create"><Plus size={17} /> Post an item</Link></div></div>
      {editingProfile && <form className="profile-edit-form" onSubmit={saveProfile}><div className="form-field"><label htmlFor="profile-name">Your name</label><input id="profile-name" value={profileName} onChange={(event) => setProfileName(event.target.value)} maxLength={100} required /></div><button className="button button-primary" type="submit" disabled={profileBusy}>{profileBusy ? "Saving..." : "Save profile"}</button></form>}
      <div className="dashboard-stats"><div><span className="stat-icon stat-violet"><Package size={18} /></span><span><strong>{listings.length}</strong><small>Your listings</small></span></div><div><span className="stat-icon stat-green"><Clock3 size={18} /></span><span><strong>{pendingCount}</strong><small>Requests to review</small></span></div><div><span className="stat-icon stat-yellow"><Sparkles size={18} /></span><span><strong>{sent.length}</strong><small>Items you’ve requested</small></span></div></div>
      <ErrorMessage>{error}</ErrorMessage><SuccessMessage>{notice}</SuccessMessage>
      <div className="dashboard-tabs" role="tablist" aria-label="Dashboard sections">
        {[["listings", `My listings (${listings.length})`], ["incoming", `Incoming requests${pendingCount ? ` (${pendingCount})` : ""}`], ["sent", `Sent requests (${sent.length})`]].map(([key, label]) => <button role="tab" aria-selected={activeTab === key} className={activeTab === key ? "dashboard-tab-active" : ""} type="button" key={key} onClick={() => tab(key)}>{label}</button>)}
      </div>
      {loading ? <Loading label="Gathering your campus activity..." /> : activeTab === "listings" ? (
        listings.length ? <div className="listing-grid">{listings.map((listing, index) => <div className="dashboard-listing" key={listing.id}><ListingCard listing={listing} index={index} /><div className="dashboard-listing-actions"><span className={`status-pill status-${listing.status.toLowerCase()}`}><span />{listing.status.toLowerCase()}</span><div className="listing-manage-actions">{listing.status === "RESERVED" && <button type="button" className="mini-action" disabled={busyRequest === listing.id} onClick={() => complete(listing.id)}><Check size={14} /> Mark completed</button>}{listing.status === "AVAILABLE" && <Link className="mini-action" to={`/listings/${listing.id}/edit`}><Pencil size={14} /> Edit</Link>}<button type="button" aria-label={`Delete ${listing.title}`} title="Delete listing" className="mini-action delete-action" disabled={busyRequest === listing.id} onClick={() => deleteListing(listing.id)}><Trash2 size={14} /></button></div></div></div>)}</div> : <EmptyDashboard title="Nothing posted yet" text="The best time to pass something on is whenever you’re ready." action="Share your first item" to="/create" />
      ) : activeTab === "incoming" ? (
        received.length ? <div className="request-list">{received.map((request) => <RequestRow key={request.id} request={request} incoming onDecide={decide} busy={busyRequest === request.id} />)}</div> : <EmptyDashboard title="No requests yet" text="When someone wants one of your items, their note will show up here." action="See what’s on campus" to="/" />
      ) : (
        sent.length ? <div className="request-list">{sent.map((request) => <RequestRow key={request.id} request={request} />)}</div> : <EmptyDashboard title="No requests sent" text="Find something useful and let its owner know you’re interested." action="Explore listings" to="/" />
      )}
      <div className="dashboard-footnote">Good things going around make a good campus. <span>✳</span></div>
    </div>
  );
}

function RequestRow({ request, incoming, onDecide, busy }) {
  return (
    <article className="request-row">
      <div className="request-item-art">{request.listingTitle?.toLowerCase().includes("book") ? "📚" : "✳"}</div>
      <div className="request-row-main"><Link to={`/listings/${request.listingId}`} className="request-listing-title">{request.listingTitle}</Link><p>{incoming ? <><strong>{request.requesterName}</strong> is interested</> : "You sent a request"}{request.message && <span>“{request.message}”</span>}</p></div>
      <span className={`request-status request-${request.status.toLowerCase()}`}><span />{request.status.toLowerCase()}</span>
      {incoming && request.status === "PENDING" && <div className="request-actions"><button className="mini-action action-accept" disabled={busy} onClick={() => onDecide(request.id, "accept")} type="button"><Check size={15} /> Accept</button><button className="mini-action action-decline" disabled={busy} onClick={() => onDecide(request.id, "decline")} type="button"><X size={15} /> Decline</button></div>}
      {request.status === "ACCEPTED" && <Link to={`/chat/${request.id}`} className="request-chat"><MessageCircle size={15} /> Open chat</Link>}
      {!incoming && request.status !== "ACCEPTED" && <Link to={`/listings/${request.listingId}`} className="request-open">View item <ArrowUpRight size={15} /></Link>}
    </article>
  );
}

function EmptyDashboard({ title, text, action, to }) {
  return <div className="empty-dashboard"><span className="empty-dashboard-icon">✳</span><h2>{title}</h2><p>{text}</p><Link className="button button-primary" to={to}>{action} <ArrowUpRight size={16} /></Link></div>;
}
