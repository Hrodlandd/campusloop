import { useEffect, useState } from "react";
import { Camera, CalendarDays, Pencil, Trash2, UserRound } from "lucide-react";
import { Link } from "react-router-dom";
import { apiRequest, resolveMediaUrl } from "../api";
import { useAuth } from "../auth/AuthContext";
import { ErrorMessage, Loading, SuccessMessage } from "../components/Feedback";
import ListingCard from "../components/ListingCard";

export default function ProfilePage() {
  const { user, token, updateProfile, syncProfile } = useAuth();
  const [profile, setProfile] = useState(user);
  const [listings, setListings] = useState([]);
  const [bio, setBio] = useState(user?.bio ?? "");
  const [editing, setEditing] = useState(false);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");

  async function load() {
    setError("");
    try {
      const [current, mine] = await Promise.all([
        apiRequest("/api/users/me", { token }),
        apiRequest("/api/listings/mine", { token }),
      ]);
      setProfile(current);
      setBio(current.bio ?? "");
      setListings(mine);
    } catch (cause) {
      setError(cause.message);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => { load(); }, [token]);

  async function saveBio(event) {
    event.preventDefault();
    setSaving(true);
    setError("");
    setNotice("");
    try {
      const updated = await updateProfile({ bio });
      setProfile(updated);
      setBio(updated.bio ?? "");
      setNotice("Your bio has been updated.");
      setEditing(false);
    } catch (cause) {
      setError(cause.message);
    } finally {
      setSaving(false);
    }
  }

  async function changePhoto(event) {
    const file = event.target.files?.[0];
    if (!file) return;
    setError("");
    setNotice("");
    if (!["image/jpeg", "image/png"].includes(file.type) || file.size > 5 * 1024 * 1024) {
      setError("Choose a PNG or JPEG image that is 5 MB or smaller.");
      event.target.value = "";
      return;
    }
    const body = new FormData();
    body.append("image", file);
    setSaving(true);
    try {
      const updated = await apiRequest("/api/users/me/profile-image", { method: "POST", token, body });
      setProfile(updated);
      syncProfile(updated);
      setNotice("Your profile picture has been updated.");
    } catch (cause) {
      setError(cause.message);
    } finally {
      setSaving(false);
      event.target.value = "";
    }
  }

  async function removePhoto() {
    setSaving(true);
    setError("");
    try {
      const updated = await apiRequest("/api/users/me/profile-image", { method: "DELETE", token });
      setProfile(updated);
      syncProfile(updated);
      setNotice("Your default avatar is restored.");
    } catch (cause) {
      setError(cause.message);
    } finally {
      setSaving(false);
    }
  }

  async function deleteListing(id) {
    if (!window.confirm("Delete this listing? Pending requests will be declined. Reserved listings cannot be deleted.")) return;
    setError("");
    try {
      await apiRequest(`/api/listings/${id}`, { method: "DELETE", token });
      setListings((current) => current.filter((listing) => listing.id !== id));
      setNotice("Listing deleted.");
    } catch (cause) {
      setError(cause.message);
    }
  }

  if (loading) return <div className="page-wrap"><Loading label="Opening your profile..." /></div>;

  return (
    <div className="page-wrap profile-page">
      <ErrorMessage>{error}</ErrorMessage><SuccessMessage>{notice}</SuccessMessage>
      <section className="profile-card">
        <div className="profile-avatar-wrap">
          {profile?.profileImageUrl ? <img className="profile-avatar" src={resolveMediaUrl(profile.profileImageUrl)} alt="" /> : <span className="profile-avatar profile-avatar-default"><UserRound size={42} /></span>}
          <label className="profile-photo-button" title="Change profile picture"><Camera size={16} /><input type="file" accept="image/png,image/jpeg" onChange={changePhoto} disabled={saving} /></label>
        </div>
        <div className="profile-identity"><p className="eyebrow">YOUR CAMPUS PROFILE</p><h1>{profile?.fullName}</h1><p>{profile?.email}</p><p className="profile-joined"><CalendarDays size={15} /> Joined {profile?.createdAt ? new Date(profile.createdAt).toLocaleDateString() : "CampusLoop"}</p></div>
        {profile?.profileImageUrl && <button className="mini-action delete-action profile-remove-photo" type="button" onClick={removePhoto} disabled={saving}><Trash2 size={14} />Remove photo</button>}
      </section>
      <section className="profile-bio-card">
        <div className="profile-section-heading"><div><p className="eyebrow">PROFILE</p><h2>Bio</h2></div><button className="mini-action" type="button" onClick={() => setEditing((current) => !current)}><Pencil size={14} />{editing ? "Cancel" : "Edit bio"}</button></div>
        {editing ? <form onSubmit={saveBio}><div className="form-field"><label htmlFor="profile-bio">Your bio</label><textarea id="profile-bio" value={bio} onChange={(event) => setBio(event.target.value)} maxLength={500} rows={4} placeholder="Write a short description" /><span className="field-counter">{bio.length}/500</span></div><button className="button button-primary" type="submit" disabled={saving}>{saving ? "Saving..." : "Save bio"}</button></form> : <p className="profile-bio-text">{profile?.bio || "No bio has been added."}</p>}
      </section>
      <section className="profile-listings-section">
        <div className="profile-section-heading"><div><p className="eyebrow">YOUR CONTRIBUTIONS</p><h2>My listings <span>({listings.length})</span></h2></div><Link className="button button-primary" to="/create">Post an item</Link></div>
        {listings.length ? <div className="listing-grid">{listings.map((listing, index) => <article className="profile-listing" key={listing.id}><ListingCard listing={listing} index={index} /><div className="profile-listing-actions"><span className={`status-pill status-${listing.status.toLowerCase()}`}><span />{listing.status === "COMPLETED" ? "archived" : listing.status.toLowerCase()}</span><div><Link className="mini-action" to={`/listings/${listing.id}`}>View</Link>{listing.status === "AVAILABLE" && <Link className="mini-action" to={`/listings/${listing.id}/edit`}>Edit</Link>}{listing.status !== "COMPLETED" && <button type="button" className="mini-action delete-action" onClick={() => deleteListing(listing.id)} aria-label={`Delete ${listing.title}`}><Trash2 size={14} /></button>}</div></div></article>)}</div> : <div className="empty-dashboard"><h2>No listings yet</h2><p>Share something useful with your campus.</p><Link className="button button-primary" to="/create">Create a listing</Link></div>}
      </section>
    </div>
  );
}
