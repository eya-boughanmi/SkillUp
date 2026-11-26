import { api, setSession } from "./api";

export async function loginUser(credentials) {
  const user = await api.post("/api/auth/login", credentials);
  // On stocke le jeton et le profil, jamais le mot de passe
  setSession(user);
  return user;
}

export function registerCandidate(candidateData) {
  return api.post("/api/auth/register/candidate", candidateData);
}

export function registerRecruiter(recruiterData, document) {
  const formData = new FormData();
  Object.entries(recruiterData).forEach(([key, value]) => formData.append(key, value));
  formData.append("document", document);
  return api.upload("/api/auth/register/recruiter", formData);
}

export function logoutUser() {
  setSession(null);
}

export function homeFor(role) {
  if (role === "CANDIDATE") return "/candidate/dashboard";
  if (role === "RECRUITER") return "/recruiter/dashboard";
  if (role === "ADMIN") return "/admin/dashboard";
  return "/";
}
