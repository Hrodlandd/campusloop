import { Link } from "react-router-dom";
import { Repeat2 } from "lucide-react";

export default function Logo({ light = false }) {
  return (
    <Link className={`brand ${light ? "brand-light" : ""}`} to="/" aria-label="CampusLoop home">
      <span className="brand-mark"><Repeat2 size={19} strokeWidth={2.5} /></span>
      <span>Campus<span>Loop</span></span>
    </Link>
  );
}
