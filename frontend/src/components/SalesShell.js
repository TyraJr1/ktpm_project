import { routeForRole } from '../auth/authStore.js';
import { logout } from '../api/client.js';
import { navigate } from '../utils/router.js';
import { salesIcon, salesIcons } from '../utils/salesUi.js';
import { displayName, displayRole, initialsFor } from '../utils/userDisplay.js';

const menuItems = [
  { label: 'Tổng quan', icon: 'home', path: '/sales/dashboard' },
  { label: 'Bán hàng tại quầy', icon: 'cart', path: '/sales/orders' },
  { label: 'Tra cứu hóa đơn', icon: 'receipt', path: '/sales/order-history' },
  { label: 'Đối soát giao dịch', icon: 'reconcile', path: '/sales/reconciliation' },
  { label: 'Khách hàng', icon: 'users', path: '/sales/customers' },
  { label: 'Đổi mật khẩu', icon: 'lock', path: '/change-password' },
];

export function renderSalesShell(root, auth, contentHtml, options = {}) {
  const {
    active = 'Tổng quan',
    title = null,
    titleIcon = null,
    headerActions = '',
  } = options;

  const activeItem = menuItems.find((item) => item.label === active);
  const resolvedTitle = title || active;
  const resolvedIcon = titleIcon || activeItem?.icon || 'home';

  root.innerHTML = `
    <div class="sales-layout">
      <aside class="sales-sidebar">
        <div class="sales-sidebar__header">
          <a class="sales-brand" href="${routeForRole(auth.role, auth.mustChangePassword)}" data-link>
            <span class="sales-brand__icon">${salesIcon('store')}</span>
            <span class="sales-brand__text">
              <strong>Văn Phòng Phẩm</strong>
              <small>Hệ thống bán hàng</small>
            </span>
          </a>
          <button
            class="sales-sidebar__toggle"
            id="sidebar-menu-toggle"
            type="button"
            aria-expanded="false"
            aria-label="Mở menu điều hướng"
          >
            <svg class="sales-sidebar__toggle-open" aria-hidden="true" viewBox="0 0 24 24">
              <path d="M4 7h16M4 12h16M4 17h16" />
            </svg>
            <svg class="sales-sidebar__toggle-close" aria-hidden="true" viewBox="0 0 24 24">
              <path d="M6 6l12 12M18 6L6 18" />
            </svg>
            <span>Menu</span>
          </button>
        </div>

        <nav class="sales-nav" aria-label="Điều hướng bán hàng">
          ${menuItems.map((item) => `
            <a class="sales-nav__item ${active === item.label ? 'is-active' : ''}" href="${item.path}" data-link>
              ${salesIcon(item.icon)}
              <span>${item.label}</span>
            </a>`).join('')}
        </nav>

        <div class="sales-sidebar__art" aria-hidden="true">
          <svg viewBox="0 0 80 68">
            ${salesIcons.stationery}
          </svg>
        </div>

        <div class="sales-sidebar__footer">
          <button class="sales-nav__item sales-nav__item--logout" id="sidebar-logout" type="button">
            ${salesIcon('logout')}
            <span>Đăng xuất</span>
          </button>
        </div>
      </aside>

      <section class="sales-main">
        <header class="sales-topbar">
          <div class="sales-topbar__left">
            <span class="sales-topbar__icon">${salesIcon(resolvedIcon)}</span>
            <h1 class="sales-topbar__title">${resolvedTitle}</h1>
          </div>
          <div class="sales-topbar__right">
            ${headerActions ? `<div class="sales-topbar__actions">${headerActions}</div>` : ''}
            <span class="sales-topbar__divider" aria-hidden="true"></span>
            <div class="sales-user">
              <span class="sales-user__avatar" id="user-avatar" aria-hidden="true"></span>
              <span class="sales-user__meta">
                <strong id="current-user-name"></strong>
                <small id="current-user-role"></small>
              </span>
            </div>
            <button class="sales-btn sales-btn--outline sales-btn--sm" id="header-logout" type="button">Đăng xuất</button>
          </div>
        </header>
        <main class="sales-content">${contentHtml}</main>
      </section>
    </div>`;

  root.querySelector('#current-user-name').textContent = displayName(auth);
  root.querySelector('#current-user-role').textContent = displayRole(auth.role);
  root.querySelector('#user-avatar').textContent = initialsFor(auth);

  const handleLogout = async (button) => {
    button.disabled = true;
    button.textContent = 'Đang đăng xuất…';
    const result = await logout();
    if (result?.warning) {
      sessionStorage.setItem('ktpm.flash.notice', result.warning);
    }
    navigate('/login', { replace: true });
  };

  root.querySelector('#header-logout').addEventListener('click', (event) => handleLogout(event.currentTarget));
  root.querySelector('#sidebar-logout').addEventListener('click', (event) => handleLogout(event.currentTarget));

  const sidebar = root.querySelector('.sales-sidebar');
  const menuToggle = root.querySelector('#sidebar-menu-toggle');
  if (sidebar && menuToggle) {
    const setMenuOpen = (open) => {
      sidebar.classList.toggle('is-open', open);
      menuToggle.setAttribute('aria-expanded', String(open));
      menuToggle.setAttribute('aria-label', open ? 'Đóng menu điều hướng' : 'Mở menu điều hướng');
    };
    menuToggle.addEventListener('click', () => {
      setMenuOpen(!sidebar.classList.contains('is-open'));
    });
    sidebar.querySelectorAll('.sales-nav .sales-nav__item').forEach((item) => {
      item.addEventListener('click', () => setMenuOpen(false));
    });
  }
}
