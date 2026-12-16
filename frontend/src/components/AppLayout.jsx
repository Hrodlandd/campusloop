import { useState } from "react";
import { Link, NavLink, Outlet, useLocation, useNavigate } from "react-router-dom";
import {
  ChevronDown, Compass, LayoutDashboard, Menu, Plus, Search, ShieldCheck, X,
} from "lucide-react";
import { useAuth } from "../auth/AuthContext";
import Logo from "./Logo";

const navigation = [
  { label: "Explore", to: "/", icon: Compass, end: true },
  { label: "Categories", to: "/?category=BOOKS", icon: Search },
  { label: "Create listing", to: "/create", icon: Plus, auth: true },
  { label: "My dashboard", to: "/dashboard", icon: LayoutDashboard, auth: true },
  { label: "Moderation", to: "/moderation", icon: ShieldCheck, roles: ["ADMIN", "MODERATOR"] },
];

export default function AppLayout() {
  const { user, signOut } = useAuth();
  const [drawerOpen, setDrawerOpen] = useState(false);
  const location = useLocation();
  const navigate = useNavigate();

  function handleSignOut() {
    signOut();
    navigate("/");
  }

  return (
    <div className="app-shell">
      <header className="topbar">
        <button className="icon-button mobile-menu" type="button" aria-label="Open navigation" onClick={() => setDrawerOpen(true)}>
          <Menu size={21} />
        </button>
        <Logo />
        <nav className="top-links" aria-label="Main links">
          <a href="#how-it-works">How it works</a>
          {user ? (
            <button type="button" className="user-menu" onClick={handleSignOut}>
              <span className="avatar avatar-small">{user.fullName?.charAt(0) ?? "C"}</span>
              <span>{user.fullName?.split(" ")[0] ?? "Account"}</span>
              <ChevronDown size={15} />
            </button>
          ) : <Link to="/login" state={{ from: location }}>Log in</Link>}
          <Link className="button button-primary button-small" to={user ? "/create" : "/login"}>
            <Plus size={16} /> Post an item
          </Link>
        </nav>
      </header>

      <div className="workspace">
        <aside className={`sidebar ${drawerOpen ? "sidebar-open" : ""}`}>
          <div className="sidebar-mobile-head">
            <Logo />
            <button className="icon-button" type="button" aria-label="Close navigation" onClick={() => setDrawerOpen(false)}><X size={20} /></button>
          </div>
          <div className="sidebar-main">
            <p className="eyebrow sidebar-label">MENU</p>
            <nav className="side-nav" aria-label="Sidebar navigation">
              {navigation.filter((item) => (!item.auth || user) && (!item.roles || item.roles.includes(user?.role))).map(({ label, to, icon: Icon, end }) => (
                <NavLink
                  key={label}
                  to={to}
                  end={end}
                  className={({ isActive }) => `side-link ${isActive && (label !== "Categories" || location.search.includes("category")) ? "side-link-active" : ""}`}
                  onClick={() => setDrawerOpen(false)}
                >
                  <Icon size={18} strokeWidth={1.8} /><span>{label}</span>
                </NavLink>
              ))}
            </nav>

            <div className="campus-block">
              <p className="eyebrow">YOUR CAMPUS</p>
              <button type="button" className="campus-select">
                <span className="campus-dot" /> MUIT - Almaty <ChevronDown size={15} />
              </button>
            </div>
          </div>

          <div className="sidebar-bottom">
            <div className="sidebar-promo">
              <div className="promo-icon"><span>↗</span></div>
              <strong>Give things a<br />second life.</strong>
              <p>Share what you no longer need with your campus.</p>
              <Link to={user ? "/create" : "/register"} onClick={() => setDrawerOpen(false)}>Learn how it works <span>→</span></Link>
            </div>
            {user && <button className="side-signout" type="button" onClick={handleSignOut}>Sign out</button>}
            <p className="sidebar-footnote">Made for students, with care. <span>© 2025 CampusLoop</span></p>
          </div>
        </aside>
        {drawerOpen && <button className="drawer-scrim" aria-label="Close navigation" onClick={() => setDrawerOpen(false)} />}
        <main className="main-content"><Outlet /></main>
      </div>
    </div>
  );
}
