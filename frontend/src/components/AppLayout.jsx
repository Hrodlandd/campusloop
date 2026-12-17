import { useEffect, useRef, useState } from "react";
import { Link, NavLink, Outlet, useLocation, useNavigate } from "react-router-dom";
import {
  ChevronDown, Compass, LayoutDashboard, Menu, Plus, Search, ShieldCheck, UserRound, X,
} from "lucide-react";
import { useAuth } from "../auth/AuthContext";
import { resolveMediaUrl } from "../api";
import Logo from "./Logo";

const navigation = [
  { label: "Explore", to: "/", icon: Compass, end: true },
  { label: "Categories", to: "/categories", icon: Search, end: true },
  { label: "Create listing", to: "/create", icon: Plus, auth: true },
  { label: "My dashboard", to: "/dashboard", icon: LayoutDashboard, auth: true },
  { label: "Admin dashboard", to: "/admin", icon: ShieldCheck, roles: ["ADMIN"] },
];

export default function AppLayout() {
  const { user, signOut } = useAuth();
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [profileOpen, setProfileOpen] = useState(false);
  const location = useLocation();
  const navigate = useNavigate();
  const profileMenu = useRef(null);

  useEffect(() => {
    function dismiss(event) {
      if (!profileMenu.current?.contains(event.target)) setProfileOpen(false);
    }
    document.addEventListener("pointerdown", dismiss);
    return () => document.removeEventListener("pointerdown", dismiss);
  }, []);

  function handleSignOut() {
    signOut();
    setProfileOpen(false);
    navigate("/", { replace: true });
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
            <div className="profile-menu-wrap" ref={profileMenu}>
              <button type="button" className="user-menu" aria-expanded={profileOpen} aria-haspopup="menu" onClick={() => setProfileOpen((open) => !open)}>
                {user.profileImageUrl ? <img className="avatar avatar-small" src={resolveMediaUrl(user.profileImageUrl)} alt="" /> : <span className="avatar avatar-small">{user.fullName?.charAt(0) ?? "C"}</span>}
                <span>{user.fullName?.split(" ")[0] ?? "Account"}</span>
                <ChevronDown size={15} />
              </button>
              {profileOpen && <div className="profile-dropdown" role="menu">
                <Link role="menuitem" to={user.role === "ADMIN" ? "/admin" : "/profile"} onClick={() => setProfileOpen(false)}><UserRound size={16} /> View profile</Link>
                {user.role !== "ADMIN" && <Link role="menuitem" to="/profile" onClick={() => setProfileOpen(false)}>Edit profile</Link>}
                <button role="menuitem" type="button" onClick={handleSignOut}>Log out</button>
              </div>}
            </div>
          ) : <Link to="/login" state={{ from: location }}>Log in</Link>}
          {user?.role !== "ADMIN" && <Link className="button button-primary button-small" to={user ? "/create" : "/login"}>
            <Plus size={16} /> Post an item
          </Link>}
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
              {navigation.filter((item) => (!item.auth || (user && user.role !== "ADMIN")) && (!item.roles || item.roles.includes(user?.role))).map(({ label, to, icon: Icon, end }) => (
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
                <span className="campus-dot" /> IITU - Almaty <ChevronDown size={15} />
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
            <p className="sidebar-footnote"><span>© 2025 CampusLoop</span></p>
          </div>
        </aside>
        {drawerOpen && <button className="drawer-scrim" aria-label="Close navigation" onClick={() => setDrawerOpen(false)} />}
        <main className="main-content"><Outlet /></main>
      </div>
    </div>
  );
}
