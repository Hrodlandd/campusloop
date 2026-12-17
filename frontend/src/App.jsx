import { Navigate, Route, Routes, useLocation } from "react-router-dom";
import { useAuth } from "./auth/AuthContext";
import AppLayout from "./components/AppLayout";
import AuthPage from "./pages/AuthPage";
import CreateListingPage from "./pages/CreateListingPage";
import DashboardPage from "./pages/DashboardPage";
import ExplorePage from "./pages/ExplorePage";
import ListingDetailPage from "./pages/ListingDetailPage";
import ChatPage from "./pages/ChatPage";
import CategoriesPage from "./pages/CategoriesPage";
import CategoryDetailPage from "./pages/CategoryDetailPage";
import ProfilePage from "./pages/ProfilePage";
import AdminLayout from "./components/AdminLayout";
import AdminDashboardPage from "./pages/AdminDashboardPage";
import AdminListingDetailPage from "./pages/AdminListingDetailPage";
import FollowedPage from "./pages/FollowedPage";

function ProtectedRoute({ children, roles }) {
  const { user } = useAuth();
  const location = useLocation();
  if (!user) return <Navigate to="/login" replace state={{ from: location }} />;
  if (roles && !roles.includes(user.role)) return <Navigate to="/" replace />;
  return children;
}

function MarketplaceRoute({ children }) {
  const { user } = useAuth();
  return user?.role === "ADMIN" ? <Navigate to="/admin" replace /> : children;
}

function NotFound() {
  return <div className="page-wrap detail-not-found"><h1>Page not found</h1><a className="button button-primary" href="/">Back to explore</a></div>;
}

export default function App() {
  return (
    <Routes>
      <Route element={<AppLayout />}>
        <Route index element={<MarketplaceRoute><ExplorePage /></MarketplaceRoute>} />
        <Route path="categories" element={<MarketplaceRoute><CategoriesPage /></MarketplaceRoute>} />
        <Route path="categories/:category" element={<MarketplaceRoute><CategoryDetailPage /></MarketplaceRoute>} />
        <Route path="listings/:id" element={<MarketplaceRoute><ListingDetailPage /></MarketplaceRoute>} />
        <Route path="listings/:id/edit" element={<ProtectedRoute roles={["USER", "MODERATOR"]}><CreateListingPage edit /></ProtectedRoute>} />
        <Route path="chat/:requestId" element={<ProtectedRoute roles={["USER", "MODERATOR"]}><ChatPage /></ProtectedRoute>} />
        <Route path="create" element={<ProtectedRoute roles={["USER", "MODERATOR"]}><CreateListingPage /></ProtectedRoute>} />
        <Route path="dashboard" element={<ProtectedRoute roles={["USER", "MODERATOR"]}><DashboardPage /></ProtectedRoute>} />
        <Route path="followed" element={<ProtectedRoute roles={["USER", "MODERATOR"]}><FollowedPage /></ProtectedRoute>} />
        <Route path="profile" element={<ProtectedRoute roles={["USER", "MODERATOR"]}><ProfilePage /></ProtectedRoute>} />
        <Route path="*" element={<NotFound />} />
      </Route>
      <Route path="/login" element={<AuthPage mode="login" />} />
      <Route path="/register" element={<AuthPage mode="register" />} />
      <Route path="/admin" element={<ProtectedRoute roles={["ADMIN"]}><AdminLayout /></ProtectedRoute>}>
        <Route index element={<AdminDashboardPage />} />
        <Route path="listings/:id" element={<AdminListingDetailPage />} />
      </Route>
    </Routes>
  );
}
