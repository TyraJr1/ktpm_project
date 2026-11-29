const STORAGE_KEY = 'ktpm.auth.v2';
const SUPPORTED_ROLES = new Set(['MANAGER', 'SALES', 'WAREHOUSE']);

function isValidAuthState(value) {
  return Boolean(
    value
      && typeof value.accessToken === 'string'
      && value.accessToken.length > 0
      && value.tokenType === 'Bearer'
      && typeof value.username === 'string'
      && typeof value.fullName === 'string'
      && SUPPORTED_ROLES.has(value.role),
  );
}

export function getAuth() {
  try {
    const value = JSON.parse(localStorage.getItem(STORAGE_KEY));
    if (isValidAuthState(value)) {
      if (value.expiresAt) {
        const expMs = Date.parse(value.expiresAt);
        if (!Number.isNaN(expMs) && expMs <= Date.now()) {
          clearAuth();
          return null;
        }
      }
      return value;
    }
  } catch {
    // Invalid local state is treated as signed out.
  }
  clearAuth();
  return null;
}

export function saveAuth(loginResponse) {
  const authState = {
    accessToken: loginResponse.accessToken,
    tokenType: loginResponse.tokenType,
    sessionId: loginResponse.sessionId || null,
    expiresAt: loginResponse.expiresAt || null,
    userId: loginResponse.userId,
    username: loginResponse.username,
    fullName: loginResponse.fullName,
    role: loginResponse.role,
    mustChangePassword: Boolean(loginResponse.mustChangePassword),
  };

  if (!isValidAuthState(authState)) {
    throw new Error('Phản hồi đăng nhập không đúng contract.');
  }

  localStorage.setItem(STORAGE_KEY, JSON.stringify(authState));
  return authState;
}

export function markMustChangePassword(flag) {
  const auth = getAuth();
  if (!auth) return null;
  const updated = { ...auth, mustChangePassword: Boolean(flag) };
  localStorage.setItem(STORAGE_KEY, JSON.stringify(updated));
  return updated;
}

export function clearAuth() {
  localStorage.removeItem(STORAGE_KEY);
  localStorage.removeItem('ktpm.auth.v1');
}

export function routeForRole(role, mustChangePassword = false) {
  if (mustChangePassword) return '/change-password';
  if (role === 'MANAGER') return '/admin/dashboard';
  if (role === 'SALES') return '/sales/dashboard';
  if (role === 'WAREHOUSE') return '/warehouse/dashboard';
  return '/login';
}
