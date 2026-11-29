import { getAdminDashboard } from '../api/client.js';
import { renderShell } from '../components/AppShell.js';
import { escapeHtml, formatDateTime, formatNumber } from '../utils/format.js';
import { displayName } from '../utils/userDisplay.js';

export async function renderAdminDashboardPage(root, auth) {
  renderShell(root, auth, `
    <section class="dashboard-hero">
      <div class="dashboard-hero__copy">
        <p class="eyebrow eyebrow--light">Tổng quan quản trị</p>
        <h2>Xin chào, <span id="hero-name"></span></h2>
        <p>Theo dõi nhanh quy mô danh mục, tài khoản, tổng lượng tồn hiện hành và hóa đơn hoàn tất toàn cửa hàng.</p>
      </div>
      <div class="dashboard-date" id="dashboard-retrieved-at">Đang tải số liệu…</div>
    </section>

    <div style="display:flex;justify-content:flex-end;margin-top:16px">
      <button type="button" class="button button--ghost button--sm" id="dash-refresh">Làm mới số liệu</button>
    </div>
    <div class="form-alert" id="dash-error" role="alert" hidden></div>
    <div class="notice-box notice-box--warn" id="dash-anomaly" hidden></div>

    <section class="module-grid" aria-label="Chỉ tiêu tổng quan quản trị">
      <a class="module-card" href="/admin/categories" data-link><span>Tổng danh mục</span><strong id="kpi-cat">—</strong></a>
      <a class="module-card" href="/admin/products" data-link><span>Tổng sản phẩm</span><strong id="kpi-pro">—</strong></a>
      <a class="module-card" href="/admin/suppliers" data-link><span>Tổng nhà cung cấp</span><strong id="kpi-sup">—</strong></a>
      <a class="module-card" href="/admin/accounts" data-link><span>Tổng tài khoản</span><strong id="kpi-acc">—</strong></a>
      <a class="module-card" href="/admin/inventory" data-link><span>Tổng lượng tồn hiện tại</span><strong id="kpi-stock">—</strong></a>
      <a class="module-card" href="/admin/invoices" data-link><span>Tổng hóa đơn hoàn tất</span><strong id="kpi-inv">—</strong></a>
    </section>

    <section class="dashboard-panel dashboard-guidance">
      <h3>Truy cập nhanh báo cáo quản trị</h3>
      <p>Kiểm tra doanh thu theo kỳ (giờ Việt Nam), sản phẩm bán chạy và cảnh báo tồn kho hiện tại.</p>
      <a class="button button--primary" href="/admin/reports" data-link>Mở Báo cáo quản trị</a>
    </section>
  `, { active: 'Tổng quan', eyebrow: 'Bảng điều khiển Quản lý' });

  root.querySelector('#hero-name').textContent = displayName(auth);
  const errBox = root.querySelector('#dash-error');
  const anomalyBox = root.querySelector('#dash-anomaly');
  const retrievedEl = root.querySelector('#dashboard-retrieved-at');
  const kpis = {
    cat: root.querySelector('#kpi-cat'),
    pro: root.querySelector('#kpi-pro'),
    sup: root.querySelector('#kpi-sup'),
    acc: root.querySelector('#kpi-acc'),
    stock: root.querySelector('#kpi-stock'),
    inv: root.querySelector('#kpi-inv'),
  };

  async function loadDashboard() {
    errBox.hidden = true;
    anomalyBox.hidden = true;
    try {
      const data = await getAdminDashboard();
      kpis.cat.textContent = formatNumber(data.totalCategories);
      kpis.pro.textContent = formatNumber(data.totalProducts);
      kpis.sup.textContent = formatNumber(data.totalSuppliers);
      kpis.acc.textContent = formatNumber(data.totalAccounts);
      kpis.stock.textContent = formatNumber(data.totalStockQuantity);
      kpis.inv.textContent = formatNumber(data.totalCompletedInvoices);
      retrievedEl.textContent = `Thời điểm truy xuất: ${formatDateTime(data.retrievedAt)}`;
      if (data.stockAnomalyCount > 0) {
        anomalyBox.hidden = false;
        anomalyBox.innerHTML = `Cảnh báo: Có <strong>${escapeHtml(data.stockAnomalyCount)}</strong> sản phẩm có tồn kho bất thường (&lt; 0). Cần phối hợp Nhân viên kho kiểm kê.`;
      }
    } catch (error) {
      Object.values(kpis).forEach((el) => { el.textContent = 'Lỗi'; });
      retrievedEl.textContent = 'Không thể truy xuất';
      errBox.textContent = error.message || 'Không thể tải dữ liệu tổng quan.';
      errBox.hidden = false;
    }
  }

  root.querySelector('#dash-refresh').addEventListener('click', loadDashboard);
  await loadDashboard();
}
