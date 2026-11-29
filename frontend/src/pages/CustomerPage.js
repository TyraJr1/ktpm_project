import { getCustomerPurchaseHistory, listCustomers, saveCustomer } from '../api/client.js';
import { renderSalesShell } from '../components/SalesShell.js';
import {
  escapeHtml, formatCurrency, formatDateTime, newOperationId, paymentMethodLabel,
} from '../utils/format.js';
import { bindSalesPagination, renderSalesPaginationHtml, salesIcon } from '../utils/salesUi.js';

export async function renderCustomerPage(root, auth) {
  renderSalesShell(root, auth, `
    <div class="sales-alert" id="cus-err" role="alert" hidden></div>
    <div class="sales-notice" id="cus-notice" hidden></div>

    <div class="sales-customer-grid">
      <div class="sales-stack">
        <section class="sales-card" id="cus-editor" hidden>
          <div class="sales-card__head">
            <h2 class="sales-card__title" id="cus-editor-title">Thêm khách hàng</h2>
          </div>
          <form id="cus-form" novalidate>
            <input type="hidden" id="cus-id" />
            <input type="hidden" id="cus-rv" />
            <div class="sales-inline-grid">
              <label class="sales-field-label">Họ tên khách hàng *<input class="sales-input" id="cus-name" maxlength="150" required /></label>
              <label class="sales-field-label">Số điện thoại<input class="sales-input" id="cus-phone" maxlength="20" placeholder="Tùy chọn" /></label>
              <label class="sales-field-label">Email<input class="sales-input" id="cus-email" maxlength="254" placeholder="Tùy chọn" /></label>
            </div>
            <div class="sales-alert" id="cus-form-err" hidden style="margin-top:10px;margin-bottom:0"></div>
            <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:12px">
              <button type="button" class="sales-btn sales-btn--outline sales-btn--sm" id="cus-cancel">Hủy</button>
              <button type="submit" class="sales-btn sales-btn--primary sales-btn--sm" id="cus-save">Lưu hồ sơ</button>
            </div>
          </form>
        </section>

        <section class="sales-card">
          <div class="sales-card__head">
            <h2 class="sales-card__title">${salesIcon('users')}<span>Danh sách khách hàng</span></h2>
          </div>

          <form id="cus-filter" style="display:flex;gap:8px;margin-bottom:12px;flex-wrap:wrap">
            <div class="sales-search-wrap" style="flex:1 1 220px">
              ${salesIcon('search')}
              <input class="sales-input" id="cus-q" placeholder="Tìm theo họ tên hoặc số điện thoại…" />
            </div>
            <button type="submit" class="sales-btn sales-btn--primary">${salesIcon('search')}<span>Tìm kiếm</span></button>
            <button type="button" class="sales-btn sales-btn--outline" id="cus-reset">${salesIcon('refresh')}<span>Làm mới</span></button>
          </form>

          <div id="cus-table-wrap"></div>
        </section>
      </div>

      <section class="sales-card" id="cus-history-box">
        <div class="sales-card__head">
          <h2 class="sales-card__title">${salesIcon('receipt')}<span>Lịch sử mua hàng</span></h2>
        </div>
        <div class="sales-empty">Chọn một khách hàng ở bảng bên trái để xem lịch sử giao dịch hoàn tất.</div>
      </section>
    </div>
  `, {
    active: 'Khách hàng',
    title: 'Quản lý hồ sơ khách hàng',
    titleIcon: 'users',
    headerActions: `<button type="button" class="sales-btn sales-btn--primary sales-btn--sm" id="cus-add">${salesIcon('plus')}<span>Thêm khách hàng</span></button>`,
  });

  let currentPage = 0;
  let pageSize = 10;
  let histPageSize = 10;
  let editorOpId = newOperationId();
  let lastRows = [];
  let selectedCustomerId = null;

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

  function highlightSelectedRow() {
    wrap.querySelectorAll('tr[data-cus-row]').forEach((row) => {
      row.classList.toggle('is-selected', Number(row.dataset.cusRow) === selectedCustomerId);
    });
  }

  function renderEmptyHistory(message = 'Chọn một khách hàng ở bảng bên trái để xem lịch sử giao dịch hoàn tất.') {
    historyBox.innerHTML = `
      <div class="sales-card__head">
        <h2 class="sales-card__title">${salesIcon('receipt')}<span>Lịch sử mua hàng</span></h2>
      </div>
      <div class="sales-empty">${escapeHtml(message)}</div>`;
  }

  async function openHistory(row, histPage = 0) {
    selectedCustomerId = row.id;
    highlightSelectedRow();
    errBox.hidden = true;
    historyBox.innerHTML = `
      <div class="sales-card__head">
        <h2 class="sales-card__title">${salesIcon('receipt')}<span>Lịch sử mua hàng: ${escapeHtml(row.fullName)}</span></h2>
      </div>
      <div class="sales-empty">Đang tải lịch sử mua hàng…</div>`;
    try {
      const res = await getCustomerPurchaseHistory(row.id, { page: histPage, size: histPageSize });
      const items = res.content || [];
      historyBox.innerHTML = `
        <div class="sales-card__head">
          <h2 class="sales-card__title">${salesIcon('receipt')}<span>Lịch sử mua: ${escapeHtml(row.fullName)}</span></h2>
          <span class="sales-badge sales-badge--info">#${row.id}</span>
        </div>
        <div class="sales-info-strip">
          <span>SĐT: <strong>${escapeHtml(row.phone || '—')}</strong></span>
          <span>Email: <strong>${escapeHtml(row.email || '—')}</strong></span>
        </div>
        ${!items.length ? '<div class="sales-table-wrap"><div class="sales-empty">Khách hàng chưa có giao dịch mua hàng hoàn tất nào.</div></div>' : `
          <div class="sales-table-wrap">
            <table class="sales-table">
              <thead>
                <tr>
                  <th>Mã hóa đơn</th>
                  <th>Ngày mua</th>
                  <th>Sản phẩm (giá lịch sử)</th>
                  <th>TT</th>
                  <th class="is-num">Tổng tiền</th>
                </tr>
              </thead>
              <tbody>
                ${items.map((h) => `
                  <tr>
                    <td>
                      <span class="sales-code-link">${escapeHtml(h.invoiceCode || '—')}</span>
                      <div style="font-size:0.7rem;color:#64748b">${escapeHtml(h.orderCode)}</div>
                    </td>
                    <td>${formatDateTime(h.createdAt)}</td>
                    <td><small>${(h.items || []).map((li) => `${escapeHtml(li.productName)} &times; ${li.quantity} (${formatCurrency(li.unitPrice)})`).join('<br/>')}</small></td>
                    <td>${paymentMethodLabel(h.paymentMethod)}</td>
                    <td class="is-num"><strong>${formatCurrency(h.totalAmount)}</strong></td>
                  </tr>`).join('')}
              </tbody>
            </table>
          </div>
          ${renderSalesPaginationHtml(res, { noun: 'giao dịch', pageSize: histPageSize, idPrefix: 'cushist' })}`}`;

      bindSalesPagination(historyBox, {
        onPageChange: (p) => openHistory(row, p),
        onSizeChange: (s) => { histPageSize = s; openHistory(row, 0); },
      });
    } catch (e) {
      renderEmptyHistory('Không thể tải lịch sử mua hàng.');
      errBox.textContent = e.message;
      errBox.hidden = false;
    }
  }

  async function load(page = 0) {
    currentPage = page;
    errBox.hidden = true;
    wrap.innerHTML = '<div class="sales-empty">Đang tải hồ sơ khách hàng…</div>';
    try {
      const res = await listCustomers({
        query: root.querySelector('#cus-q').value.trim(),
        page,
        size: pageSize,
      });
      lastRows = res.content || [];
      if (!lastRows.length) {
        selectedCustomerId = null;
        wrap.innerHTML = '<div class="sales-table-wrap"><div class="sales-empty">Không tìm thấy hồ sơ khách hàng nào.</div></div>';
        renderEmptyHistory('Không có khách hàng phù hợp điều kiện tìm kiếm.');
        return;
      }

      const keepSelected = lastRows.find((r) => r.id === selectedCustomerId);
      const targetRow = keepSelected || lastRows[0];

      wrap.innerHTML = `
        <div class="sales-table-wrap">
          <table class="sales-table">
            <thead>
              <tr>
                <th class="is-center" style="width:42px">STT</th>
                <th>Họ tên</th>
                <th>Điện thoại</th>
                <th>Email</th>
                <th class="is-center" style="width:74px">Thao tác</th>
              </tr>
            </thead>
            <tbody>
              ${lastRows.map((c, idx) => `
                <tr class="is-clickable ${c.id === targetRow.id ? 'is-selected' : ''}" data-cus-row="${c.id}">
                  <td class="is-center">${currentPage * pageSize + idx + 1}</td>
                  <td><strong>${escapeHtml(c.fullName)}</strong></td>
                  <td>${escapeHtml(c.phone || '—')}</td>
                  <td>${escapeHtml(c.email || '—')}</td>
                  <td class="is-center">
                    <button type="button" class="sales-btn sales-btn--outline-blue sales-btn--sm" data-edit="${c.id}">Sửa</button>
                  </td>
                </tr>`).join('')}
            </tbody>
          </table>
        </div>
        ${renderSalesPaginationHtml(res, { noun: 'khách hàng', pageSize, idPrefix: 'cus' })}`;

      bindSalesPagination(wrap, {
        onPageChange: (p) => load(p),
        onSizeChange: (s) => { pageSize = s; load(0); },
      });

      wrap.querySelectorAll('[data-edit]').forEach((b) => b.addEventListener('click', (ev) => {
        ev.stopPropagation();
        const row = lastRows.find((r) => r.id === Number(b.dataset.edit));
        if (row) openEditor(row);
      }));

      wrap.querySelectorAll('tr[data-cus-row]').forEach((tr) => tr.addEventListener('click', () => {
        const row = lastRows.find((r) => r.id === Number(tr.dataset.cusRow));
        if (row) openHistory(row, 0);
      }));

      await openHistory(targetRow, 0);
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
    selectedCustomerId = null;
    load(0);
  });

  root.querySelector('#cus-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    formErr.hidden = true;
    const id = root.querySelector('#cus-id').value;
    const saveBtn = root.querySelector('#cus-save');
    saveBtn.disabled = true;
    try {
      const saved = await saveCustomer(id || null, {
        fullName: root.querySelector('#cus-name').value.trim(),
        phone: root.querySelector('#cus-phone').value.trim() || null,
        email: root.querySelector('#cus-email').value.trim() || null,
        rowVersion: id ? Number(root.querySelector('#cus-rv').value) : null,
      }, editorOpId);
      editor.hidden = true;
      if (saved?.id) selectedCustomerId = saved.id;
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
