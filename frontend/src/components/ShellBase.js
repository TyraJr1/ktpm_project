import { routeForRole } from '../auth/authStore.js';
import { logout } from '../api/client.js';
import { navigate } from '../utils/router.js';
import { displayName, displayRole, initialsFor } from '../utils/userDisplay.js';

export function renderBaseShell(root, auth, contentHtml, {
  active = 'Tổng quan',
  eyebrow = 'Văn Phòng Phẩm',
  subtitle = 'Hệ thống quản lý bán hàng',
  navAriaLabel = 'Điều hướng chính',
  menuItems = [],
  icons = {},
}) {
  const icon = (name) => `<svg aria-hidden="true" viewBox="0 0 24 24">${icons[name] || ''}</svg>`;

  root.innerHTML = `
    <div class="app-layout">
      <aside class="sidebar">
        <div class="sidebar__header">
          <a class="brand brand--sidebar" href="${routeForRole(auth.role, auth.mustChangePassword)}" data-link>
            <span class="brand__mark">VP</span>
            <span><strong>Văn Phòng Phẩm</strong><small>${subtitle}</small></span>
          </a>
          <button
            class="sidebar__toggle"
            id="sidebar-menu-toggle"
            type="button"
            aria-expanded="false"
            aria-label="Mở menu điều hướng"
          >
            <svg class="sidebar__toggle-icon sidebar__toggle-icon--open" aria-hidden="true" viewBox="0 0 24 24">
              <path d="M4 7h16M4 12h16M4 17h16" />
            </svg>
            <svg class="sidebar__toggle-icon sidebar__toggle-icon--close" aria-hidden="true" viewBox="0 0 24 24">
              <path d="M6 6l12 12M18 6L6 18" />
            </svg>
            <span>Danh mục</span>
          </button>
        </div>
        <nav class="sidebar__nav" aria-label="${navAriaLabel}">
          ${menuItems.map((item) => `<a class="nav-item ${active === item.label ? 'is-active' : ''}" href="${item.path}" data-link>${icon(item.icon)}<span>${item.label}</span></a>`).join('')}
        </nav>
        <div class="sidebar__footer">
          <button class="nav-item nav-item--logout" id="sidebar-logout" type="button">
            <svg aria-hidden="true" viewBox="0 0 24 24"><path d="M10 17l5-5-5-5M15 12H3M14 3h7v18h-7"/></svg>
            <span>Đăng xuất</span>
          </button>
        </div>
      </aside>
      <section class="workspace">
        <header class="topbar">
          <div><p class="eyebrow">${eyebrow}</p><h1>${active}</h1></div>
          <div class="topbar__user">
            <span class="user-avatar" id="user-avatar" aria-hidden="true"></span>
            <span class="user-copy"><strong id="current-user-name"></strong><small id="current-user-role"></small></span>
            <button class="button button--ghost" id="header-logout" type="button">Đăng xuất</button>
          </div>
        </header>
        <main class="workspace__content">${contentHtml}</main>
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

  const sidebar = root.querySelector('.sidebar');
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
    sidebar.querySelectorAll('.sidebar__nav .nav-item').forEach((item) => {
      item.addEventListener('click', () => setMenuOpen(false));
    });
  }
}
