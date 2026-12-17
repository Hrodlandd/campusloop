import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from "react";
import { apiRequest } from "../api";
import { useAuth } from "../auth/AuthContext";

const FollowedContext = createContext(null);

export function FollowedProvider({ children }) {
  const { token } = useAuth();
  const [listings, setListings] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const requestId = useRef(0);

  const refreshFollowed = useCallback(async () => {
    if (!token) {
      requestId.current += 1;
      setListings([]);
      setLoading(false);
      setError("");
      return;
    }

    const currentRequest = ++requestId.current;
    setLoading(true);
    setError("");
    try {
      const result = await apiRequest("/api/users/me/followed", { token });
      if (currentRequest === requestId.current) setListings(result);
    } catch (cause) {
      if (currentRequest === requestId.current) setError(cause.message);
    } finally {
      if (currentRequest === requestId.current) setLoading(false);
    }
  }, [token]);

  useEffect(() => {
    if (!token) {
      requestId.current += 1;
      setListings([]);
      setLoading(false);
      setError("");
      return;
    }
    refreshFollowed();
  }, [refreshFollowed, token]);

  const toggleFollow = useCallback(async (listing) => {
    const alreadyFollowed = listings.some((item) => item.id === listing.id);
    if (alreadyFollowed) {
      await apiRequest(`/api/users/me/followed/${listing.id}`, { method: "DELETE", token });
      setListings((current) => current.filter((item) => item.id !== listing.id));
      return false;
    }

    const savedListing = await apiRequest(`/api/users/me/followed/${listing.id}`, {
      method: "POST",
      token,
    });
    setListings((current) => [
      savedListing,
      ...current.filter((item) => item.id !== listing.id),
    ]);
    return true;
  }, [listings, token]);

  const value = useMemo(() => ({
    listings,
    followedIds: new Set(listings.map((listing) => listing.id)),
    loading,
    error,
    refreshFollowed,
    toggleFollow,
  }), [error, listings, loading, refreshFollowed, toggleFollow]);

  return <FollowedContext.Provider value={value}>{children}</FollowedContext.Provider>;
}

export function useFollowed() {
  const context = useContext(FollowedContext);
  if (!context) throw new Error("useFollowed must be used within FollowedProvider");
  return context;
}
