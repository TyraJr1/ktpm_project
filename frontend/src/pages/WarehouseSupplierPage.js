import { listWarehouseSuppliers } from '../api/client.js';
import { renderWarehouseShell } from '../components/WarehouseShell.js';
import { bindPagination, escapeHtml, renderPaginationHtml } from '../utils/format.js';

export async function renderWarehouseSupplierPage(root, auth) {
  renderWarehouseShell(root, auth, `
    <div class="admin-page__heading">
      <div><h2>Tra cứu nhà cung cấp (chỉ đọc)</h2><p>Chỉ chọn nhà cung cấp đang hợp tác (ACTIVE) khi lập phiếu nhập hàng mới.</p></div>
    </div>
    <form class="data-filter" id="wh-sup-filter">
      <input id="wh-sup-q" placeholder="Tìm theo mã hoặc tên nhà cung cấp…" />
      <select id="wh-sup-status">
        <option value="">Tất cả trạng thái</option>
        <option value="ACTIVE">Đang hợp tác</option>
        <option value="INACTIVE">Ngừng hợp tác</option>
      </select>
      <button type="submit" class="button button--ghost">Tìm kiếm</button>
    </form>
    <div class="form-alert" id="wh-sup-err" role="alert" hidden></div>
    <div class="data-panel"><div id="wh-sup-wrap"></div></div>
  `, { active: 'Tra cứu nhà cung cấp', eyebrow: 'Nhân Viên Kho' });

  const errBox = root.querySelector('#wh-sup-err');
  const wrap = root.querySelector('#wh-sup-wrap');

  async function load(page = 0) {
    errBox.hidden = true;
    wrap.innerHTML = '<div class="empty-state">Đang tải danh sách nhà cung cấp…</div>';
    try {
      const res = await listWarehouseSuppliers({
        query: root.querySelector('#wh-sup-q').value.trim(),
        status: root.querySelector('#wh-sup-status').value,
        page,
        size: 20,
      });
      const rows = res.content || [];
      if (!rows.length) {
        wrap.innerHTML = '<div class="empty-state">Không tìm thấy nhà cung cấp nào.</div>';
        return;
      }
      wrap.innerHTML = `
        <table class="data-table">
          <thead><tr><th>Mã NCC</th><th>Tên nhà cung cấp</th><th>Số điện thoại</th><th>Email</th><th>Trạng thái</th></tr></thead>
          <tbody>
            ${rows.map((s) => `
              <tr>
                <td><span class="mono-code">${escapeHtml(s.code)}</span></td>
                <td><strong>${escapeHtml(s.name)}</strong></td>
                <td>${escapeHtml(s.phone || '—')}</td>
                <td>${escapeHtml(s.email || '—')}</td>
                <td><span class="data-status ${s.status === 'ACTIVE' ? 'is-active' : 'is-inactive'}">${s.status === 'ACTIVE' ? 'Đang hợp tác' : 'Ngừng hợp tác'}</span></td>
              </tr>`).join('')}
          </tbody>
        </table>
        ${renderPaginationHtml(res, 'whsup')}`;
      bindPagination(wrap, (p) => load(p));
    } catch (e) {
      wrap.innerHTML = '';
      errBox.textContent = e.message;
      errBox.hidden = false;
    }
  }

  root.querySelector('#wh-sup-filter').addEventListener('submit', (e) => { e.preventDefault(); load(0); });
  await load(0);
}
