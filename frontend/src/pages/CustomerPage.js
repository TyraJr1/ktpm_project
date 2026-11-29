import { getCustomerPurchaseHistory, listCustomers, saveCustomer } from '../api/client.js';
import { renderSalesShell } from '../components/SalesShell.js';
import {
  bindPagination, escapeHtml, formatCurrency, formatDateTime,
  newOperationId, paymentMethodLabel, renderPaginationHtml,
} from '../utils/format.js';

export async function renderCustomerPage(root, auth) {
  renderSalesShell(root, auth, `
    <div class="admin-page__heading">
      <div><h2>Quản lý hồ sơ khách hàng</h2><p>Số điện thoại nếu cung cấp là duy nhất sau chuẩn hóa; không hỗ trợ xóa hồ sơ khách hàng để bảo toàn lịch sử.</p></div>
      <button type="button" class="button button--primary" id="cus-add">+ Thêm khách hàng</button>
    </div>

    <div class="data-editor" id="cus-editor" hidden>
      <h3 id="cus-editor-title">Thêm khách hàng</h3>
      <form id="cus-form" novalidate>
        <input type="hidden" id="cus-id" />
        <input type="hidden" id="cus-rv" />
        <div class="editor-grid">
          <label>Họ tên khách hàng *<input id="cus-name" maxlength="150" required /></label>
          <label>Số điện thoại (duy nhất nếu có)<input id="cus-phone" maxlength="20" placeholder="Tùy chọn" /></label>
          <label>Thư điện tử (Email)<input id="cus-email" maxlength="254" placeholder="Tùy chọn" /></label>
        </div>
        <div class="form-alert" id="cus-form-err" hidden></div>
        <div class="editor-actions">
          <button type="submit" class="button button--primary" id="cus-save">Lưu hồ sơ</button>
          <button type="button" class="button button--ghost" id="cus-cancel">Hủy</button>
        </div>
      </form>
    </div>

    <form class="data-filter" id="cus-filter" style="grid-template-columns:1fr auto auto">
      <input id="cus-q" placeholder="Tìm theo họ tên hoặc số điện thoại…" />
      <button type="submit" class="button button--ghost">Tìm kiếm</button>
      <button type="button" class="button button--ghost" id="cus-reset">Tất cả</button>
    </form>

    <div class="form-alert" id="cus-err" role="alert" hidden></div>
    <div class="notice-box notice-box--info" id="cus-notice" hidden></div>
    <div class="invoice-detail" id="cus-history-box" hidden style="margin-bottom:18px"></div>
    <div class="data-panel"><div id="cus-table-wrap"></div></div>
  `, { active: 'Khách hàng', eyebrow: 'Nhân Viên Bán Hàng' });

  let currentPage = 0;
  let editorOpId = newOperationId();
  let lastRows = [];

  const editor = root.querySelector('#cus-editor');
  const formErr = root.querySelector('#cus-form-err');
  const errBox = root.querySelector('#cus-err');
  const noticeBox = root.querySelector('#cus-notice');
  const historyBox = root.querySelector('#cus-history-box');
  const wrap = root.querySelector('#cus-table-wrap');

  const openEditor = (row = null) => {
    editorOpId = newOperationId();
    formErr.hidden = true;
    root.querySelector('#cus-editor-title').textContent = row ? `Cập nhật khách hàng #${row.id}` : 'Thêm khách hàng mới';
    root.querySelector('#cus-id').value = row ? String(row.id) : '';
    root.querySelector('#cus-rv').value = row ? String(row.rowVersion ?? 0) : '';
    root.querySelector('#cus-name').value = row ? row.fullName : '';
    root.querySelector('#cus-phone').value = row?.phone || '';
    root.querySelector('#cus-email').value = row?.email || '';
    editor.hidden = false;
  };

  async function openHistory(row, histPage = 0) {
    errBox.hidden = true;
    historyBox.hidden = false;
    historyBox.innerHTML = '<div class="empty-state">Đang tải lịch sử mua hàng…</div>';
    try {
      const res = await getCustomerPurchaseHistory(row.id, { page: histPage, size: 20 });
      const items = res.content || [];
      historyBox.innerHTML = `
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
          <h3 style="margin:0">Lịch sử mua hàng: ${escapeHtml(row.fullName)} (#${row.id})</h3>
          <button type="button" class="button button--ghost button--sm" id="cus-hist-close">Đóng</button>
        </div>
        ${!items.length ? '<div class="empty-state">Khách hàng chưa có giao dịch mua hàng hoàn tất nào.</div>' : `
          <table class="data-table">
            <thead><tr><th>Mã đơn</th><th>Mã hóa đơn</th><th>Ngày mua (VN)</th><th>Chi tiết sản phẩm (giá lịch sử)</th><th>Thanh toán</th><th>Tổng tiền</th></tr></thead>
            <tbody>
              ${items.map((h) => `
                <tr>
                  <td><span class="mono-code">${escapeHtml(h.orderCode)}</span></td>
                  <td><span class="mono-code">${escapeHtml(h.invoiceCode || '—')}</span></td>
                  <td>${formatDateTime(h.createdAt)}</td>
                  <td><small>${(h.items || []).map((li) => `${escapeHtml(li.productName)} × ${li.quantity} (${formatCurrency(li.unitPrice)})`).join('<br/>')}</small></td>
                  <td>${paymentMethodLabel(h.paymentMethod)}</td>
                  <td><strong>${formatCurrency(h.totalAmount)}</strong></td>
                </tr>`).join('')}
            </tbody>
          </table>
          ${renderPaginationHtml(res, 'cushist')}`}`;
      historyBox.querySelector('#cus-hist-close').addEventListener('click', () => { historyBox.hidden = true; });
      bindPagination(historyBox, (p) => openHistory(row, p));
    } catch (e) {
      historyBox.innerHTML = '';
      errBox.textContent = e.message;
      errBox.hidden = false;
    }
  }

  async function load(page = 0) {
    currentPage = page;
    errBox.hidden = true;
    wrap.innerHTML = '<div class="empty-state">Đang tải hồ sơ khách hàng…</div>';
    try {
      const res = await listCustomers({
        query: root.querySelector('#cus-q').value.trim(),
        page,
        size: 20,
      });
      lastRows = res.content || [];
      if (!lastRows.length) {
        wrap.innerHTML = '<div class="empty-state">Không tìm thấy hồ sơ khách hàng nào.</div>';
        return;
      }
      wrap.innerHTML = `
        <table class="data-table">
          <thead><tr><th>ID</th><th>Họ tên</th><th>Điện thoại</th><th>Email</th><th>Cập nhật</th><th>Thao tác</th></tr></thead>
          <tbody>
            ${lastRows.map((c) => `
              <tr>
                <td>#${c.id}</td>
                <td><strong>${escapeHtml(c.fullName)}</strong></td>
                <td>${escapeHtml(c.phone || '—')}</td>
                <td>${escapeHtml(c.email || '—')}</td>
                <td>${formatDateTime(c.updatedAt)}</td>
                <td>
                  <div class="table-actions">
                    <button type="button" class="table-action" data-edit="${c.id}">Sửa</button>
                    <button type="button" class="table-action" data-hist="${c.id}">Lịch sử mua</button>
                  </div>
                </td>
              </tr>`).join('')}
          </tbody>
        </table>
        ${renderPaginationHtml(res, 'cus')}`;
      bindPagination(wrap, (p) => load(p));
      wrap.querySelectorAll('[data-edit]').forEach((b) => b.addEventListener('click', () => {
        const row = lastRows.find((r) => r.id === Number(b.dataset.edit));
        if (row) openEditor(row);
      }));
      wrap.querySelectorAll('[data-hist]').forEach((b) => b.addEventListener('click', () => {
        const row = lastRows.find((r) => r.id === Number(b.dataset.hist));
        if (row) openHistory(row, 0);
      }));
    } catch (e) {
      wrap.innerHTML = '';
      errBox.textContent = e.message;
      errBox.hidden = false;
    }
  }

  root.querySelector('#cus-add').addEventListener('click', () => openEditor(null));
  root.querySelector('#cus-cancel').addEventListener('click', () => { editor.hidden = true; });
  root.querySelector('#cus-filter').addEventListener('submit', (e) => { e.preventDefault(); load(0); });
  root.querySelector('#cus-reset').addEventListener('click', () => {
    root.querySelector('#cus-q').value = '';
    load(0);
  });

  root.querySelector('#cus-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    formErr.hidden = true;
    const id = root.querySelector('#cus-id').value;
    const saveBtn = root.querySelector('#cus-save');
    saveBtn.disabled = true;
    try {
      await saveCustomer(id || null, {
        fullName: root.querySelector('#cus-name').value.trim(),
        phone: root.querySelector('#cus-phone').value.trim() || null,
        email: root.querySelector('#cus-email').value.trim() || null,
        rowVersion: id ? Number(root.querySelector('#cus-rv').value) : null,
      }, editorOpId);
      editor.hidden = true;
      noticeBox.textContent = id ? 'Cập nhật hồ sơ khách hàng thành công.' : 'Thêm khách hàng thành công.';
      noticeBox.hidden = false;
      await load(id ? currentPage : 0);
    } catch (err) {
      if (err.status === 400 || err.status === 409) editorOpId = newOperationId();
      formErr.textContent = err.message;
      formErr.hidden = false;
    } finally {
      saveBtn.disabled = false;
    }
  });

  await load(0);
}
