// Règles de validation partagées par les formulaires.
// Elles reproduisent exactement backend/.../validation/Validators.java :
// le serveur revalide toujours, le frontend aide seulement l'utilisateur.

const EMAIL = /^[a-z0-9](?:[a-z0-9._%+-]{0,62}[a-z0-9_%+-])?@[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)*\.[a-z]{2,24}$/;
const PERSON_NAME = /^[\p{L}][\p{L}\p{M} '’.-]*[\p{L}.]$/u;
const URL = /^https?:\/\/[^\s/$.?#][^\s]*\.[^\s]{2,}$/i;

export const PHONE_HINT = "Tunisian format: +216 followed by 8 digits (e.g. +216 22 333 444).";
export const PASSWORD_HINT = "8–72 characters with an uppercase letter, a lowercase letter, a digit and a special character.";

/** Retire espaces, points, tirets et parenthèses ; 00216 devient +216. */
export function normalizePhone(value = "") {
  let v = String(value).trim().replace(/[\s.\-()]/g, "");
  if (v.startsWith("00216")) v = "+" + v.slice(2);
  return v;
}

export function isTunisianPhone(value) {
  return /^\+216\d{8}$/.test(normalizePhone(value));
}

/** Pré-remplissage des anciens numéros saisis sans indicatif (8 chiffres). */
export function withTunisianPrefix(value = "") {
  const v = normalizePhone(value);
  return /^\d{8}$/.test(v) ? `+216${v}` : value || "";
}

export function phoneError(value) {
  if (!value || !value.trim()) return "Phone number is required.";
  if (!/^[+\d\s.\-()]+$/.test(value)) return "Use digits only. " + PHONE_HINT;
  return isTunisianPhone(value) ? "" : PHONE_HINT;
}

export function emailError(value) {
  const v = (value || "").trim().toLowerCase();
  if (!v) return "Email address is required.";
  if (v.length > 254 || v.includes("..") || !EMAIL.test(v)) return "Please enter a valid email address.";
  return "";
}

export function passwordIssues(password = "", email = "") {
  const issues = [];
  const bytes = new TextEncoder().encode(password).length;
  if (password.length < 8) issues.push("at least 8 characters");
  if (bytes > 72) issues.push("72 characters maximum");
  if (!/\p{Lu}/u.test(password)) issues.push("an uppercase letter");
  if (!/\p{Ll}/u.test(password)) issues.push("a lowercase letter");
  if (!/\p{N}/u.test(password)) issues.push("a digit");
  if (!/[^\p{L}\p{N}\s]/u.test(password)) issues.push("a special character");
  if (password && password !== password.trim()) issues.push("no leading or trailing space");
  const local = (email || "").split("@")[0]?.toLowerCase();
  if (local && local.length >= 4 && password.toLowerCase().includes(local)) issues.push("not containing your email");
  return issues;
}

export function passwordError(password, email) {
  if (!password) return "Password is required.";
  const issues = passwordIssues(password, email);
  return issues.length ? `Password needs ${issues.join(", ")}.` : "";
}

export function nameError(value) {
  const v = (value || "").trim().replace(/\s+/g, " ");
  if (!v) return "Full name is required.";
  if (v.length < 2 || v.length > 200 || !PERSON_NAME.test(v)) return "Use letters, spaces, apostrophes or hyphens only.";
  return "";
}

export function urlError(value, { required = false, label = "URL" } = {}) {
  const v = (value || "").trim();
  if (!v) return required ? `${label} is required.` : "";
  return v.length <= 255 && URL.test(v) ? "" : `${label} must start with http:// or https:// (e.g. https://example.com).`;
}

export function linkedinError(value) {
  const base = urlError(value, { label: "LinkedIn URL" });
  if (base || !value?.trim()) return base;
  return /^https?:\/\/([a-z]{2,3}\.)?linkedin\.com\/.+/i.test(value.trim()) ? "" : "The link must point to linkedin.com.";
}

/** Clavier : n'autorise que + chiffres espaces pendant la saisie d'un téléphone. */
export function sanitizePhoneInput(value) {
  return value.replace(/[^\d+\s]/g, "").slice(0, 17);
}
