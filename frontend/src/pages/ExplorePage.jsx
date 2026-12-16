import { useEffect, useState } from "react";
import { ArrowRight, ArrowUpRight, ChevronDown, Search } from "lucide-react";
import { Link, useSearchParams } from "react-router-dom";
import { apiRequest, queryString } from "../api";
import { useAuth } from "../auth/AuthContext";
import ListingCard from "../components/ListingCard";
import { ErrorMessage, Loading } from "../components/Feedback";

const categories = [
  { label: "Everything", value: "" },
  { label: "Textbooks", value: "BOOKS" },
  { label: "Electronics", value: "ELECTRONICS" },
  { label: "Dorm life", value: "DORMITORY" },
  { label: "Study gear", value: "LAB_EQUIPMENT" },
];

export default function ExplorePage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const [keyword, setKeyword] = useState(searchParams.get("keyword") ?? "");
  const [listings, setListings] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const selectedCategory = searchParams.get("category") ?? "";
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

  function selectCategory(value) {
    const next = new URLSearchParams(searchParams);
    value ? next.set("category", value) : next.delete("category");
    setSearchParams(next);
  }

  return (
    <div className="page-wrap explore-page">
      <section className="explore-hero">
        <h1>Find something useful.<br /><span>Pass something on.</span></h1>
        <form className="search-form" role="search" onSubmit={submitSearch}>
          <Search size={22} />
          <label className="sr-only" htmlFor="listing-search">Search listings</label>
          <input id="listing-search" value={keyword} onChange={(event) => setKeyword(event.target.value)} placeholder="Search for textbooks, electronics, and more..." />
          {keyword && <button type="button" className="search-clear" onClick={() => { setKeyword(""); setSearchParams({}); }}>Clear</button>}
          <button className="button button-primary search-submit" type="submit">Search</button>
        </form>
      </section>

      <section className="trust-strip">
        <div className="trust-avatars"><span>R</span><span>A</span><span>M</span><span>+</span></div>
        <p><strong>A little more community.</strong> A lot less waste.</p>
        <span className="trust-separator" />
        <p className="trust-sub">Made for your campus, by your campus <span>✦</span></p>
        <Link to="/register" className="trust-link">Join the loop <ArrowRight size={15} /></Link>
      </section>

      <section className="listings-section" id="recently-shared">
        <div className="section-heading">
          <div><p className="eyebrow">A FRESH START FOR GOOD THINGS</p><h2>Recently shared <span>✳</span></h2></div>
          <button className="sort-button" type="button">Newest first <ChevronDown size={15} /></button>
        </div>
        <div className="category-row" aria-label="Filter by category">
          {categories.map((category) => <button key={category.value || "all"} type="button" className={`category-chip ${selectedCategory === category.value ? "category-chip-active" : ""}`} aria-pressed={selectedCategory === category.value} onClick={() => selectCategory(category.value)}>{category.label}</button>)}
          <button className="category-more" type="button" onClick={() => document.getElementById("listing-search")?.focus()}>More filters <ChevronDown size={15} /></button>
        </div>
        <ErrorMessage>{error}</ErrorMessage>
        {loading ? <Loading label="Finding good things..." /> : listings.length ? (
          <div className="listing-grid">{listings.map((listing, index) => <ListingCard key={listing.id} listing={listing} index={index} />)}</div>
        ) : !error ? (
          <div className="empty-explore">
            <span className="empty-illustration">✳</span>
            <div><h3>No listings just yet</h3><p>Be the first to give something a second life on your campus.</p></div>
            <Link to={user ? "/create" : "/register"} className="button button-primary">Share your first item <ArrowUpRight size={16} /></Link>
          </div>
        ) : null}
      </section>

      <section className="community-banner" id="how-it-works">
        <div className="community-mark">↗</div>
        <div><p className="eyebrow">THE GOOD STUFF GOES AROUND</p><h2>One student’s “I’m done with this”<br />is another’s “I needed this.”</h2></div>
        <Link to={user ? "/create" : "/register"} className="button button-dark">Pass it on <ArrowRight size={16} /></Link>
      </section>
      <footer className="page-footer"><span>© 2025 CampusLoop</span><span>Made with care for MUIT students <span className="footer-heart">♥</span></span><a href="#top" onClick={(event) => { event.preventDefault(); window.scrollTo({ top: 0, behavior: "smooth" }); }}>Back to top ↑</a></footer>
    </div>
  );
}
