import { getAuth, routeForRole } from './authStore.js';
import { navigate } from '../utils/router.js';

export function requireAuth(requiredRole = null, options = {}) {
  const { allowMustChangePassword = false } = options;
  const auth = getAuth();
  if (!auth) {
    navigate('/login', { replace: true });
    return { allowed: false, auth: null, reason: 'unauthenticated' };
  }

  if (auth.mustChangePassword && !allowMustChangePassword) {
    navigate('/change-password', { replace: true });
    return { allowed: false, auth, reason: 'must_change_password' };
  }

  if (requiredRole && auth.role !== requiredRole) {
    return { allowed: false, auth, reason: 'forbidden' };
  }

  return { allowed: true, auth, reason: null };
}

export function redirectAuthenticatedUser() {
  const auth = getAuth();
  if (!auth) return false;
  navigate(routeForRole(auth.role, auth.mustChangePassword), { replace: true });
  return true;
}
