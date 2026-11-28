// Client HTTP unique de SkillUp : URL de base, JWT, erreurs lisibles.
// VITE_API_URL est lu au moment du build. Le repli localhost n'existe qu'en développement.
export const API_BASE = (import.meta.env.VITE_API_URL || (import.meta.env.DEV ? "http://localhost:8081" : "")).replace(/\/$/, "");
if (!API_BASE) console.error("SkillUp: VITE_API_URL was not set at build time; API calls will fail.");

const STORAGE_KEY = "skillupUser";

export function getSession() {
  try {
    return JSON.parse(localStorage.getItem(STORAGE_KEY) || "null");
  } catch {
    return null;
  }
}

export function setSession(session) {
  if (session) localStorage.setItem(STORAGE_KEY, JSON.stringify(session));
  else localStorage.removeItem(STORAGE_KEY);
}

export class ApiError extends Error {
  constructor(message, status, fields, code) {
    super(message);
    this.status = status;
    this.fields = fields || {};
    this.code = code || null;
  }
}

async function request(method, path, { body, form, raw } = {}) {
  const headers = {};
  const session = getSession();
  if (session?.token) headers.Authorization = `Bearer ${session.token}`;
  let payload;
  if (form) {
    payload = form;
  } else if (body !== undefined) {
    headers["Content-Type"] = "application/json";
    payload = JSON.stringify(body);
  }

  let response;
  try {
    response = await fetch(`${API_BASE}${path}`, { method, headers, body: payload });
  } catch {
    throw new ApiError("Cannot reach the SkillUp server. Check that the backend is running.", 0);
  }

  if (response.status === 401 && session?.token && !path.startsWith("/api/auth/login")) {
    setSession(null);
    window.dispatchEvent(new Event("skillup:session-expired"));
  }

  if (raw) {
    if (!response.ok) {
      const data = await response.json().catch(() => ({}));
      throw new ApiError(data.error || "Download failed.", response.status);
    }
    return response.blob();
  }

  if (response.status === 204) return null;
  const data = await response.json().catch(() => ({}));
  if (!response.ok) {
    throw new ApiError(data.error || data.message || "Something went wrong. Please try again.", response.status, data.fields, data.code);
  }
  return data;
}

export const api = {
  get: (path) => request("GET", path),
  post: (path, body) => request("POST", path, { body }),
  put: (path, body) => request("PUT", path, { body }),
  del: (path) => request("DELETE", path),
  upload: (path, form) => request("POST", path, { form }),
  blob: (path) => request("GET", path, { raw: true }),
};

/** Ouvre un PDF protégé (JWT) dans un nouvel onglet. */
export async function openPdf(path) {
  const blob = await api.blob(path);
  const url = URL.createObjectURL(blob);
  window.open(url, "_blank", "noopener");
  setTimeout(() => URL.revokeObjectURL(url), 60_000);
}

/** Construit une query string en ignorant les valeurs vides. */
export function qs(params) {
  const s = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== "") s.append(k, v);
  });
  const str = s.toString();
  return str ? `?${str}` : "";
}
