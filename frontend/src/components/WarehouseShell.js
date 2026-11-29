import { renderBaseShell } from './ShellBase.js';

const menuItems = [
  { label: 'Tổng quan kho', icon: 'dashboard', path: '/warehouse/dashboard' },
  { label: 'Tồn kho & Xuất kho', icon: 'boxes', path: '/warehouse/inventory' },
  { label: 'Phiếu nhập hàng', icon: 'inbound', path: '/warehouse/receipts' },
  { label: 'Kiểm kê & Điều chỉnh', icon: 'audit', path: '/warehouse/audit' },
  { label: 'Lịch sử & Đối soát kho', icon: 'history', path: '/warehouse/transactions' },
  { label: 'Tra cứu nhà cung cấp', icon: 'truck', path: '/warehouse/suppliers' },
  { label: 'Đổi mật khẩu', icon: 'lock', path: '/change-password' },
];

const icons = {
  dashboard: '<path d="M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h7v7h-7z"/>',
  boxes: '<path d="M12 3l8 4.5v9L12 21l-8-4.5v-9L12 3zM12 12l8-4.5M12 12v9M12 12L4 7.5"/>',
  inbound: '<path d="M6 3h12v18l-3-2-3 2-3-2-3 2zM12 7v7M9 11l3 3 3-3"/>',
  audit: '<path d="M9 5H7a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2h-2M9 5a2 2 0 0 0 2 2h2a2 2 0 0 0 2-2M9 14l2 2 4-4"/>',
  history: '<path d="M3 12a9 9 0 1 0 3-6.7L3 8M3 3v5h5M12 7v5l3 3"/>',
  truck: '<path d="M1 3h15v13H1zM16 8h4l3 3v5h-7zM5.5 18.5a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5ZM18.5 18.5a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5Z"/>',
  lock: '<path d="M7 11V7a5 5 0 0 1 10 0v4M5 11h14v10H5z"/>',
};

export function renderWarehouseShell(root, auth, contentHtml, options = {}) {
  const { active = 'Tổng quan kho', eyebrow = 'Nhân Viên Kho' } = options;
  renderBaseShell(root, auth, contentHtml, {
    active,
    eyebrow,
    subtitle: 'Phân hệ quản lý kho hàng',
    navAriaLabel: 'Điều hướng kho hàng',
    menuItems,
    icons,
  });
}
