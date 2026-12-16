import { useEffect, useRef, useState } from "react";
import { ArrowLeft, ArrowRight, ImagePlus, Sparkles } from "lucide-react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { apiRequest, resolveMediaUrl } from "../api";
import { useAuth } from "../auth/AuthContext";
import { ErrorMessage } from "../components/Feedback";

const initialForm = { title: "", description: "", category: "BOOKS", condition: "GOOD", transactionType: "FREE", price: "", imageUrl: "" };

export default function CreateListingPage({ edit = false }) {
  const [form, setForm] = useState(initialForm);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [loading, setLoading] = useState(edit);
  const [imageFile, setImageFile] = useState(null);
  const [imagePreview, setImagePreview] = useState("");
  const imageInput = useRef(null);
  const { token } = useAuth();
  const navigate = useNavigate();
  const { id } = useParams();

  useEffect(() => {
    if (!edit) return;
    let active = true;
    apiRequest(`/api/listings/${id}`)
      .then((listing) => {
        if (active) {
          setForm({
            title: listing.title,
            description: listing.description,
            category: listing.category,
            condition: listing.condition,
            transactionType: listing.transactionType,
            price: listing.price ?? "",
            imageUrl: listing.imageUrl ?? "",
          });
        }
      })
      .catch((cause) => { if (active) setError(cause.message); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [edit, id]);

  useEffect(() => {
    if (!imageFile) {
      setImagePreview("");
      return;
    }
    const preview = URL.createObjectURL(imageFile);
    setImagePreview(preview);
    return () => URL.revokeObjectURL(preview);
  }, [imageFile]);

  function change(event) {
    setForm((current) => ({ ...current, [event.target.name]: event.target.value }));
  }

  function chooseImage(event) {
    const file = event.target.files?.[0] ?? null;
    if (!file) return;
    if (!["image/jpeg", "image/png"].includes(file.type) || file.size > 5 * 1024 * 1024) {
      setError("Choose a PNG or JPEG image that is 5 MB or smaller.");
      event.target.value = "";
      return;
    }
    setError("");
    setImageFile(file);
  }

  function removeImage() {
    setImageFile(null);
    setForm((current) => ({ ...current, imageUrl: "" }));
    if (imageInput.current) imageInput.current.value = "";
  }

  async function submit(event) {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      const payload = {
        ...form,
        price: form.transactionType === "SALE" ? Number(form.price) : null,
        imageUrl: form.imageUrl.trim() || null,
      };
      const body = new FormData();
      body.append("listing", new Blob([JSON.stringify(payload)], { type: "application/json" }));
      if (imageFile) body.append("image", imageFile);
      const listing = await apiRequest(edit ? `/api/listings/${id}` : "/api/listings", {
        method: edit ? "PUT" : "POST",
        token,
        body,
      });
      navigate(`/listings/${listing.id}`);
    } catch (cause) {
      setError(cause.message);
    } finally {
      setBusy(false);
    }
  }

  if (loading) return <div className="page-wrap"><div className="loading-state">Loading your listing...</div></div>;
  if (edit && error && !form.title) return <div className="page-wrap detail-not-found"><ErrorMessage>{error}</ErrorMessage><Link className="button button-primary" to="/dashboard">Back to dashboard</Link></div>;

  return (
    <div className="page-wrap create-page">
      <Link to={edit ? "/dashboard" : "/"} className="back-link"><ArrowLeft size={16} /> {edit ? "Back to dashboard" : "Back to explore"}</Link>
      <div className="create-heading"><span className="create-spark"><Sparkles size={20} /></span><p className="eyebrow">{edit ? "YOUR LISTING" : "PASS IT ON"}</p><h1>{edit ? "Make it just right." : "Give it a new story."}</h1><p>{edit ? "Update the details so the right person can find it." : "Someone on campus might be looking for exactly what you have."}</p></div>
      <form className="create-form" onSubmit={submit}>
        <ErrorMessage>{error}</ErrorMessage>
        <div className="create-form-heading"><div><h2>The good stuff</h2><p>Tell us a little about what you’re sharing.</p></div><span className="required-note">* Required</span></div>
        <div className="form-field"><label htmlFor="title">What are you passing on? <span>*</span></label><input id="title" name="title" value={form.title} onChange={change} maxLength={120} required placeholder="e.g. Calculus textbook, barely used" /></div>
        <div className="form-field"><label htmlFor="description">A little more about it <span>*</span></label><textarea id="description" name="description" value={form.description} onChange={change} maxLength={5000} required rows={5} placeholder="Share the details someone would want to know — condition, how you used it, anything helpful..." /><span className="field-counter">{form.description.length}/5000</span></div>
        <div className="form-two-col">
          <div className="form-field"><label htmlFor="category">Category <span>*</span></label><select id="category" name="category" value={form.category} onChange={change}><option value="BOOKS">Books & study</option><option value="ELECTRONICS">Electronics</option><option value="LAB_EQUIPMENT">Study gear</option><option value="DORMITORY">Dorm life</option><option value="OTHER">Other</option></select></div>
          <div className="form-field"><label htmlFor="condition">Condition <span>*</span></label><select id="condition" name="condition" value={form.condition} onChange={change}><option value="NEW">New</option><option value="LIKE_NEW">Like new</option><option value="GOOD">Good</option><option value="FAIR">Fair</option></select></div>
        </div>
        <div className="form-field"><label>How would you like to pass it on? <span>*</span></label><div className="transaction-options">
          {[["FREE", "Give it away", "Free to someone who needs it"], ["EXCHANGE", "Exchange", "Trade for something useful"], ["SALE", "Sell it", "Set a fair price"]].map(([value, title, caption]) => <label key={value} className={`transaction-option ${form.transactionType === value ? "transaction-option-active" : ""}`}><input type="radio" name="transactionType" value={value} checked={form.transactionType === value} onChange={change} /><span className="option-radio" /><span><strong>{title}</strong><small>{caption}</small></span></label>)}
        </div></div>
        {form.transactionType === "SALE" && <div className="form-field"><label htmlFor="price">Price in tenge (₸) <span>*</span></label><input id="price" name="price" type="number" min="1" step="0.01" value={form.price} onChange={change} required placeholder="e.g. 4,000" /></div>}
        <div className="form-field">
          <label htmlFor="listing-image">Add a photo <span className="optional-label">OPTIONAL</span></label>
          <div className="image-upload">
            <div className="input-wrap image-url-field"><ImagePlus size={18} /><input ref={imageInput} id="listing-image" type="file" accept="image/png,image/jpeg" onChange={chooseImage} /></div>
            <span className="field-help">Choose a PNG or JPEG image, up to 5 MB.</span>
            {(imagePreview || form.imageUrl) && <div className="image-upload-preview"><img src={imagePreview || resolveMediaUrl(form.imageUrl)} alt="Listing preview" /><button className="mini-action delete-action" type="button" onClick={removeImage}>Remove photo</button></div>}
          </div>
        </div>
        <div className="create-form-footer"><p>✳ Keep it honest and kind.</p><button className="button button-primary" type="submit" disabled={busy}>{busy ? (edit ? "Saving..." : "Sharing...") : (edit ? "Save changes" : "Share this item")} {!busy && <ArrowRight size={17} />}</button></div>
      </form>
    </div>
  );
}
