import { useState } from "react";
import { ArrowUpRight, Heart, Image } from "lucide-react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { resolveMediaUrl } from "../api";
import { useAuth } from "../auth/AuthContext";
import { useFollowed } from "../followed/FollowedContext";

const categoryLabels = {
  BOOKS: "Books & study",
  ELECTRONICS: "Electronics",
  LAB_EQUIPMENT: "Study gear",
  DORMITORY: "Dorm life",
  OTHER: "Other",
};

const colors = ["lavender", "mint", "cream", "blue", "peach"];

export function TransactionBadge({ type }) {
  const label = { SALE: "For sale", FREE: "Free", EXCHANGE: "Exchange" }[type] ?? type;
  return <span className={`transaction-badge badge-${type?.toLowerCase()}`}>{label}</span>;
}

export default function ListingCard({ listing, index = 0 }) {
  const imageTone = colors[index % colors.length];
  const { user } = useAuth();
  const { followedIds, toggleFollow, loading: followedLoading } = useFollowed();
  const navigate = useNavigate();
  const location = useLocation();
  const [followError, setFollowError] = useState("");
  const [savingFollow, setSavingFollow] = useState(false);
  const isFollowed = followedIds.has(listing.id);

  async function handleFollow() {
    if (!user) {
      navigate("/login", { state: { from: location } });
      return;
    }
    setSavingFollow(true);
    setFollowError("");
    try {
      await toggleFollow(listing);
    } catch (error) {
      setFollowError(error.message);
    } finally {
      setSavingFollow(false);
    }
  }

  return (
    <article className="listing-card">
      <Link to={`/listings/${listing.id}`} className={`listing-image ${imageTone}`} aria-label={`View ${listing.title}`}>
        {listing.imageUrl
          ? <img src={resolveMediaUrl(listing.imageUrl)} alt={listing.title} loading="lazy" />
          : <Image className="image-placeholder" aria-hidden="true" size={40} strokeWidth={1.5} />}
        <TransactionBadge type={listing.transactionType} />
        <span className="card-image-arrow"><ArrowUpRight size={17} /></span>
      </Link>
      <div className="listing-card-copy">
        <div className="listing-card-title-row">
          <Link to={`/listings/${listing.id}`} className="listing-card-title">{listing.title}</Link>
          <button
            type="button"
            className={`heart-button ${isFollowed ? "heart-button-followed" : ""}`}
            aria-label={`${isFollowed ? "Unfollow" : "Follow"} ${listing.title}`}
            aria-pressed={isFollowed}
            title={!user ? "Sign in to follow this listing" : isFollowed ? "Remove from followed listings" : "Add to followed listings"}
            disabled={followedLoading || savingFollow}
            onClick={handleFollow}
          ><Heart size={17} fill={isFollowed ? "currentColor" : "none"} /></button>
        </div>
        {followError && <p className="follow-error" role="alert">{followError}</p>}
        <div className="listing-card-meta">
          <span>{categoryLabels[listing.category] ?? listing.category}</span>
          <span className="meta-dot" />
          <span>{listing.condition?.replaceAll("_", " ")}</span>
        </div>
        <div className="listing-card-price">
          {listing.transactionType === "SALE" ? <span>₸ {Number(listing.price).toLocaleString("en-US")}</span> : <span>{listing.transactionType === "FREE" ? "Free" : "Open to exchange"}</span>}
          <span className="listing-owner">{listing.ownerName}</span>
        </div>
      </div>
    </article>
  );
}
