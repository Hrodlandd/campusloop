const API_BASE = import.meta.env.VITE_API_URL ?? "";

export function resolveMediaUrl(url) {
  if (!url || !(url.startsWith("/uploads/") || url.startsWith("/api/"))) return url;
  return API_BASE ? new URL(url, API_BASE).toString() : url;
}

export async function apiRequest(path, { token, ...options } = {}) {
  const headers = new Headers(options.headers);
  if (options.body && !(options.body instanceof FormData)) {
    headers.set("Content-Type", "application/json");
  }
  if (token) headers.set("Authorization", `Bearer ${token}`);

  let response;
  try {
    response = await fetch(`${API_BASE}${path}`, { ...options, headers });
  } catch {
    throw new Error("Can't reach CampusLoop right now. Check your connection and try again.");
  }

  if (!response.ok) {
    if (response.status === 401 && token) {
      window.dispatchEvent(new Event("campusloop:unauthorized"));
    }
    let message = `Request failed (${response.status})`;
    try {
      const problem = await response.json();
      message = problem.detail ?? problem.message ?? message;
      if (problem.errors) {
        message = Object.values(problem.errors).join(". ");
      }
    } catch {
      // Use the HTTP status when the server does not return a problem document.
    }
    throw new Error(message);
  }

  if (response.status === 204) return null;
  return response.json();
}

export function queryString(params) {
  const search = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== null && value !== "") search.set(key, value);
  }
  const result = search.toString();
  return result ? `?${result}` : "";
}
