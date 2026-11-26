import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import { api, getSession, setSession } from "../services/api";
import { loginUser, logoutUser } from "../services/authService";

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => getSession());
  const [expired, setExpired] = useState(false);

  useEffect(() => {
    const onExpired = () => {
      setUser(null);
      setExpired(true);
    };
    window.addEventListener("skillup:session-expired", onExpired);
    return () => window.removeEventListener("skillup:session-expired", onExpired);
  }, []);

  // Vérifie le jeton au chargement (compte désactivé, jeton expiré...)
  useEffect(() => {
    if (!getSession()?.token) return;
    api.get("/api/auth/me")
      .then((me) => {
        // /me ne renvoie pas de jeton : on conserve celui déjà stocké
        // eslint-disable-next-line no-unused-vars
        const { token, expiresIn, message, ...profile } = me;
        const current = getSession();
        if (!current?.token) return;
        const merged = { ...current, ...profile };
        setSession(merged);
        setUser(merged);
      })
      .catch(() => {});
  }, []);

  const login = useCallback(async (credentials) => {
    const u = await loginUser(credentials);
    setUser(u);
    setExpired(false);
    return u;
  }, []);

  const logout = useCallback(() => {
    logoutUser();
    setUser(null);
  }, []);

  const updateUser = useCallback((patch) => {
    const merged = { ...getSession(), ...patch };
    setSession(merged);
    setUser(merged);
  }, []);

  const value = useMemo(() => ({ user, login, logout, updateUser, expired }), [user, login, logout, updateUser, expired]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

// eslint-disable-next-line react-refresh/only-export-components
export function useAuth() {
  return useContext(AuthContext);
}
