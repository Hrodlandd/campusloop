import { useEffect, useState } from "react";
import { ArrowLeft, Search } from "lucide-react";
import { Link, useParams, useSearchParams } from "react-router-dom";
import { apiRequest, queryString } from "../api";
import ListingCard from "../components/ListingCard";
import { ErrorMessage, Loading } from "../components/Feedback";

const categories = {
  BOOKS: ["Books & study", "Textbooks, notes, and study essentials."],
  ELECTRONICS: ["Electronics", "Devices and useful tech for campus life."],
  LAB_EQUIPMENT: ["Study gear", "Tools and supplies for classes and projects."],
  DORMITORY: ["Dorm life", "Items for dorm rooms and campus housing."],
  OTHER: ["Other", "Good finds that don't fit in another category."],
};

export default function CategoryDetailPage() {
  const { category } = useParams();
  const [searchParams, setSearchParams] = useSearchParams();
  const [keyword, setKeyword] = useState(searchParams.get("keyword") ?? "");
  const [page, setPage] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const details = categories[category];

  useEffect(() => {
    setKeyword(searchParams.get("keyword") ?? "");
    const requestedPage = Number(searchParams.get("page") ?? 0);
    const pageNumber = Number.isInteger(requestedPage) && requestedPage >= 0 ? requestedPage : 0;
    let active = true;
    setLoading(true);
    setError("");
    apiRequest(`/api/listings${queryString({
      category,
      keyword: searchParams.get("keyword"),
      page: pageNumber,
      size: 24,
      sort: "createdAt,desc",
    })}`)
      .then((result) => { if (active) setPage(result); })
      .catch((cause) => { if (active) setError(cause.message); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [category, searchParams]);

  if (!details) return <div className="page-wrap"><ErrorMessage>That category does not exist.</ErrorMessage><Link to="/categories">Browse all categories</Link></div>;

  function search(event) {
    event.preventDefault();
    const next = new URLSearchParams();
    if (keyword.trim()) next.set("keyword", keyword.trim());
    setSearchParams(next);
  }

  function changePage(nextPage) {
    const next = new URLSearchParams(searchParams);
    if (nextPage > 0) next.set("page", String(nextPage));
    else next.delete("page");
    setSearchParams(next);
  }

  return (
    <div className="page-wrap category-detail-page">
      <Link to="/categories" className="back-link"><ArrowLeft size={16} /> All categories</Link>
      <header className="categories-heading"><h1>{details[0]}</h1><p>{details[1]}</p></header>
      <form className="search-form category-search" role="search" onSubmit={search}><Search size={20} /><label className="sr-only" htmlFor="category-search">Search in {details[0]}</label><input id="category-search" value={keyword} onChange={(event) => setKeyword(event.target.value)} placeholder={`Search ${details[0].toLowerCase()}...`} /><button className="button button-primary search-submit" type="submit">Search</button></form>
      <ErrorMessage>{error}</ErrorMessage>
      {loading ? <Loading label={`Finding ${details[0].toLowerCase()}...`} /> : page?.content?.length ? (
        <><p className="category-result-count">{page.totalElements} available listings</p><div className="listing-grid">{page.content.map((listing, index) => <ListingCard key={listing.id} listing={listing} index={index} />)}</div>{page.totalPages > 1 && <div className="moderation-pagination"><button type="button" className="button button-secondary" disabled={page.first} onClick={() => changePage(page.number - 1)}>Previous</button><span>Page {page.number + 1} of {page.totalPages}</span><button type="button" className="button button-secondary" disabled={page.last} onClick={() => changePage(page.number + 1)}>Next</button></div>}</>
      ) : !error ? <div className="empty-explore"><div><h3>No listings here yet</h3><p>Try a different search or check back later.</p></div><Link to="/categories" className="button button-primary">Browse categories</Link></div> : null}
    </div>
  );
}
