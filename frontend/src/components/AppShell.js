import { renderBaseShell } from './ShellBase.js';

const menuItems = [
  { label: 'Tổng quan', icon: 'dashboard', path: '/admin/dashboard' },
  { label: 'Danh mục', icon: 'folder', path: '/admin/categories' },
  { label: 'Sản phẩm', icon: 'box', path: '/admin/products' },
  { label: 'Nhà cung cấp', icon: 'truck', path: '/admin/suppliers' },
  { label: 'Tồn kho', icon: 'inventory', path: '/admin/inventory' },
  { label: 'Hóa đơn', icon: 'receipt', path: '/admin/invoices' },
  { label: 'Tài khoản', icon: 'users', path: '/admin/accounts' },
  { label: 'Báo cáo', icon: 'chart', path: '/admin/reports' },
  { label: 'Đổi mật khẩu', icon: 'lock', path: '/change-password' },
];

const icons = {
  dashboard: '<path d="M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h7v7h-7z"/>',
  folder: '<path d="M3 6.5h7l2 2h9v10.5H3z"/>',
  box: '<path d="m4 7 8-4 8 4-8 4zM4 7v10l8 4 8-4V7M12 11v10"/>',
  truck: '<path d="M3 5h11v11H3zM14 9h4l3 4v3h-7zM7 19a2 2 0 1 0 0-4 2 2 0 0 0 0 4ZM18 19a2 2 0 1 0 0-4 2 2 0 0 0 0 4Z"/>',
  inventory: '<path d="M4 4h16v5H4zM5 9v11h14V9M9 13h6"/>',
  users: '<path d="M16 20v-2a4 4 0 0 0-4-4H7a4 4 0 0 0-4 4v2M9.5 10a4 4 0 1 0 0-8 4 4 0 0 0 0 8ZM17 11a4 4 0 0 1 4 4v2"/>',
  chart: '<path d="M4 20V10M10 20V4M16 20v-7M22 20H2"/>',
  receipt: '<path d="M6 3h12v18l-3-2-3 2-3-2-3 2zM9 8h6M9 12h6M9 16h4"/>',
  lock: '<path d="M7 11V7a5 5 0 0 1 10 0v4M5 11h14v10H5z"/>',
};

export function renderShell(root, auth, contentHtml, options = {}) {
  const { active = 'Tổng quan', eyebrow = 'Quản Lý Hệ Thống' } = options;
  renderBaseShell(root, auth, contentHtml, {
    active,
    eyebrow,
    subtitle: 'Quản lý cửa hàng',
    navAriaLabel: 'Điều hướng quản trị',
    menuItems,
    icons,
  });
}
