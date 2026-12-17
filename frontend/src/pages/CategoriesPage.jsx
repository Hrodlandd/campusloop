import { useEffect, useState } from "react";
import { ArrowUpRight, BookOpen, Laptop, Package, Shapes, Sofa } from "lucide-react";
import { Link } from "react-router-dom";
import { apiRequest } from "../api";
import { ErrorMessage, Loading } from "../components/Feedback";

const categories = [
  { value: "BOOKS", title: "Books & study", description: "Textbooks, notes, and study essentials.", icon: BookOpen },
  { value: "ELECTRONICS", title: "Electronics", description: "Devices and useful tech for campus life.", icon: Laptop },
  { value: "LAB_EQUIPMENT", title: "Study gear", description: "Tools and supplies for classes and projects.", icon: Package },
  { value: "DORMITORY", title: "Dorm life", description: "Items for dorm rooms and campus housing.", icon: Sofa },
  { value: "OTHER", title: "Other", description: "Good finds that don't fit in another category.", icon: Shapes },
];

export default function CategoriesPage() {
  const [counts, setCounts] = useState({});
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let active = true;
    apiRequest("/api/listings/category-counts")
      .then((result) => { if (active) setCounts(result); })
      .catch((cause) => { if (active) setError(cause.message); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, []);

  return (
    <div className="page-wrap categories-page">
      <header className="categories-heading"><h1>Browse by category</h1></header>
      <ErrorMessage>{error}</ErrorMessage>
      {loading ? <Loading label="Loading categories..." /> : (
        <div className="categories-grid">
          {categories.map(({ value, title, description, icon: Icon }) => (
            <Link className="category-card" to={`/categories/${value}`} key={value}>
              <span className="category-card-icon"><Icon size={24} /></span>
              <span className="category-card-copy"><strong>{title}</strong><small>{description}</small><small>{counts[value] ?? 0} available listings</small></span>
              <ArrowUpRight size={18} />
            </Link>
          ))}
        </div>
      )}
    </div>
  );
}
