import { renderBaseShell } from './ShellBase.js';

const menuItems = [
  { label: 'Tổng quan', icon: 'dashboard', path: '/sales/dashboard' },
  { label: 'Bán hàng POS', icon: 'cart', path: '/sales/orders' },
  { label: 'Đối soát giao dịch', icon: 'shield', path: '/sales/reconciliation' },
  { label: 'Lịch sử hóa đơn', icon: 'receipt', path: '/sales/order-history' },
  { label: 'Khách hàng', icon: 'users', path: '/sales/customers' },
  { label: 'Đổi mật khẩu', icon: 'lock', path: '/change-password' },
];

const icons = {
  dashboard: '<path d="M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h7v7h-7z"/>',
  cart: '<path d="M6 6h15l-1.5 9h-12zM9 21a1 1 0 1 0 0-2 1 1 0 0 0 0 2ZM18 21a1 1 0 1 0 0-2 1 1 0 0 0 0 2ZM3 3h3l1 3"/>',
  shield: '<path d="M12 3l8 4v5c0 5-3.5 8.5-8 9-4.5-.5-8-4-8-9V7l8-4zM9 12l2 2 4-4"/>',
  receipt: '<path d="M6 3h12v18l-3-2-3 2-3-2-3 2zM9 8h6M9 12h6M9 16h4"/>',
  users: '<path d="M16 20v-2a4 4 0 0 0-4-4H7a4 4 0 0 0-4 4v2M9.5 10a4 4 0 1 0 0-8 4 4 0 0 0 0 8ZM17 11a4 4 0 0 1 4 4v2"/>',
  lock: '<path d="M7 11V7a5 5 0 0 1 10 0v4M5 11h14v10H5z"/>',
};

export function renderSalesShell(root, auth, contentHtml, options = {}) {
  const { active = 'Tổng quan', eyebrow = 'Nhân Viên Bán Hàng' } = options;
  renderBaseShell(root, auth, contentHtml, {
    active,
    eyebrow,
    subtitle: 'Bán hàng tại quầy',
    navAriaLabel: 'Điều hướng bán hàng',
    menuItems,
    icons,
  });
}
