import { createContext, useContext, useEffect, useMemo, useState } from "react";
import { apiRequest } from "../api";

const AuthContext = createContext(null);
const SESSION_STORAGE_KEY = "campusloop.session";

function loadSession() {
  const stored = sessionStorage.getItem(SESSION_STORAGE_KEY);
  if (!stored) return null;

  try {
    const session = JSON.parse(stored);
    if (
      typeof session.token !== "string"
      || !session.user
      || typeof session.expiresAt !== "string"
      || !Number.isFinite(Date.parse(session.expiresAt))
      || Date.parse(session.expiresAt) <= Date.now()
    ) {
      sessionStorage.removeItem(SESSION_STORAGE_KEY);
      return null;
    }
    return session;
  } catch {
    sessionStorage.removeItem(SESSION_STORAGE_KEY);
    return null;
  }
}

export function AuthProvider({ children }) {
  const [session, setSession] = useState(loadSession);
  const [authError, setAuthError] = useState("");

  useEffect(() => {
    function handleUnauthorized() {
      signOut();
    }
    window.addEventListener("campusloop:unauthorized", handleUnauthorized);
    return () => window.removeEventListener("campusloop:unauthorized", handleUnauthorized);
  }, []);

  useEffect(() => {
    if (session) {
      sessionStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(session));
    } else {
      sessionStorage.removeItem(SESSION_STORAGE_KEY);
    }
  }, [session]);

  useEffect(() => {
    if (!session) return undefined;
    const millisecondsUntilExpiry = Date.parse(session.expiresAt) - Date.now();
    if (millisecondsUntilExpiry <= 0) {
      setSession(null);
      return undefined;
    }

    const timeout = window.setTimeout(() => setSession(null), millisecondsUntilExpiry);
    return () => window.clearTimeout(timeout);
  }, [session]);

  async function authenticate(path, values) {
    setAuthError("");
    try {
      const result = await apiRequest(`/api/auth/${path}`, {
        method: "POST",
        body: JSON.stringify(values),
      });
      setSession({ token: result.accessToken, user: result.user, expiresAt: result.expiresAt });
      return result;
    } catch (error) {
      setAuthError(error.message);
      throw error;
    }
  }

  async function updateProfile(values) {
    const updated = await apiRequest("/api/users/me", {
      method: "PATCH",
      token: session?.token,
      body: JSON.stringify(values),
    });
    setSession((current) => ({ ...current, user: updated }));
    return updated;
  }

  function syncProfile(updated) {
    setSession((current) => current ? { ...current, user: updated } : current);
  }

  function signOut() {
    setSession(null);
    setAuthError("");
  }

  const value = useMemo(
    () => ({
      session,
      user: session?.user ?? null,
      token: session?.token ?? null,
      authError,
      register: (values) => authenticate("register", values),
      login: (values) => authenticate("login", values),
      updateProfile,
      syncProfile,
      signOut,
      clearAuthError: () => setAuthError(""),
    }),
    [session, authError],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error("useAuth must be used within AuthProvider");
  return context;
}
