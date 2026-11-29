import {
  createAccount, deleteAccount, getInventoryReport, getReportSummary, getTopProducts,
  listAccounts, resetAccountPassword, updateAccountInfo, updateAccountRole, updateAccountStatus,
} from '../api/client.js';
import { renderShell } from '../components/AppShell.js';
import {
  bindPagination, escapeHtml, formatCurrency, formatDateOnly, formatDateTime,
  formatNumber, newOperationId, renderPaginationHtml, stockAlertBadge, todayVnIso,
} from '../utils/format.js';
import { displayRole } from '../utils/userDisplay.js';

const showErr = (box, err) => {
  box.textContent = err?.message || 'Thao tác không thành công.';
  box.hidden = false;
};

// ── 1. Quản lý tài khoản (UC-QL01.01..07) ──
export async function renderAccountPage(root, auth) {
  renderShell(root, auth, `
    <div class="admin-page__heading">
      <div><h2>Quản lý tài khoản nhân sự</h2><p>Mật khẩu tạm do hệ thống sinh ngẫu nhiên một lần; mọi thao tác khóa, đổi vai trò hoặc đặt lại mật khẩu đều thu hồi phiên truy cập cũ.</p></div>
      <button class="button button--primary" id="acc-add" type="button">+ Tạo tài khoản</button>
    </div>

    <div class="notice-box notice-box--success" id="acc-secret-box" hidden></div>
    <div class="notice-box notice-box--info" id="acc-notice" hidden></div>

    <div class="data-editor" id="acc-editor" hidden>
      <h3 id="acc-editor-title">Tạo tài khoản mới</h3>
      <form id="acc-form" novalidate>
        <input type="hidden" id="acc-id" />
        <input type="hidden" id="acc-rv" />
        <div class="editor-grid editor-grid--three">
          <label>Tên đăng nhập *<input id="acc-username" maxlength="100" placeholder="Không khoảng trắng" /></label>
          <label>Họ tên *<input id="acc-fullname" maxlength="150" required /></label>
          <label id="acc-role-wrap">Vai trò *<select id="acc-role">
            <option value="SALES">Nhân viên bán hàng (SALES)</option>
            <option value="WAREHOUSE">Nhân viên kho (WAREHOUSE)</option>
            <option value="MANAGER">Quản lý (MANAGER)</option>
          </select></label>
          <label>Số điện thoại<input id="acc-phone" maxlength="20" placeholder="Tùy chọn" /></label>
          <label>Thư điện tử (Email)<input id="acc-email" maxlength="254" placeholder="Tùy chọn" /></label>
        </div>
        <div class="form-alert" id="acc-form-err" hidden></div>
        <div class="editor-actions">
          <button class="button button--primary" type="submit" id="acc-save">Xác nhận</button>
          <button class="button button--ghost" type="button" id="acc-cancel">Hủy</button>
        </div>
      </form>
    </div>

    <div class="data-editor" id="acc-role-editor" hidden>
      <h3 id="acc-role-title">Phân quyền vai trò</h3>
      <p class="notice-box notice-box--warn">Cảnh báo: Sau khi đổi vai trò thành công, toàn bộ phiên truy cập cũ của tài khoản này sẽ bị thu hồi ngay lập tức.</p>
      <form id="acc-role-form">
        <input type="hidden" id="ar-id" />
        <input type="hidden" id="ar-rv" />
        <div class="editor-grid">
          <label>Vai trò mới *<select id="ar-role">
            <option value="MANAGER">Quản lý (MANAGER)</option>
            <option value="SALES">Nhân viên bán hàng (SALES)</option>
            <option value="WAREHOUSE">Nhân viên kho (WAREHOUSE)</option>
          </select></label>
        </div>
        <div class="form-alert" id="ar-err" hidden></div>
        <div class="editor-actions">
          <button class="button button--primary" type="submit">Xác nhận đổi vai trò</button>
          <button class="button button--ghost" type="button" id="ar-cancel">Hủy</button>
        </div>
      </form>
    </div>

    <form class="data-filter" id="acc-filter" style="grid-template-columns:1fr 180px 180px auto auto">
      <input id="acc-q" placeholder="Tìm tên đăng nhập, họ tên, email…" />
      <select id="acc-filter-role">
        <option value="">Tất cả vai trò</option>
        <option value="MANAGER">Quản lý</option>
        <option value="SALES">Nhân viên bán hàng</option>
        <option value="WAREHOUSE">Nhân viên kho</option>
      </select>
      <select id="acc-filter-status">
        <option value="">Tất cả trạng thái</option>
        <option value="ACTIVE">Đang hoạt động</option>
        <option value="INACTIVE">Đã khóa</option>
      </select>
      <button class="button button--ghost" type="submit">Tìm kiếm</button>
      <button class="button button--ghost" type="button" id="acc-reset">Tất cả</button>
    </form>

    <div class="form-alert" id="acc-list-err" hidden></div>
    <div class="data-panel"><div id="acc-table-wrap"></div></div>
  `, { active: 'Tài khoản', eyebrow: 'Quản trị Nhân sự' });

  let currentPage = 0;
  let editorOpId = newOperationId();
  let roleOpId = newOperationId();
  let lastRows = [];

  const editor = root.querySelector('#acc-editor');
  const roleEditor = root.querySelector('#acc-role-editor');
  const secretBox = root.querySelector('#acc-secret-box');
  const notice = root.querySelector('#acc-notice');
  const formErr = root.querySelector('#acc-form-err');
  const listErr = root.querySelector('#acc-list-err');
  const wrap = root.querySelector('#acc-table-wrap');

  const showTempPasswordBanner = (username, tempPassword, msg) => {
    secretBox.hidden = false;
    secretBox.innerHTML = `
      <div><strong>${escapeHtml(msg)}</strong></div>
      <div style="margin-top:6px">Tài khoản: <strong>${escapeHtml(username)}</strong></div>
      ${tempPassword ? `
        <div class="secret-reveal">
          <span id="temp-pw-text">${escapeHtml(tempPassword)}</span>
          <button type="button" class="button button--ghost button--sm" id="copy-temp-pw" style="color:#fff;border-color:rgba(255,255,255,.35)">Sao chép</button>
        </div>
        <small>Mật khẩu tạm chỉ hiển thị duy nhất một lần này. Người dùng bắt buộc đổi mật khẩu ở lần đăng nhập kế tiếp.</small>
      ` : ''}`;
    const copyBtn = secretBox.querySelector('#copy-temp-pw');
    if (copyBtn) {
      copyBtn.addEventListener('click', async () => {
        try {
          await navigator.clipboard.writeText(tempPassword);
          copyBtn.textContent = 'Đã chép';
        } catch {
          copyBtn.textContent = 'Hãy chép tay';
        }
      });
    }
  };

  const openEditor = (row = null) => {
    editorOpId = newOperationId();
    roleEditor.hidden = true;
    formErr.hidden = true;
    const isEdit = Boolean(row);
    root.querySelector('#acc-editor-title').textContent = isEdit
      ? `Cập nhật thông tin hành chính (${row.username})`
      : 'Tạo tài khoản nhân sự mới';
    root.querySelector('#acc-id').value = isEdit ? String(row.id) : '';
    root.querySelector('#acc-rv').value = isEdit ? String(row.rowVersion ?? 0) : '';
    const uInput = root.querySelector('#acc-username');
    uInput.value = isEdit ? row.username : '';
    uInput.disabled = isEdit;
    root.querySelector('#acc-fullname').value = isEdit ? row.fullName : '';
    root.querySelector('#acc-phone').value = row?.phone || '';
    root.querySelector('#acc-email').value = row?.email || '';
    root.querySelector('#acc-role-wrap').hidden = isEdit;
    editor.hidden = false;
  };

  async function load(page = 0) {
    currentPage = page;
    listErr.hidden = true;
    wrap.innerHTML = '<div class="empty-state">Đang tải danh sách tài khoản…</div>';
    try {
      const res = await listAccounts({
        query: root.querySelector('#acc-q').value.trim(),
        role: root.querySelector('#acc-filter-role').value,
        status: root.querySelector('#acc-filter-status').value,
        page,
        size: 20,
      });
      lastRows = res.content || [];
      if (!lastRows.length) {
        wrap.innerHTML = '<div class="empty-state">Không có tài khoản nào phù hợp điều kiện lọc.</div>';
        return;
      }
      wrap.innerHTML = `
        <table class="data-table">
          <thead><tr><th>Tên đăng nhập</th><th>Họ tên</th><th>Liên hệ</th><th>Vai trò</th><th>Trạng thái</th><th>Mật khẩu tạm</th><th>Thao tác</th></tr></thead>
          <tbody>
            ${lastRows.map((a) => `
              <tr>
                <td><span class="mono-code">${escapeHtml(a.username)}</span>${a.id === auth.userId ? ' <small>(Bạn)</small>' : ''}</td>
                <td><strong>${escapeHtml(a.fullName)}</strong></td>
                <td><small>${escapeHtml(a.phone || '—')}<br/>${escapeHtml(a.email || '—')}</small></td>
                <td>${escapeHtml(displayRole(a.role))}</td>
                <td><span class="data-status ${a.status === 'ACTIVE' ? 'is-active' : 'is-inactive'}">${a.status === 'ACTIVE' ? 'Hoạt động' : 'Đã khóa'}</span></td>
                <td>${a.mustChangePassword ? '<span class="badge badge--warn">Phải đổi</span>' : '<span class="badge badge--neutral">Đã đặt</span>'}</td>
                <td>
                  <div class="table-actions">
                    <button type="button" class="table-action" data-edit="${a.id}">Sửa HS</button>
                    <button type="button" class="table-action" data-role="${a.id}">Phân quyền</button>
                    <button type="button" class="table-action" data-status="${a.id}">${a.status === 'ACTIVE' ? 'Khóa' : 'Mở khóa'}</button>
                    <button type="button" class="table-action" data-resetpw="${a.id}">Đặt lại MK</button>
                    <button type="button" class="table-action table-action--danger" data-del="${a.id}">Xóa</button>
                  </div>
                </td>
              </tr>`).join('')}
          </tbody>
        </table>
        ${renderPaginationHtml(res, 'acc')}`;

      bindPagination(wrap, (p) => load(p));
      wrap.querySelectorAll('[data-edit]').forEach((b) => b.addEventListener('click', () => {
        const row = lastRows.find((r) => r.id === Number(b.dataset.edit));
        if (row) openEditor(row);
      }));
      wrap.querySelectorAll('[data-role]').forEach((b) => b.addEventListener('click', () => {
        const row = lastRows.find((r) => r.id === Number(b.dataset.role));
        if (!row) return;
        roleOpId = newOperationId();
        editor.hidden = true;
        root.querySelector('#ar-err').hidden = true;
        root.querySelector('#acc-role-title').textContent = `Phân quyền tài khoản ${row.username} (hiện tại: ${displayRole(row.role)})`;
        root.querySelector('#ar-id').value = String(row.id);
        root.querySelector('#ar-rv').value = String(row.rowVersion);
        root.querySelector('#ar-role').value = row.role;
        roleEditor.hidden = false;
      }));
      wrap.querySelectorAll('[data-status]').forEach((b) => b.addEventListener('click', async () => {
        const row = lastRows.find((r) => r.id === Number(b.dataset.status));
        if (!row) return;
        const nextStatus = row.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
        const msg = nextStatus === 'INACTIVE'
          ? `Xác nhận KHÓA tài khoản "${row.username}"? Mọi phiên đăng nhập đang hoạt động sẽ bị thu hồi ngay.`
          : `Xác nhận MỞ KHÓA tài khoản "${row.username}"? (Phiên cũ không được khôi phục; người dùng cần đăng nhập lại)`;
        if (!confirm(msg)) return;
        try {
          await updateAccountStatus(row.id, { status: nextStatus, rowVersion: row.rowVersion }, newOperationId());
          notice.textContent = `Đã ${nextStatus === 'INACTIVE' ? 'khóa' : 'mở khóa'} tài khoản "${row.username}".`;
          notice.hidden = false;
          await load(currentPage);
        } catch (err) {
          showErr(listErr, err);
        }
      }));
      wrap.querySelectorAll('[data-resetpw]').forEach((b) => b.addEventListener('click', async () => {
        const row = lastRows.find((r) => r.id === Number(b.dataset.resetpw));
        if (!row) return;
        if (!confirm(`Xác nhận đặt lại mật khẩu tạm mới cho "${row.username}"? Mật khẩu và các phiên cũ sẽ bị vô hiệu ngay lập tức.`)) return;
        try {
          const resReset = await resetAccountPassword(row.id, row.rowVersion, newOperationId());
          showTempPasswordBanner(row.username, resReset.temporaryPassword, resReset.message);
          await load(currentPage);
        } catch (err) {
          showErr(listErr, err);
        }
      }));
      wrap.querySelectorAll('[data-del]').forEach((b) => b.addEventListener('click', async () => {
        const row = lastRows.find((r) => r.id === Number(b.dataset.del));
        if (!row) return;
        if (!confirm(`Xác nhận xóa vĩnh viễn tài khoản "${row.username}"? (Chỉ xóa được khi chưa phát sinh dữ liệu liên kết)`)) return;
        try {
          await deleteAccount(row.id, row.rowVersion, newOperationId());
          notice.textContent = `Đã xóa tài khoản "${row.username}".`;
          notice.hidden = false;
          await load(currentPage);
        } catch (err) {
          showErr(listErr, err);
          if (err.errorCode === 'ACCOUNT_HAS_LINKED_DATA' && row.status === 'ACTIVE'
            && confirm(`${err.message}\n\nBạn có muốn KHÓA tài khoản "${row.username}" thay cho việc xóa không?`)) {
            try {
              await updateAccountStatus(row.id, { status: 'INACTIVE', rowVersion: row.rowVersion }, newOperationId());
              notice.textContent = `Đã khóa tài khoản "${row.username}".`;
              notice.hidden = false;
              listErr.hidden = true;
              await load(currentPage);
            } catch (e2) {
              showErr(listErr, e2);
            }
          }
        }
      }));
    } catch (err) {
      wrap.innerHTML = '';
      showErr(listErr, err);
    }
  }

  root.querySelector('#acc-add').addEventListener('click', () => openEditor(null));
  root.querySelector('#acc-cancel').addEventListener('click', () => { editor.hidden = true; });
  root.querySelector('#ar-cancel').addEventListener('click', () => { roleEditor.hidden = true; });
  root.querySelector('#acc-filter').addEventListener('submit', (e) => { e.preventDefault(); load(0); });
  root.querySelector('#acc-reset').addEventListener('click', () => {
    root.querySelector('#acc-q').value = '';
    root.querySelector('#acc-filter-role').value = '';
    root.querySelector('#acc-filter-status').value = '';
    load(0);
  });

  root.querySelector('#acc-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    formErr.hidden = true;
    const id = root.querySelector('#acc-id').value;
    const saveBtn = root.querySelector('#acc-save');
    saveBtn.disabled = true;
    try {
      if (id) {
        await updateAccountInfo(Number(id), {
          fullName: root.querySelector('#acc-fullname').value.trim(),
          phone: root.querySelector('#acc-phone').value.trim() || null,
          email: root.querySelector('#acc-email').value.trim() || null,
          rowVersion: Number(root.querySelector('#acc-rv').value),
        }, editorOpId);
        editor.hidden = true;
        notice.textContent = 'Cập nhật thông tin hành chính tài khoản thành công.';
        notice.hidden = false;
        await load(currentPage);
      } else {
        const res = await createAccount({
          username: root.querySelector('#acc-username').value.trim(),
          fullName: root.querySelector('#acc-fullname').value.trim(),
          phone: root.querySelector('#acc-phone').value.trim() || null,
          email: root.querySelector('#acc-email').value.trim() || null,
          role: root.querySelector('#acc-role').value,
        }, editorOpId);
        editor.hidden = true;
        showTempPasswordBanner(res.account.username, res.temporaryPassword, res.message);
        await load(0);
      }
    } catch (err) {
      if (err.status === 400 || err.status === 409) editorOpId = newOperationId();
      showErr(formErr, err);
    } finally {
      saveBtn.disabled = false;
    }
  });

  root.querySelector('#acc-role-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const arErr = root.querySelector('#ar-err');
    arErr.hidden = true;
    try {
      const updated = await updateAccountRole(Number(root.querySelector('#ar-id').value), {
        role: root.querySelector('#ar-role').value,
        rowVersion: Number(root.querySelector('#ar-rv').value),
      }, roleOpId);
      roleEditor.hidden = true;
      notice.textContent = `Đã cập nhật vai trò của "${updated.username}" sang ${displayRole(updated.role)}.`;
      notice.hidden = false;
      await load(currentPage);
    } catch (err) {
      if (err.status === 400 || err.status === 409) roleOpId = newOperationId();
      showErr(arErr, err);
    }
  });

  await load(0);
}

// ── 2. Báo cáo quản trị (Hình 3.19: 3 Tab độc lập) ──
export async function renderReportPage(root, auth) {
  const today = todayVnIso();
  const monthStart = `${today.slice(0, 7)}-01`;

  renderShell(root, auth, `
    <div class="admin-page__heading">
      <div><h2>Báo cáo quản trị</h2><p>Số liệu doanh thu và bán chạy tính trên hóa đơn hoàn tất theo giờ Việt Nam; tồn kho phản ánh số lượng hiện tại.</p></div>
    </div>

    <div class="tabs-bar" role="tablist">
      <button type="button" class="tab-btn is-active" data-tab="revenue">1. Doanh thu &amp; Số hóa đơn</button>
      <button type="button" class="tab-btn" data-tab="top">2. Sản phẩm bán chạy</button>
      <button type="button" class="tab-btn" data-tab="inventory">3. Tồn kho hiện tại</button>
    </div>

    <section id="tab-revenue">
      <form class="data-filter data-filter--dates" id="rev-filter" style="grid-template-columns:180px 180px auto">
        <label>Từ ngày<input id="rev-from" type="date" value="${monthStart}" required /></label>
        <label>Đến ngày<input id="rev-to" type="date" value="${today}" required /></label>
        <button class="button button--primary" type="submit">Xem doanh thu</button>
      </form>
      <div class="form-alert" id="rev-err" hidden></div>
      <div id="rev-result"></div>
    </section>

    <section id="tab-top" hidden>
      <form class="data-filter data-filter--dates" id="top-filter" style="grid-template-columns:180px 180px 140px auto">
        <label>Từ ngày<input id="top-from" type="date" value="${monthStart}" required /></label>
        <label>Đến ngày<input id="top-to" type="date" value="${today}" required /></label>
        <label>Số sản phẩm (N)<input id="top-limit" type="number" min="1" max="100" value="10" required /></label>
        <button class="button button--primary" type="submit">Xem bán chạy</button>
      </form>
      <div class="form-alert" id="top-err" hidden></div>
      <div class="data-panel" id="top-result"></div>
    </section>

    <section id="tab-inventory" hidden>
      <form class="data-filter" id="rinv-filter" style="grid-template-columns:1fr 220px auto">
        <input id="rinv-q" placeholder="Tìm theo mã hoặc tên sản phẩm…" />
        <select id="rinv-alert">
          <option value="">Tất cả mức cảnh báo</option>
          <option value="OUT_OF_STOCK">Hết hàng (= 0)</option>
          <option value="LOW_STOCK">Sắp hết (1–10)</option>
          <option value="NORMAL">Bình thường (&gt; 10)</option>
          <option value="ANOMALY">Bất thường (&lt; 0)</option>
        </select>
        <button class="button button--primary" type="submit">Xem tồn hiện tại</button>
      </form>
      <div class="form-alert" id="rinv-err" hidden></div>
      <div class="data-panel" id="rinv-result"></div>
    </section>
  `, { active: 'Báo cáo', eyebrow: 'Thống kê Quản trị' });

  const tabBtns = root.querySelectorAll('.tab-btn');
  const sections = {
    revenue: root.querySelector('#tab-revenue'),
    top: root.querySelector('#tab-top'),
    inventory: root.querySelector('#tab-inventory'),
  };

  async function loadRevenue() {
    const err = root.querySelector('#rev-err');
    const out = root.querySelector('#rev-result');
    err.hidden = true;
    try {
      const data = await getReportSummary(root.querySelector('#rev-from').value, root.querySelector('#rev-to').value);
      out.innerHTML = `
        <p style="color:#647188;font-size:.78rem">Kỳ: <strong>${formatDateOnly(data.fromDate)}</strong> – <strong>${formatDateOnly(data.toDate)}</strong> · Truy xuất lúc: <strong>${formatDateTime(data.retrievedAt)}</strong></p>
        ${!data.hasData ? '<div class="notice-box notice-box--info">Không có hóa đơn hoàn tất nào trong khoảng ngày đã chọn.</div>' : ''}
        <div class="report-summary" style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr))">
          <div class="report-card"><span>Tổng doanh thu (hóa đơn COMPLETED)</span><strong>${formatCurrency(data.totalRevenue)}</strong></div>
          <div class="report-card"><span>Số hóa đơn hoàn tất (gồm cả hóa đơn 0 ₫)</span><strong>${formatNumber(data.invoiceCount)}</strong></div>
        </div>`;
    } catch (e) {
      out.innerHTML = '';
      showErr(err, e);
    }
  }

  async function loadTop() {
    const err = root.querySelector('#top-err');
    const out = root.querySelector('#top-result');
    err.hidden = true;
    try {
      const data = await getTopProducts(
        root.querySelector('#top-from').value,
        root.querySelector('#top-to').value,
        Number(root.querySelector('#top-limit').value || 10),
      );
      const rows = data.items || [];
      out.innerHTML = `
        <div style="padding:14px 18px;border-bottom:1px solid #edf1f6;color:#647188;font-size:.76rem">
          Kỳ: <strong>${formatDateOnly(data.fromDate)}</strong> – <strong>${formatDateOnly(data.toDate)}</strong> · Giới hạn: <strong>${data.limit}</strong> · Truy xuất lúc: <strong>${formatDateTime(data.retrievedAt)}</strong>
        </div>
        ${!rows.length ? '<div class="empty-state">Không có sản phẩm nào bán ra trong kỳ đã chọn.</div>' : `
          <table class="data-table">
            <thead><tr><th>Hạng</th><th>Mã SP</th><th>Tên sản phẩm</th><th>Đơn vị tính</th><th>Tổng lượng bán</th></tr></thead>
            <tbody>
              ${rows.map((p) => `
                <tr>
                  <td><strong>#${p.rank}</strong></td>
                  <td><span class="mono-code">${escapeHtml(p.productCode)}</span></td>
                  <td>${escapeHtml(p.productName)}</td>
                  <td>${escapeHtml(p.unit)}</td>
                  <td><strong>${formatNumber(p.totalQuantity)}</strong></td>
                </tr>`).join('')}
            </tbody>
          </table>`}`;
    } catch (e) {
      out.innerHTML = '';
      showErr(err, e);
    }
  }

  async function loadInvReport(page = 0) {
    const err = root.querySelector('#rinv-err');
    const out = root.querySelector('#rinv-result');
    err.hidden = true;
    try {
      const data = await getInventoryReport({
        query: root.querySelector('#rinv-q').value.trim(),
        alertLevel: root.querySelector('#rinv-alert').value,
        page,
        size: 20,
      });
      const rows = data.page?.content || [];
      out.innerHTML = `
        <div style="padding:14px 18px;border-bottom:1px solid #edf1f6;color:#647188;font-size:.76rem">
          Báo cáo tồn kho hiện tại · Thời điểm truy xuất: <strong>${formatDateTime(data.retrievedAt)}</strong>
          ${data.hasAnomaly ? ` · <span class="badge badge--danger">Phát hiện ${data.anomalyCount} sản phẩm tồn bất thường</span>` : ''}
        </div>
        ${!rows.length ? '<div class="empty-state">Không có dữ liệu tồn kho phù hợp bộ lọc.</div>' : `
          <table class="data-table">
            <thead><tr><th>Mã SP</th><th>Tên sản phẩm</th><th>ĐVT</th><th>Tồn hiện tại</th><th>Trạng thái SP</th><th>Cảnh báo</th></tr></thead>
            <tbody>
              ${rows.map((r) => `
                <tr>
                  <td><span class="mono-code">${escapeHtml(r.code)}</span></td>
                  <td><strong>${escapeHtml(r.name)}</strong></td>
                  <td>${escapeHtml(r.unit)}</td>
                  <td><strong>${r.stockQuantity}</strong></td>
                  <td>${r.status === 'ACTIVE' ? 'Đang kinh doanh' : 'Ngừng bán'}</td>
                  <td>${stockAlertBadge(r.stockQuantity, r.alertLevel)}</td>
                </tr>`).join('')}
            </tbody>
          </table>
          ${renderPaginationHtml(data.page, 'rinv')}`}`;
      bindPagination(out, (p) => loadInvReport(p));
    } catch (e) {
      out.innerHTML = '';
      showErr(err, e);
    }
  }

  tabBtns.forEach((btn) => btn.addEventListener('click', () => {
    const key = btn.dataset.tab;
    tabBtns.forEach((b) => b.classList.toggle('is-active', b === btn));
    Object.entries(sections).forEach(([k, sec]) => { sec.hidden = k !== key; });
    if (key === 'revenue') loadRevenue();
    else if (key === 'top') loadTop();
    else loadInvReport(0);
  }));

  root.querySelector('#rev-filter').addEventListener('submit', (e) => { e.preventDefault(); loadRevenue(); });
  root.querySelector('#top-filter').addEventListener('submit', (e) => { e.preventDefault(); loadTop(); });
  root.querySelector('#rinv-filter').addEventListener('submit', (e) => { e.preventDefault(); loadInvReport(0); });

  await loadRevenue();
}
