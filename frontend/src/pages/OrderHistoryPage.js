import { getSalesInvoiceDetail, listSalesInvoices } from '../api/client.js';
import { renderSalesShell } from '../components/SalesShell.js';
import {
  bindPagination, escapeHtml, formatCurrency, formatDateTime,
  paymentMethodLabel, renderPaginationHtml,
} from '../utils/format.js';

export async function renderOrderHistoryPage(root, auth) {
  renderSalesShell(root, auth, `
    <div class="admin-page__heading">
      <div><h2>Lịch sử hóa đơn (chỉ đọc)</h2><p>Tra cứu hóa đơn hoàn tất toàn cửa hàng theo mã hóa đơn, mã đơn hoặc khoảng ngày giờ Việt Nam.</p></div>
      <a class="button button--primary" href="/sales/orders" data-link>+ Lập giao dịch mới</a>
    </div>
    <form class="data-filter data-filter--dates" id="sh-filter" style="grid-template-columns:1fr 160px 160px auto auto">
      <input id="sh-code" placeholder="Nhập mã hóa đơn (INV-...) hoặc mã đơn (ORD-...)…" />
      <input id="sh-from" type="date" />
      <input id="sh-to" type="date" />
      <button type="submit" class="button button--ghost">Tra cứu</button>
      <button type="button" class="button button--ghost" id="sh-reset">Tất cả</button>
    </form>
    <div class="form-alert" id="sh-err" role="alert" hidden></div>
    <div class="invoice-detail" id="sh-detail" hidden></div>
    <div class="data-panel"><div id="sh-wrap"></div></div>
  `, { active: 'Lịch sử hóa đơn', eyebrow: 'Nhân Viên Bán Hàng' });

  const errBox = root.querySelector('#sh-err');
  const detailBox = root.querySelector('#sh-detail');
  const wrap = root.querySelector('#sh-wrap');

  async function openDetail(id) {
    errBox.hidden = true;
    try {
      const d = await getSalesInvoiceDetail(id);
      detailBox.hidden = false;
      detailBox.innerHTML = `
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px">
          <h3 style="margin:0">Hóa đơn ${escapeHtml(d.invoiceCode)}</h3>
          <button type="button" class="button button--ghost button--sm" id="sh-close">Đóng</button>
        </div>
        <div class="invoice-meta" style="display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:12px;margin-bottom:14px">
          <div><small>Mã đơn</small><br/><strong>${escapeHtml(d.orderCode)}</strong></div>
          <div><small>Ngày lập (VN)</small><br/><strong>${formatDateTime(d.issuedAt)}</strong></div>
          <div><small>Nhân viên</small><br/><strong>${escapeHtml(d.sellerName)}</strong></div>
          <div><small>Khách hàng</small><br/><strong>${escapeHtml(d.customerName)}</strong></div>
        </div>
        <table class="data-table">
          <thead><tr><th>Mã SP</th><th>Tên SP (lịch sử)</th><th>ĐVT</th><th>SL</th><th>Đơn giá</th><th>Thành tiền</th></tr></thead>
          <tbody>
            ${(d.items || []).map((it) => `
              <tr>
                <td><span class="mono-code">${escapeHtml(it.productCode)}</span></td>
                <td>${escapeHtml(it.productName)}</td>
                <td>${escapeHtml(it.unit)}</td>
                <td>${it.quantity}</td>
                <td>${formatCurrency(it.unitPrice)}</td>
                <td><strong>${formatCurrency(it.lineTotal)}</strong></td>
              </tr>`).join('')}
          </tbody>
        </table>
        <div style="margin-top:12px;text-align:right;font-size:1.05rem">
          Tổng thanh toán (${paymentMethodLabel(d.paymentMethod)}): <strong>${formatCurrency(d.totalAmount)}</strong>
        </div>`;
      detailBox.querySelector('#sh-close').addEventListener('click', () => { detailBox.hidden = true; });
    } catch (e) {
      errBox.textContent = e.message;
      errBox.hidden = false;
    }
  }

  async function load(page = 0) {
    errBox.hidden = true;
    wrap.innerHTML = '<div class="empty-state">Đang tải danh sách hóa đơn…</div>';
    try {
      const res = await listSalesInvoices({
        query: root.querySelector('#sh-code').value.trim(),
        fromDate: root.querySelector('#sh-from').value,
        toDate: root.querySelector('#sh-to').value,
        page,
        size: 20,
      });
      const rows = res.content || [];
      if (!rows.length) {
        wrap.innerHTML = '<div class="empty-state">Không tìm thấy hóa đơn hoàn tất nào.</div>';
        return;
      }
      wrap.innerHTML = `
        <table class="data-table">
          <thead><tr><th>Mã hóa đơn</th><th>Ngày lập (VN)</th><th>Mã đơn hàng</th><th>Khách hàng</th><th>Tổng tiền</th><th>Thanh toán</th><th>Trạng thái</th><th>Chi tiết</th></tr></thead>
          <tbody>
            ${rows.map((r) => `
              <tr>
                <td><span class="mono-code">${escapeHtml(r.invoiceCode)}</span></td>
                <td>${formatDateTime(r.issuedAt)}</td>
                <td><span class="mono-code">${escapeHtml(r.orderCode)}</span></td>
                <td>${escapeHtml(r.customerName)}</td>
                <td><strong>${formatCurrency(r.totalAmount)}</strong></td>
                <td>${paymentMethodLabel(r.paymentMethod)}</td>
                <td><span class="badge badge--ok">${escapeHtml(r.status)}</span></td>
                <td><button type="button" class="table-action" data-inv-detail="${r.id}">Chi tiết</button></td>
              </tr>`).join('')}
          </tbody>
        </table>
        ${renderPaginationHtml(res, 'shinv')}`;
      bindPagination(wrap, (p) => load(p));
      wrap.querySelectorAll('[data-inv-detail]').forEach((b) =>
        b.addEventListener('click', () => openDetail(Number(b.dataset.invDetail))));
    } catch (e) {
      wrap.innerHTML = '';
      errBox.textContent = e.message;
      errBox.hidden = false;
    }
  }

  root.querySelector('#sh-filter').addEventListener('submit', (e) => { e.preventDefault(); load(0); });
  root.querySelector('#sh-reset').addEventListener('click', () => {
    root.querySelector('#sh-code').value = '';
    root.querySelector('#sh-from').value = '';
    root.querySelector('#sh-to').value = '';
    detailBox.hidden = true;
    load(0);
  });
  await load(0);
}
