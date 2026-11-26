import { Navigate, Outlet, useLocation } from "react-router";
import { useAuth } from "../context/AuthContext";
import { homeFor } from "../services/authService";

/** Bloque l'accès si l'utilisateur n'est pas connecté ou n'a pas le bon rôle. */
function ProtectedRoute({ role }) {
  const { user } = useAuth();
  const location = useLocation();

  if (!user?.token) {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  }
  if (role && user.role !== role) {
    return <Navigate to={homeFor(user.role)} replace />;
  }
  return <Outlet />;
}

export default ProtectedRoute;
