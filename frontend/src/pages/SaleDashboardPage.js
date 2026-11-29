import { getSalesDashboard } from '../api/client.js';
import { renderSalesShell } from '../components/SalesShell.js';
import {
  escapeHtml, formatCurrency, formatDateTime, formatNumber, paymentMethodLabel,
} from '../utils/format.js';
import { displayName } from '../utils/userDisplay.js';

export async function renderSalesDashboardPage(root, auth) {
  renderSalesShell(root, auth, `
    <section class="dashboard-hero">
      <div class="dashboard-hero__copy">
        <p class="eyebrow eyebrow--light">Tổng quan bán hàng</p>
        <h2>Xin chào, <span id="hero-name"></span></h2>
        <p>Theo dõi doanh thu hôm nay (giờ Việt Nam), hóa đơn hoàn tất và các yêu cầu bán cần đối soát.</p>
      </div>
      <div class="dashboard-date" id="sales-retrieved-at">Đang tải…</div>
    </section>

    <div style="display:flex;justify-content:flex-end;gap:10px;margin-top:16px">
      <button type="button" class="button button--ghost button--sm" id="sales-dash-refresh">Làm mới</button>
      <a class="button button--primary button--sm" href="/sales/orders" data-link>+ Bán hàng tại quầy</a>
    </div>
    <div class="form-alert" id="sales-dash-err" role="alert" hidden></div>

    <section class="module-grid">
      <div class="module-card" style="cursor:default"><span>Doanh thu hôm nay</span><strong id="sd-rev">—</strong></div>
      <a class="module-card" href="/sales/order-history" data-link><span>Hóa đơn hôm nay</span><strong id="sd-inv">—</strong></a>
      <a class="module-card" href="/sales/orders" data-link><span>Sản phẩm đang kinh doanh</span><strong id="sd-pro">—</strong></a>
      <a class="module-card" href="/sales/customers" data-link><span>Hồ sơ khách hàng</span><strong id="sd-cus">—</strong></a>
      <a class="module-card" href="/sales/reconciliation" data-link><span>Yêu cầu chờ đối soát / xử lý</span><strong id="sd-rec">—</strong></a>
    </section>

    <section class="dashboard-panel" style="margin-top:20px;padding:20px">
      <h3 style="margin:0 0 12px">Hóa đơn hoàn tất gần đây</h3>
      <div id="sd-recent-wrap"></div>
    </section>
  `, { active: 'Tổng quan', eyebrow: 'Nhân Viên Bán Hàng' });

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
      retrievedEl.textContent = `Truy xuất lúc: ${formatDateTime(d.retrievedAt)}`;

      const recent = d.recentInvoices || [];
      if (!recent.length) {
        recentWrap.innerHTML = '<div class="empty-state">Chưa có hóa đơn hoàn tất nào.</div>';
        return;
      }
      recentWrap.innerHTML = `
        <table class="data-table">
          <thead><tr><th>Mã hóa đơn</th><th>Mã đơn</th><th>Khách hàng</th><th>Thanh toán</th><th>Tổng tiền</th><th>Thời gian lập</th></tr></thead>
          <tbody>
            ${recent.map((r) => `
              <tr>
                <td><span class="mono-code">${escapeHtml(r.invoiceCode)}</span></td>
                <td><span class="mono-code">${escapeHtml(r.orderCode)}</span></td>
                <td>${escapeHtml(r.customerName)}</td>
                <td>${paymentMethodLabel(r.paymentMethod)}</td>
                <td><strong>${formatCurrency(r.totalAmount)}</strong></td>
                <td>${formatDateTime(r.issuedAt)}</td>
              </tr>`).join('')}
          </tbody>
        </table>`;
    } catch (error) {
      ids.forEach((sel) => { root.querySelector(sel).textContent = 'Lỗi'; });
      retrievedEl.textContent = 'Không thể tải';
      errBox.textContent = error.message || 'Không thể tải tổng quan bán hàng.';
      errBox.hidden = false;
    }
  }

  root.querySelector('#sales-dash-refresh').addEventListener('click', load);
  await load();
}
