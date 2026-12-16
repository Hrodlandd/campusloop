import { Navigate, Route, Routes, useLocation } from "react-router-dom";
import { useAuth } from "./auth/AuthContext";
import AppLayout from "./components/AppLayout";
import AuthPage from "./pages/AuthPage";
import CreateListingPage from "./pages/CreateListingPage";
import DashboardPage from "./pages/DashboardPage";
import ExplorePage from "./pages/ExplorePage";
import ListingDetailPage from "./pages/ListingDetailPage";
import ChatPage from "./pages/ChatPage";
import ModerationPage from "./pages/ModerationPage";

function ProtectedRoute({ children, roles }) {
  const { user } = useAuth();
  const location = useLocation();
  if (!user) return <Navigate to="/login" replace state={{ from: location }} />;
  if (roles && !roles.includes(user.role)) return <Navigate to="/" replace />;
  return children;
}

function NotFound() {
  return <div className="page-wrap detail-not-found"><span className="empty-dashboard-icon">✳</span><h1>Looks like a wrong turn.</h1><p>Let’s find your way back to the good stuff.</p><a className="button button-primary" href="/">Back to explore</a></div>;
}

export default function App() {
  return (
    <Routes>
      <Route element={<AppLayout />}>
        <Route index element={<ExplorePage />} />
        <Route path="listings/:id" element={<ListingDetailPage />} />
        <Route path="listings/:id/edit" element={<ProtectedRoute><CreateListingPage edit /></ProtectedRoute>} />
        <Route path="chat/:requestId" element={<ProtectedRoute><ChatPage /></ProtectedRoute>} />
        <Route path="create" element={<ProtectedRoute><CreateListingPage /></ProtectedRoute>} />
        <Route path="dashboard" element={<ProtectedRoute><DashboardPage /></ProtectedRoute>} />
        <Route path="moderation" element={<ProtectedRoute roles={["ADMIN", "MODERATOR"]}><ModerationPage /></ProtectedRoute>} />
        <Route path="*" element={<NotFound />} />
      </Route>
      <Route path="/login" element={<AuthPage mode="login" />} />
      <Route path="/register" element={<AuthPage mode="register" />} />
    </Routes>
  );
}
