import { getSalesInvoiceDetail, listCustomers, listSalesInvoices } from '../api/client.js';
import { renderSalesShell } from '../components/SalesShell.js';
import {
  escapeHtml, formatCurrency, formatDateTime, paymentMethodLabel,
} from '../utils/format.js';
import { bindSalesPagination, renderSalesPaginationHtml, salesIcon } from '../utils/salesUi.js';

export async function renderOrderHistoryPage(root, auth) {
  renderSalesShell(root, auth, `
    <div class="sales-alert" id="sh-err" role="alert" hidden></div>

    <div class="sales-invoice-grid">
      <div class="sales-stack">
        <section class="sales-card">
          <div class="sales-card__head">
            <h2 class="sales-card__title">${salesIcon('search')}<span>Điều kiện tra cứu</span></h2>
          </div>

          <form id="sh-filter">
            <div class="sales-filter-grid">
              <label class="sales-field-label">Mã hóa đơn
                <div class="sales-search-wrap">
                  ${salesIcon('search')}
                  <input class="sales-input" id="sh-inv-code" placeholder="Nhập mã hóa đơn…" />
                </div>
              </label>
              <label class="sales-field-label">Mã đơn hàng
                <div class="sales-search-wrap">
                  ${salesIcon('search')}
                  <input class="sales-input" id="sh-ord-code" placeholder="Nhập mã đơn hàng…" />
                </div>
              </label>
              <label class="sales-field-label">Khách hàng
                <select class="sales-select" id="sh-customer">
                  <option value="">Tất cả khách hàng</option>
                </select>
              </label>
              <label class="sales-field-label">Phương thức thanh toán
                <select class="sales-select" id="sh-method">
                  <option value="">Tất cả</option>
                  <option value="CASH">Tiền mặt</option>
                  <option value="TRANSFER">Chuyển khoản</option>
                  <option value="CARD">Thẻ</option>
                </select>
              </label>
            </div>

            <div style="display:flex;flex-wrap:wrap;gap:10px;align-items:flex-end;justify-content:space-between;margin-top:10px">
              <label class="sales-field-label" style="flex:1 1 260px">Khoảng thời gian
                <div class="sales-date-range">
                  <input class="sales-input" id="sh-from" type="date" aria-label="Từ ngày" />
                  <span style="color:#64748b">–</span>
                  <input class="sales-input" id="sh-to" type="date" aria-label="Đến ngày" />
                </div>
              </label>
              <div class="sales-filter-actions">
                <button type="submit" class="sales-btn sales-btn--primary">${salesIcon('search')}<span>Tra cứu</span></button>
                <button type="button" class="sales-btn sales-btn--outline" id="sh-reset">${salesIcon('refresh')}<span>Làm mới</span></button>
              </div>
            </div>
          </form>
        </section>

        <section class="sales-card">
          <div class="sales-card__head">
            <h2 class="sales-card__title">${salesIcon('doc')}<span>Danh sách hóa đơn (hoàn tất)</span></h2>
          </div>
          <div id="sh-wrap"></div>
        </section>
      </div>

      <section class="sales-card" id="sh-detail">
        <div class="sales-card__head">
          <h2 class="sales-card__title">${salesIcon('receipt')}<span>Chi tiết hóa đơn</span></h2>
        </div>
        <div class="sales-empty">Chọn một hóa đơn ở danh sách bên trái để xem chi tiết.</div>
      </section>
    </div>
  `, {
    active: 'Tra cứu hóa đơn',
    title: 'Tra cứu và chi tiết hóa đơn',
    titleIcon: 'receipt',
  });

  const errBox = root.querySelector('#sh-err');
  const detailBox = root.querySelector('#sh-detail');
  const wrap = root.querySelector('#sh-wrap');
  let pageSize = 10;
  let currentPage = 0;
  let selectedId = null;

  const setErr = (msg) => {
    errBox.hidden = !msg;
    errBox.textContent = msg || '';
  };

  async function loadCustomerFilter() {
    try {
      const res = await listCustomers({ page: 0, size: 100 });
      const sel = root.querySelector('#sh-customer');
      sel.innerHTML = '<option value="">Tất cả khách hàng</option>'
        + (res.content || []).map((c) =>
          `<option value="${c.id}">${escapeHtml(c.fullName)}${c.phone ? ` — ${escapeHtml(c.phone)}` : ''}</option>`
        ).join('');
    } catch {
      // Keep invoice lookup functional even if customer list fails
    }
  }

  function highlightSelectedRow() {
    wrap.querySelectorAll('tr[data-inv-detail]').forEach((row) => {
      row.classList.toggle('is-selected', Number(row.dataset.invDetail) === selectedId);
    });
  }

  function renderEmptyDetail(message = 'Chọn một hóa đơn ở danh sách bên trái để xem chi tiết.') {
    detailBox.innerHTML = `
      <div class="sales-card__head">
        <h2 class="sales-card__title">${salesIcon('receipt')}<span>Chi tiết hóa đơn</span></h2>
      </div>
      <div class="sales-empty">${escapeHtml(message)}</div>`;
  }

  async function openDetail(id) {
    selectedId = id;
    highlightSelectedRow();
    setErr('');
    detailBox.innerHTML = `
      <div class="sales-card__head">
        <h2 class="sales-card__title">${salesIcon('receipt')}<span>Chi tiết hóa đơn</span></h2>
      </div>
      <div class="sales-empty">Đang tải chi tiết hóa đơn…</div>`;
    try {
      const d = await getSalesInvoiceDetail(id);
      const statusText = d.status === 'COMPLETED' ? 'Hoàn tất' : (d.status || 'Hoàn tất');
      detailBox.innerHTML = `
        <div class="sales-card__head">
          <h2 class="sales-card__title">${salesIcon('receipt')}<span>Chi tiết hóa đơn</span></h2>
          <span class="sales-badge sales-badge--success">${salesIcon('check')}<span>${escapeHtml(statusText)}</span></span>
        </div>

        <div class="sales-meta-grid">
          <div class="sales-meta-col">
            <div class="sales-meta-row"><span>Mã hóa đơn:</span><strong class="sales-code-link">${escapeHtml(d.invoiceCode)}</strong></div>
            <div class="sales-meta-row"><span>Mã đơn hàng:</span><strong>${escapeHtml(d.orderCode)}</strong></div>
            <div class="sales-meta-row"><span>Ngày lập:</span><strong>${formatDateTime(d.issuedAt)}</strong></div>
            <div class="sales-meta-row"><span>Nhân viên lập:</span><strong>${escapeHtml(d.sellerName || '—')}</strong></div>
          </div>
          <div class="sales-meta-col">
            <div class="sales-meta-row"><span>Khách hàng:</span><strong>${escapeHtml(d.customerName || 'Khách mua lẻ')}</strong></div>
            <div class="sales-meta-row"><span>Phương thức TT:</span><strong>${paymentMethodLabel(d.paymentMethod)}</strong></div>
            <div class="sales-meta-row"><span>Trạng thái:</span><strong>${escapeHtml(statusText)}</strong></div>
          </div>
        </div>

        <div class="sales-section-label">${salesIcon('cart')}<span>Danh sách sản phẩm</span></div>

        <div class="sales-table-wrap">
          <table class="sales-table">
            <thead>
              <tr>
                <th class="is-center" style="width:42px">STT</th>
                <th>Mã sản phẩm</th>
                <th>Tên sản phẩm</th>
                <th>Đơn vị</th>
                <th class="is-num">Đơn giá (lịch sử)</th>
                <th class="is-num">Số lượng</th>
                <th class="is-num">Thành tiền</th>
              </tr>
            </thead>
            <tbody>
              ${(d.items || []).map((it, idx) => `
                <tr>
                  <td class="is-center">${idx + 1}</td>
                  <td><span class="sales-mono">${escapeHtml(it.productCode)}</span></td>
                  <td>${escapeHtml(it.productName)}</td>
                  <td>${escapeHtml(it.unit)}</td>
                  <td class="is-num">${formatCurrency(it.unitPrice)}</td>
                  <td class="is-num">${it.quantity}</td>
                  <td class="is-num"><strong>${formatCurrency(it.lineTotal)}</strong></td>
                </tr>`).join('')}
            </tbody>
          </table>
        </div>

        <div class="sales-total-bar" style="margin-bottom:0">
          <span>Tổng tiền</span>
          <strong>${formatCurrency(d.totalAmount)}</strong>
        </div>`;
    } catch (e) {
      setErr(e.message || 'Không thể tải chi tiết hóa đơn.');
      renderEmptyDetail('Không thể tải chi tiết hóa đơn.');
    }
  }

  async function load(page = 0) {
    currentPage = page;
    setErr('');
    wrap.innerHTML = '<div class="sales-empty">Đang tải danh sách hóa đơn…</div>';
    try {
      const res = await listSalesInvoices({
        invoiceCode: root.querySelector('#sh-inv-code').value.trim(),
        orderCode: root.querySelector('#sh-ord-code').value.trim(),
        customerId: root.querySelector('#sh-customer').value,
        paymentMethod: root.querySelector('#sh-method').value,
        fromDate: root.querySelector('#sh-from').value,
        toDate: root.querySelector('#sh-to').value,
        page,
        size: pageSize,
      });
      const rows = res.content || [];
      if (!rows.length) {
        selectedId = null;
        wrap.innerHTML = '<div class="sales-table-wrap"><div class="sales-empty">Không tìm thấy hóa đơn hoàn tất nào.</div></div>';
        renderEmptyDetail('Không có hóa đơn phù hợp điều kiện tra cứu.');
        return;
      }

      const firstId = rows[0].id;
      const keepSelected = rows.some((r) => r.id === selectedId);
      const targetId = keepSelected ? selectedId : firstId;

      wrap.innerHTML = `
        <div class="sales-table-wrap">
          <table class="sales-table">
            <thead>
              <tr>
                <th class="is-center" style="width:42px">STT</th>
                <th>Mã hóa đơn</th>
                <th>Mã đơn hàng</th>
                <th>Ngày lập</th>
                <th>Khách hàng</th>
                <th class="is-num">Tổng tiền</th>
              </tr>
            </thead>
            <tbody>
              ${rows.map((r, idx) => `
                <tr class="is-clickable ${r.id === targetId ? 'is-selected' : ''}" data-inv-detail="${r.id}">
                  <td class="is-center">${currentPage * pageSize + idx + 1}</td>
                  <td><span class="sales-code-link">${escapeHtml(r.invoiceCode)}</span></td>
                  <td><span class="sales-mono">${escapeHtml(r.orderCode)}</span></td>
                  <td>${formatDateTime(r.issuedAt)}</td>
                  <td>${escapeHtml(r.customerName)}</td>
                  <td class="is-num"><strong>${formatCurrency(r.totalAmount)}</strong></td>
                </tr>`).join('')}
            </tbody>
          </table>
        </div>
        ${renderSalesPaginationHtml(res, { noun: 'hóa đơn', pageSize, idPrefix: 'shinv' })}`;

      bindSalesPagination(wrap, {
        onPageChange: (p) => load(p),
        onSizeChange: (s) => { pageSize = s; load(0); },
      });

      wrap.querySelectorAll('tr[data-inv-detail]').forEach((row) => {
        row.addEventListener('click', () => openDetail(Number(row.dataset.invDetail)));
      });

      await openDetail(targetId);
    } catch (e) {
      wrap.innerHTML = '';
      setErr(e.message || 'Không thể tải danh sách hóa đơn.');
    }
  }

  root.querySelector('#sh-filter').addEventListener('submit', (e) => {
    e.preventDefault();
    load(0);
  });

  root.querySelector('#sh-reset').addEventListener('click', () => {
    root.querySelector('#sh-inv-code').value = '';
    root.querySelector('#sh-ord-code').value = '';
    root.querySelector('#sh-customer').value = '';
    root.querySelector('#sh-method').value = '';
    root.querySelector('#sh-from').value = '';
    root.querySelector('#sh-to').value = '';
    selectedId = null;
    load(0);
  });

  await loadCustomerFilter();
  await load(0);
}
