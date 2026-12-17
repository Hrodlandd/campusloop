import { useCallback, useEffect, useState } from "react";
import { ArrowUpRight, Ban, Image, Search, ShieldCheck, Trash2, Users } from "lucide-react";
import { Link } from "react-router-dom";
import { apiRequest, queryString, resolveMediaUrl } from "../api";
import { ErrorMessage, Loading, SuccessMessage } from "../components/Feedback";
import { useAuth } from "../auth/AuthContext";

export default function AdminDashboardPage() {
  const { token } = useAuth();
  const [page, setPage] = useState(0);
  const [result, setResult] = useState(null);
  const [overview, setOverview] = useState(null);
  const [users, setUsers] = useState([]);
  const [usersResult, setUsersResult] = useState(null);
  const [usersPage, setUsersPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [busyUser, setBusyUser] = useState(null);
  const [reasonFor, setReasonFor] = useState(null);
  const [reason, setReason] = useState("");
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");

  const load = useCallback(async () => {
    setLoading(true);
    setError("");
    try {
      const [listings, stats, accounts] = await Promise.all([
        apiRequest(`/api/admin/listings${queryString({ page, size: 12, sort: "createdAt,desc" })}`, { token }),
        apiRequest("/api/admin/overview", { token }),
        apiRequest(`/api/admin/users${queryString({ page: usersPage, size: 20, sort: "createdAt,desc" })}`, { token }),
      ]);
      setResult(listings);
      setOverview(stats);
      setUsersResult(accounts);
      setUsers(accounts.content ?? []);
    } catch (cause) {
      setError(cause.message);
    } finally {
      setLoading(false);
    }
  }, [page, token, usersPage]);

  useEffect(() => { load(); }, [load]);

  async function removeListing(event) {
    event.preventDefault();
    if (!reasonFor || !reason.trim()) return;
    setBusy(true);
    setError("");
    setNotice("");
    try {
      await apiRequest(`/api/admin/listings/${reasonFor.id}`, {
        method: "DELETE",
        body: JSON.stringify({ reason: reason.trim() }),
        token,
      });
      setNotice(`"${reasonFor.title}" was removed and the moderation reason was recorded.`);
      setReasonFor(null);
      setReason("");
      await load();
    } catch (cause) {
      setError(cause.message);
    } finally {
      setBusy(false);
    }
  }

  async function changeBan(user) {
    const action = user.banned ? "unban" : "ban";
    if (!window.confirm(`${action === "ban" ? "Ban" : "Unban"} ${user.fullName}?`)) return;
    setBusyUser(user.id);
    setError("");
    setNotice("");
    try {
      await apiRequest(`/api/admin/users/${user.id}/${action}`, { method: "POST", token });
      setNotice(`${user.fullName} was ${action === "ban" ? "banned" : "unbanned"}.`);
      await load();
    } catch (cause) {
      setError(cause.message);
    } finally {
      setBusyUser(null);
    }
  }

  return (
    <div className="admin-dashboard">
      <header className="admin-heading"><div><p className="eyebrow">CAMPUSLOOP · PLATFORM SAFETY</p><h1>Admin dashboard</h1><p>Review listings and help keep the campus marketplace welcoming.</p></div><span className="admin-heading-icon"><ShieldCheck size={23} /></span></header>
      <ErrorMessage>{error}</ErrorMessage><SuccessMessage>{notice}</SuccessMessage>
      <div className="admin-stats">
        <article><span><Users size={18} /></span><div><strong>{overview?.registeredUsers ?? overview?.userCount ?? "—"}</strong><small>Registered users</small></div></article>
        <article><span><Search size={18} /></span><div><strong>{overview?.publishedListings ?? overview?.listingCount ?? "—"}</strong><small>Published listings</small></div></article>
      </div>
      <section className="admin-listing-section">
        <div className="admin-section-heading"><div><p className="eyebrow">ALL STATUSES</p><h2>Listings to review</h2></div><span>{result?.totalElements ?? 0} total</span></div>
        {loading ? <Loading label="Loading all listings..." /> : result?.content?.length ? (
          <>
            <div className="admin-listing-table">
              {result.content.map((listing) => (
                <article className="admin-listing-row" key={listing.id}>
                  <Link to={`/admin/listings/${listing.id}`} className="admin-listing-thumb">{listing.imageUrl ? <img src={resolveMediaUrl(listing.imageUrl)} alt="" /> : <Image size={20} strokeWidth={1.5} aria-hidden="true" />}</Link>
                  <div className="admin-listing-copy"><Link to={`/admin/listings/${listing.id}`}><strong>{listing.title}</strong></Link><small>{listing.ownerName} · {listing.category.replaceAll("_", " ").toLowerCase()}</small></div>
                  <span className={`status-pill status-${listing.status.toLowerCase()}`}><span />{listing.status === "COMPLETED" ? "archived" : listing.status.toLowerCase()}</span>
                  {listing.deletedAt ? <span className="admin-archived-label">Removed</span> : listing.status === "COMPLETED" ? <span className="admin-archived-label">Archived · read only</span> : <button className="moderation-delete" type="button" onClick={() => { setReasonFor(listing); setReason(""); }}><Trash2 size={15} /> Remove</button>}
                  <Link className="admin-view-link" to={`/admin/listings/${listing.id}`} aria-label={`Inspect ${listing.title}`}><ArrowUpRight size={17} /></Link>
                </article>
              ))}
            </div>
            <div className="moderation-pagination"><button type="button" className="button button-secondary" disabled={result.first} onClick={() => setPage((value) => Math.max(0, value - 1))}>Previous</button><span>Page {result.number + 1} of {Math.max(result.totalPages, 1)}</span><button type="button" className="button button-secondary" disabled={result.last} onClick={() => setPage((value) => value + 1)}>Next</button></div>
          </>
        ) : !error ? <div className="empty-dashboard"><h2>No listings found</h2><p>New listings will appear here for review.</p></div> : null}
      </section>
      <section className="admin-listing-section admin-users-section">
        <div className="admin-section-heading"><div><p className="eyebrow">ACCOUNT MANAGEMENT</p><h2>Users</h2></div><span>{usersResult?.totalElements ?? 0} total</span></div>
        <div className="admin-user-table">
          {users.map((account) => (
            <article className="admin-user-row" key={account.id}>
              <div><strong>{account.fullName}</strong><small>{account.email}</small></div>
              <span className={`admin-user-state ${account.banned ? "admin-user-banned" : ""}`}>{account.role}{account.banned ? " · BANNED" : ""}</span>
              {account.role !== "ADMIN" && <button className="moderation-delete" type="button" disabled={busyUser === account.id} onClick={() => changeBan(account)}><Ban size={14} />{busyUser === account.id ? "Saving..." : account.banned ? "Unban" : "Ban user"}</button>}
            </article>
          ))}
        </div>
        {usersResult?.totalPages > 1 && <div className="moderation-pagination"><button type="button" className="button button-secondary" disabled={usersResult.first} onClick={() => setUsersPage((value) => Math.max(0, value - 1))}>Previous</button><span>Page {usersResult.number + 1} of {usersResult.totalPages}</span><button type="button" className="button button-secondary" disabled={usersResult.last} onClick={() => setUsersPage((value) => value + 1)}>Next</button></div>}
      </section>
      {reasonFor && <div className="admin-modal-backdrop" role="presentation" onMouseDown={(event) => { if (event.target === event.currentTarget && !busy) setReasonFor(null); }}>
        <form className="admin-reason-modal" onSubmit={removeListing} role="dialog" aria-modal="true" aria-labelledby="moderation-title">
          <span className="admin-heading-icon"><ShieldCheck size={21} /></span><h2 id="moderation-title">Remove listing?</h2><p>This removes <strong>{reasonFor.title}</strong> from public browsing. The moderation record will be kept.</p>
          <label htmlFor="moderation-reason">Reason for removal</label><textarea id="moderation-reason" value={reason} onChange={(event) => setReason(event.target.value)} maxLength={1000} rows={4} required placeholder="Describe the policy violation..." />
          <div className="admin-modal-actions"><button type="button" className="button button-secondary" onClick={() => setReasonFor(null)} disabled={busy}>Cancel</button><button type="submit" className="button button-danger" disabled={busy || !reason.trim()}>{busy ? "Removing..." : "Confirm removal"}</button></div>
        </form>
      </div>}
    </div>
  );
}
