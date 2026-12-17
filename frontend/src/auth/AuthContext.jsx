import { createContext, useContext, useMemo, useState } from "react";
import { apiRequest } from "../api";

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [session, setSession] = useState(null);
  const [authError, setAuthError] = useState("");

  async function authenticate(path, values) {
    setAuthError("");
    try {
      const result = await apiRequest(`/api/auth/${path}`, {
        method: "POST",
        body: JSON.stringify(values),
      });
      setSession({ token: result.accessToken, user: result.user });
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
