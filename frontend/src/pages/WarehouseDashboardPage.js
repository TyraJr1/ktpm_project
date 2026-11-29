import { getWarehouseDashboard } from '../api/client.js';
import { renderWarehouseShell } from '../components/WarehouseShell.js';
import {
  escapeHtml, formatDateTime, formatNumber, movementTypeLabel,
} from '../utils/format.js';
import { displayName } from '../utils/userDisplay.js';

export async function renderWarehouseDashboardPage(root, auth) {
  renderWarehouseShell(root, auth, `
    <section class="dashboard-hero">
      <div class="dashboard-hero__copy">
        <p class="eyebrow eyebrow--light">Tổng quan kho hàng</p>
        <h2>Xin chào, <span id="wh-hero-name"></span></h2>
        <p>Theo dõi lượng tồn hiện tại, cảnh báo hết hàng/sắp hết, phiếu nhập đang chờ và các biến động kho mới nhất.</p>
      </div>
      <div class="dashboard-date" id="wh-retrieved-at">Đang tải…</div>
    </section>

    <div style="display:flex;justify-content:flex-end;gap:10px;margin-top:16px">
      <button type="button" class="button button--ghost button--sm" id="wh-dash-refresh">Làm mới</button>
      <a class="button button--primary button--sm" href="/warehouse/receipts" data-link>Quản lý phiếu nhập</a>
    </div>
    <div class="form-alert" id="wh-dash-err" role="alert" hidden></div>
    <div class="notice-box notice-box--warn" id="wh-dash-anomaly" hidden></div>

    <section class="module-grid">
      <a class="module-card" href="/warehouse/inventory" data-link><span>Tổng số sản phẩm</span><strong id="wh-total-pro">—</strong></a>
      <a class="module-card" href="/warehouse/inventory" data-link><span>Tổng lượng tồn hiện tại</span><strong id="wh-total-qty">—</strong></a>
      <a class="module-card" href="/warehouse/inventory" data-link><span>Sản phẩm hết hàng (= 0)</span><strong id="wh-out">—</strong></a>
      <a class="module-card" href="/warehouse/inventory" data-link><span>Sản phẩm sắp hết (1–10)</span><strong id="wh-low">—</strong></a>
      <a class="module-card" href="/warehouse/receipts" data-link><span>Phiếu nhập chờ xác nhận</span><strong id="wh-pending">—</strong></a>
    </section>

    <section class="dashboard-panel" style="margin-top:20px;padding:20px">
      <h3 style="margin:0 0 12px">Biến động tồn kho gần đây (KHO_BM06)</h3>
      <div id="wh-recent-wrap"></div>
    </section>
  `, { active: 'Tổng quan kho', eyebrow: 'Nhân Viên Kho' });

  root.querySelector('#wh-hero-name').textContent = displayName(auth);
  const errBox = root.querySelector('#wh-dash-err');
  const anomalyBox = root.querySelector('#wh-dash-anomaly');
  const retrievedEl = root.querySelector('#wh-retrieved-at');
  const recentWrap = root.querySelector('#wh-recent-wrap');
  const kpiIds = ['#wh-total-pro', '#wh-total-qty', '#wh-out', '#wh-low', '#wh-pending'];

  async function load() {
    errBox.hidden = true;
    anomalyBox.hidden = true;
    try {
      const d = await getWarehouseDashboard();
      root.querySelector('#wh-total-pro').textContent = formatNumber(d.totalProducts);
      root.querySelector('#wh-total-qty').textContent = formatNumber(d.totalStockQuantity);
      root.querySelector('#wh-out').textContent = formatNumber(d.outOfStockCount);
      root.querySelector('#wh-low').textContent = formatNumber(d.lowStockCount);
      root.querySelector('#wh-pending').textContent = formatNumber(d.pendingReceiptCount);
      retrievedEl.textContent = `Thời điểm truy xuất: ${formatDateTime(d.retrievedAt)}`;
      if (d.anomalyStockCount > 0) {
        anomalyBox.hidden = false;
        anomalyBox.innerHTML = `Cảnh báo: Phát hiện <strong>${d.anomalyStockCount}</strong> sản phẩm có tồn kho âm bất thường. Cần kiểm kê ngay!`;
      }
      const rows = d.recentMovements || [];
      if (!rows.length) {
        recentWrap.innerHTML = '<div class="empty-state">Chưa có biến động tồn kho nào được ghi nhận.</div>';
        return;
      }
      recentWrap.innerHTML = `
        <table class="data-table">
          <thead><tr><th>Thời gian (VN)</th><th>Mã SP</th><th>Loại biến động</th><th>Biến động</th><th>Tồn trước → sau</th><th>Người thực hiện</th></tr></thead>
          <tbody>
            ${rows.map((m) => `
              <tr>
                <td>${formatDateTime(m.createdAt)}</td>
                <td><span class="mono-code">${escapeHtml(m.productCode)}</span> ${escapeHtml(m.productName)}</td>
                <td>${movementTypeLabel(m.movementType)}</td>
                <td><strong>${m.quantityChange > 0 ? `+${m.quantityChange}` : m.quantityChange}</strong></td>
                <td>${m.stockBefore} → <strong>${m.stockAfter}</strong></td>
                <td>${escapeHtml(m.performedByName)}</td>
              </tr>`).join('')}
          </tbody>
        </table>`;
    } catch (error) {
      kpiIds.forEach((s) => { root.querySelector(s).textContent = 'Lỗi'; });
      retrievedEl.textContent = 'Không thể truy xuất';
      errBox.textContent = error.message || 'Không thể tải tổng quan kho.';
      errBox.hidden = false;
    }
  }

  root.querySelector('#wh-dash-refresh').addEventListener('click', load);
  await load();
}
