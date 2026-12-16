import { ArrowUpRight, Heart } from "lucide-react";
import { Link } from "react-router-dom";
import { resolveMediaUrl } from "../api";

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
  return (
    <article className="listing-card">
      <Link to={`/listings/${listing.id}`} className={`listing-image ${imageTone}`} aria-label={`View ${listing.title}`}>
        {listing.imageUrl
          ? <img src={resolveMediaUrl(listing.imageUrl)} alt={listing.title} loading="lazy" />
          : <span className="image-placeholder" aria-hidden="true">{listing.category === "BOOKS" ? "📚" : listing.category === "ELECTRONICS" ? "🎧" : listing.category === "DORMITORY" ? "🪴" : "✦"}</span>}
        <TransactionBadge type={listing.transactionType} />
        <span className="card-image-arrow"><ArrowUpRight size={17} /></span>
      </Link>
      <div className="listing-card-copy">
        <div className="listing-card-title-row">
          <Link to={`/listings/${listing.id}`} className="listing-card-title">{listing.title}</Link>
          <button type="button" className="heart-button" aria-label={`Save ${listing.title}`} title="Sign in to save items"><Heart size={17} /></button>
        </div>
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
