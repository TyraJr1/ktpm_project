const roleLabels = {
  MANAGER: 'Quản lý',
  SALES: 'Nhân viên bán hàng',
  WAREHOUSE: 'Nhân viên kho',
};

export function displayRole(role) {
  return roleLabels[role] || 'Người dùng';
}

export function displayName(auth) {
  return auth?.fullName || displayRole(auth?.role);
}

export function initialsFor(auth) {
  const text = displayName(auth) || displayRole(auth?.role);
  return text.split(' ').filter(Boolean).slice(-2).map((part) => part.charAt(0)).join('').toUpperCase() || 'VP';
}
