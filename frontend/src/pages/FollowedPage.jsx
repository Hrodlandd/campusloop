import { useEffect } from "react";
import { Heart } from "lucide-react";
import { Link } from "react-router-dom";
import { ErrorMessage, Loading } from "../components/Feedback";
import ListingCard from "../components/ListingCard";
import { useFollowed } from "../followed/FollowedContext";

export default function FollowedPage() {
  const { listings, loading, error, refreshFollowed } = useFollowed();

  useEffect(() => {
    refreshFollowed();
  }, [refreshFollowed]);

  return (
    <div className="page-wrap followed-page">
      <header className="followed-heading">
        <div>
          <p className="eyebrow">YOUR SAVED FINDS</p>
          <h1>Followed listings</h1>
          <p>Listings you follow stay here while they are still active.</p>
        </div>
        <Heart size={25} aria-hidden="true" />
      </header>
      <ErrorMessage>{error}</ErrorMessage>
      {loading ? <Loading label="Loading followed listings..." /> : listings.length ? (
        <div className="listing-grid">
          {listings.map((listing, index) => (
            <ListingCard key={listing.id} listing={listing} index={index} />
          ))}
        </div>
      ) : (
        <div className="empty-dashboard followed-empty">
          <h2>No followed listings</h2>
          <p>Tap the heart on a listing to save it here. Completed listings are removed automatically.</p>
          <Link className="button button-primary" to="/">Explore listings</Link>
        </div>
      )}
    </div>
  );
}
