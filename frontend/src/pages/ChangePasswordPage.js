import { changeOwnPassword, logout } from '../api/client.js';
import { clearAuth, routeForRole } from '../auth/authStore.js';
import { renderShell } from '../components/AppShell.js';
import { renderSalesShell } from '../components/SalesShell.js';
import { renderWarehouseShell } from '../components/WarehouseShell.js';
import { escapeHtml, newOperationId } from '../utils/format.js';
import { navigate } from '../utils/router.js';
import { displayRole } from '../utils/userDisplay.js';

function renderWithRoleShell(root, auth, html) {
  if (auth.role === 'MANAGER') {
    renderShell(root, auth, html, { active: 'Đổi mật khẩu', eyebrow: 'Tài Khoản Cá Nhân' });
  } else if (auth.role === 'SALES') {
    renderSalesShell(root, auth, html, { active: 'Đổi mật khẩu', eyebrow: 'Tài Khoản Cá Nhân' });
  } else {
    renderWarehouseShell(root, auth, html, { active: 'Đổi mật khẩu', eyebrow: 'Tài Khoản Cá Nhân' });
  }
}

export function renderChangePasswordPage(root, auth) {
  const forced = Boolean(auth.mustChangePassword);
  const cardHtml = `
    <div class="data-editor" style="max-width:560px;margin:0 auto">
      ${forced
        ? '<div class="notice-box notice-box--warn"><strong>Bắt buộc đổi mật khẩu tạm:</strong> Tài khoản của bạn đang dùng mật khẩu tạm. Hãy đổi sang mật khẩu cá nhân trước khi sử dụng các chức năng nghiệp vụ.</div>'
        : '<div class="notice-box notice-box--info">Sau khi đổi mật khẩu thành công, phiên truy cập hiện tại sẽ kết thúc và bạn cần đăng nhập lại bằng mật khẩu mới.</div>'}
      <p style="margin:0 0 14px;color:#475569;font-size:.82rem">
        Tài khoản: <strong>${escapeHtml(auth.username)}</strong> (${escapeHtml(displayRole(auth.role))})
      </p>
      <form id="change-pw-form" novalidate>
        <div class="field">
          <label for="cp-current">Mật khẩu hiện tại</label>
          <input id="cp-current" type="password" autocomplete="current-password" required />
        </div>
        <div class="field">
          <label for="cp-new">Mật khẩu mới <small>(Tối thiểu 8 ký tự, gồm chữ hoa, chữ thường, chữ số, không khoảng trắng)</small></label>
          <input id="cp-new" type="password" autocomplete="new-password" required />
        </div>
        <div class="field">
          <label for="cp-confirm">Xác nhận mật khẩu mới</label>
          <input id="cp-confirm" type="password" autocomplete="new-password" required />
        </div>
        <div class="form-alert" id="cp-error" role="alert" hidden></div>
        <div style="display:flex;gap:10px;flex-wrap:wrap;margin-top:16px">
          <button class="button button--primary" id="cp-submit" type="submit">Xác nhận đổi mật khẩu</button>
          ${forced
            ? '<button class="button button--ghost" id="cp-logout" type="button">Đăng xuất</button>'
            : `<a class="button button--ghost" href="${routeForRole(auth.role, false)}" data-link>Hủy</a>`}
        </div>
      </form>
    </div>`;

  if (forced) {
    root.innerHTML = `
      <main class="state-page" style="padding:24px">
        <div style="width:min(100%, 580px)">
          <div style="text-align:center;margin-bottom:18px">
            <span class="brand__mark" style="margin:0 auto 10px">VP</span>
            <h1 style="margin:0;color:#102544">Đổi mật khẩu cá nhân</h1>
          </div>
          ${cardHtml}
        </div>
      </main>`;
  } else {
    renderWithRoleShell(root, auth, cardHtml);
  }

  let currentOpId = newOperationId();
  const form = root.querySelector('#change-pw-form');
  const errBox = root.querySelector('#cp-error');
  const submitBtn = root.querySelector('#cp-submit');
  const logoutBtn = root.querySelector('#cp-logout');

  if (logoutBtn) {
    logoutBtn.addEventListener('click', async () => {
      logoutBtn.disabled = true;
      await logout();
      navigate('/login', { replace: true });
    });
  }

  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    errBox.hidden = true;
    const currentPassword = root.querySelector('#cp-current').value;
    const newPassword = root.querySelector('#cp-new').value;
    const confirmPassword = root.querySelector('#cp-confirm').value;

    if (!currentPassword || !newPassword || !confirmPassword) {
      errBox.textContent = 'Vui lòng nhập đầy đủ cả ba trường mật khẩu.';
      errBox.hidden = false;
      return;
    }
    if (newPassword !== confirmPassword) {
      errBox.textContent = 'Mật khẩu mới và xác nhận mật khẩu mới không khớp.';
      errBox.hidden = false;
      return;
    }

    submitBtn.disabled = true;
    submitBtn.textContent = 'Đang cập nhật…';
    try {
      await changeOwnPassword({ currentPassword, newPassword, confirmPassword }, currentOpId);
      clearAuth();
      sessionStorage.setItem('ktpm.flash.notice', 'Đổi mật khẩu thành công. Vui lòng đăng nhập lại bằng mật khẩu mới.');
      navigate('/login', { replace: true });
    } catch (error) {
      if (error.status === 400 || error.status === 409) {
        currentOpId = newOperationId();
      }
      errBox.textContent = error.message || 'Không thể đổi mật khẩu.';
      errBox.hidden = false;
      submitBtn.disabled = false;
      submitBtn.textContent = 'Xác nhận đổi mật khẩu';
    }
  });
}
