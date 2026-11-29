import { getSalesDashboard } from '../api/client.js';
import { renderSalesShell } from '../components/SalesShell.js';
import {
  escapeHtml, formatCurrency, formatDateTime, formatNumber, paymentMethodLabel,
} from '../utils/format.js';
import { salesIcon } from '../utils/salesUi.js';
import { displayName } from '../utils/userDisplay.js';

export async function renderSalesDashboardPage(root, auth) {
  renderSalesShell(root, auth, `
    <div class="sales-stack">
      <section class="sales-card" style="display:flex;align-items:center;justify-content:space-between;gap:14px;flex-wrap:wrap">
        <div>
          <h2 style="margin:0;font:700 1.05rem/1.3 'Manrope',sans-serif;color:#0f2347">
            Xin chào, <span id="hero-name"></span>
          </h2>
          <p style="margin:4px 0 0;font-size:0.78rem;color:#64748b">
            Theo dõi doanh thu hôm nay (giờ Việt Nam), hóa đơn hoàn tất và các yêu cầu bán cần đối soát.
          </p>
        </div>
        <span class="sales-badge sales-badge--info" id="sales-retrieved-at">${salesIcon('clock')}<span>Đang tải…</span></span>
      </section>

      <div class="sales-alert" id="sales-dash-err" role="alert" hidden></div>

      <section class="sales-kpi-grid">
        <div class="sales-kpi-card">
          <span>Doanh thu hôm nay</span>
          <strong id="sd-rev" style="color:#1659e6">—</strong>
        </div>
        <a class="sales-kpi-card" href="/sales/order-history" data-link>
          <span>Hóa đơn hôm nay</span>
          <strong id="sd-inv">—</strong>
        </a>
        <a class="sales-kpi-card" href="/sales/orders" data-link>
          <span>Sản phẩm đang kinh doanh</span>
          <strong id="sd-pro">—</strong>
        </a>
        <a class="sales-kpi-card" href="/sales/customers" data-link>
          <span>Hồ sơ khách hàng</span>
          <strong id="sd-cus">—</strong>
        </a>
        <a class="sales-kpi-card" href="/sales/reconciliation" data-link>
          <span>Chờ đối soát / xử lý</span>
          <strong id="sd-rec">—</strong>
        </a>
      </section>

      <section class="sales-card">
        <div class="sales-card__head">
          <h2 class="sales-card__title">${salesIcon('receipt')}<span>Hóa đơn hoàn tất gần đây</span></h2>
          <a class="sales-btn sales-btn--outline sales-btn--sm" href="/sales/order-history" data-link>Xem tất cả</a>
        </div>
        <div id="sd-recent-wrap"></div>
      </section>
    </div>
  `, {
    active: 'Tổng quan',
    title: 'Tổng quan bán hàng',
    titleIcon: 'home',
    headerActions: `
      <button type="button" class="sales-btn sales-btn--outline sales-btn--sm" id="sales-dash-refresh">${salesIcon('refresh')}<span>Làm mới</span></button>
      <a class="sales-btn sales-btn--primary sales-btn--sm" href="/sales/orders" data-link>${salesIcon('plus')}<span>Bán hàng tại quầy</span></a>
    `,
  });

  root.querySelector('#hero-name').textContent = displayName(auth);
  const errBox = root.querySelector('#sales-dash-err');
  const recentWrap = root.querySelector('#sd-recent-wrap');
  const retrievedEl = root.querySelector('#sales-retrieved-at');
  const ids = ['#sd-rev', '#sd-inv', '#sd-pro', '#sd-cus', '#sd-rec'];

  async function load() {
    errBox.hidden = true;
    try {
      const d = await getSalesDashboard();
      root.querySelector('#sd-rev').textContent = formatCurrency(d.todayRevenue);
      root.querySelector('#sd-inv').textContent = formatNumber(d.todayInvoiceCount);
      root.querySelector('#sd-pro').textContent = formatNumber(d.activeProductCount);
      root.querySelector('#sd-cus').textContent = formatNumber(d.totalCustomerCount);
      root.querySelector('#sd-rec').textContent = formatNumber(d.pendingReconciliationCount);
      retrievedEl.innerHTML = `${salesIcon('clock')}<span>Cập nhật: ${formatDateTime(d.retrievedAt)}</span>`;

      const recent = d.recentInvoices || [];
      if (!recent.length) {
        recentWrap.innerHTML = '<div class="sales-table-wrap"><div class="sales-empty">Chưa có hóa đơn hoàn tất nào.</div></div>';
        return;
      }
      recentWrap.innerHTML = `
        <div class="sales-table-wrap">
          <table class="sales-table">
            <thead>
              <tr>
                <th class="is-center" style="width:42px">STT</th>
                <th>Mã hóa đơn</th>
                <th>Mã đơn hàng</th>
                <th>Khách hàng</th>
                <th>Thanh toán</th>
                <th class="is-num">Tổng tiền</th>
                <th>Thời gian lập</th>
              </tr>
            </thead>
            <tbody>
              ${recent.map((r, idx) => `
                <tr>
                  <td class="is-center">${idx + 1}</td>
                  <td><span class="sales-code-link">${escapeHtml(r.invoiceCode)}</span></td>
                  <td><span class="sales-mono">${escapeHtml(r.orderCode)}</span></td>
                  <td>${escapeHtml(r.customerName)}</td>
                  <td>${paymentMethodLabel(r.paymentMethod)}</td>
                  <td class="is-num"><strong>${formatCurrency(r.totalAmount)}</strong></td>
                  <td>${formatDateTime(r.issuedAt)}</td>
                </tr>`).join('')}
            </tbody>
          </table>
        </div>`;
    } catch (error) {
      ids.forEach((sel) => { root.querySelector(sel).textContent = 'Lỗi'; });
      retrievedEl.innerHTML = `${salesIcon('clock')}<span>Không thể tải</span>`;
      errBox.textContent = error.message || 'Không thể tải tổng quan bán hàng.';
      errBox.hidden = false;
    }
  }

  root.querySelector('#sales-dash-refresh').addEventListener('click', load);
  await load();
}
