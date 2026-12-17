import { Link, Outlet, useNavigate } from "react-router-dom";
import { LayoutDashboard, LogOut, ShieldCheck } from "lucide-react";
import { useAuth } from "../auth/AuthContext";
import Logo from "./Logo";

export default function AdminLayout() {
  const { signOut } = useAuth();
  const navigate = useNavigate();

  function logout() {
    signOut();
    navigate("/", { replace: true });
  }

  return (
    <div className="admin-shell">
      <header className="admin-topbar"><Logo /><span className="admin-badge"><ShieldCheck size={15} /> ADMIN CONSOLE</span><button type="button" className="button button-secondary" onClick={logout}><LogOut size={15} /> Log out</button></header>
      <div className="admin-workspace">
        <aside className="admin-sidebar"><p className="eyebrow">ADMINISTRATION</p><Link to="/admin" className="admin-nav-link"><LayoutDashboard size={17} /> Overview & moderation</Link><p className="admin-sidebar-note">Manage campus listings and keep the community safe.</p></aside>
        <main className="admin-main"><Outlet /></main>
      </div>
    </div>
  );
}
