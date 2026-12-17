import { useEffect, useState } from "react";
import { ArrowUpRight, Search } from "lucide-react";
import { Link, useSearchParams } from "react-router-dom";
import { apiRequest, queryString } from "../api";
import { useAuth } from "../auth/AuthContext";
import ListingCard from "../components/ListingCard";
import { ErrorMessage, Loading } from "../components/Feedback";

export default function ExplorePage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const [keyword, setKeyword] = useState(searchParams.get("keyword") ?? "");
  const [listings, setListings] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const { user } = useAuth();

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError("");
    const timer = window.setTimeout(() => {
      apiRequest(`/api/listings${queryString({
        keyword: searchParams.get("keyword"),
        category: searchParams.get("category"),
        transactionType: searchParams.get("type"),
        page: 0,
        size: 12,
        sort: "createdAt,desc",
      })}`)
        .then((page) => { if (active) setListings(page.content ?? []); })
        .catch((cause) => { if (active) setError(cause.message); })
        .finally(() => { if (active) setLoading(false); });
    }, searchParams.get("keyword") ? 200 : 0);
    return () => { active = false; window.clearTimeout(timer); };
  }, [searchParams]);

  function submitSearch(event) {
    event.preventDefault();
    const next = new URLSearchParams(searchParams);
    keyword.trim() ? next.set("keyword", keyword.trim()) : next.delete("keyword");
    setSearchParams(next);
  }

  return (
    <div className="page-wrap explore-page">
      <section className="explore-hero">
        <h1>Campus marketplace</h1>
        <form className="search-form" role="search" onSubmit={submitSearch}>
          <Search size={22} />
          <label className="sr-only" htmlFor="listing-search">Search listings</label>
          <input id="listing-search" value={keyword} onChange={(event) => setKeyword(event.target.value)} placeholder="Search for textbooks, electronics, and more..." />
          {keyword && <button type="button" className="search-clear" onClick={() => { setKeyword(""); setSearchParams({}); }}>Clear</button>}
          <button className="button button-primary search-submit" type="submit">Search</button>
        </form>
      </section>

      <section className="listings-section" id="recently-shared">
        <div className="section-heading">
          <div><h2>Recently shared</h2></div>
        </div>
        <ErrorMessage>{error}</ErrorMessage>
        {loading ? <Loading label="Loading listings..." /> : listings.length ? (
          <div className="listing-grid">{listings.map((listing, index) => <ListingCard key={listing.id} listing={listing} index={index} />)}</div>
        ) : !error ? (
          <div className="empty-explore">
            <div><h3>No listings yet</h3><p>Create the first listing for this marketplace.</p></div>
            <Link to={user ? "/create" : "/register"} className="button button-primary">Share your first item <ArrowUpRight size={16} /></Link>
          </div>
        ) : null}
      </section>

      <footer className="page-footer"><span>© 2025 CampusLoop</span><span>IITU · Almaty</span><a href="#top" onClick={(event) => { event.preventDefault(); window.scrollTo({ top: 0, behavior: "smooth" }); }}>Back to top ↑</a></footer>
    </div>
  );
}
