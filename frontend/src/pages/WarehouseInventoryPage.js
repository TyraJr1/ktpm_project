import {
  createStockOutbound, listWarehouseCategories, listWarehouseProducts,
} from '../api/client.js';
import { renderWarehouseShell } from '../components/WarehouseShell.js';
import {
  bindPagination, escapeHtml, formatDateTime, newOperationId,
  renderPaginationHtml, stockAlertBadge,
} from '../utils/format.js';
import { renderProductMedia } from '../utils/productImage.js';

export async function renderWarehouseInventoryPage(root, auth) {
  renderWarehouseShell(root, auth, `
    <div class="admin-page__heading">
      <div>
        <h2>Tồn kho &amp; Xuất kho ngoài bán hàng</h2>
        <p>Theo dõi tồn hiện tại (gồm cả sản phẩm ngừng kinh doanh). Xuất kho ngoài bán hàng giảm tồn có kiểm tra tồn thực tế và lý do 1–500 ký tự.</p>
      </div>
      <span class="mono-code" id="wh-inv-time">—</span>
    </div>

    <div class="data-editor" id="wh-out-box" hidden>
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
        <h3 style="margin:0" id="wh-out-title">Xuất kho ngoài nghiệp vụ bán hàng (UC-KHO04)</h3>
        <span class="mono-code" id="wh-out-opid"></span>
      </div>
      <form id="wh-out-form" novalidate>
        <input type="hidden" id="wh-out-pro-id" />
        <input type="hidden" id="wh-out-cur-stock" />
        <div class="editor-grid editor-grid--three">
          <label>Sản phẩm<input id="wh-out-pro-label" disabled /></label>
          <label>Tồn hiện tại<input id="wh-out-stock-ro" disabled /></label>
          <label>Tồn dự kiến sau xuất<input id="wh-out-after-ro" disabled /></label>
          <label>Số lượng xuất (nguyên dương) *<input id="wh-out-qty" type="number" min="1" step="1" value="1" required /></label>
          <label style="grid-column:span 2">Lý do xuất kho (hỏng, tiêu hủy, trả NCC — 1–500 ký tự) *<input id="wh-out-reason" maxlength="500" required placeholder="VD: Hư hỏng do ẩm ướt, tách riêng tiêu hủy" /></label>
        </div>
        <div class="form-alert" id="wh-out-err" hidden></div>
        <div class="editor-actions">
          <button type="submit" class="button button--primary" id="wh-out-confirm">Xác nhận xuất kho</button>
          <button type="button" class="button button--ghost" id="wh-out-cancel">Dừng / Hủy</button>
        </div>
      </form>
    </div>

    <form class="data-filter" id="wh-inv-filter" style="grid-template-columns:1fr 160px 160px 160px auto">
      <input id="wh-inv-q" placeholder="Tìm theo mã hoặc tên sản phẩm…" />
      <select id="wh-inv-cat"><option value="">Tất cả danh mục</option></select>
      <select id="wh-inv-status">
        <option value="">Mọi trạng thái</option>
        <option value="ACTIVE">Đang kinh doanh</option>
        <option value="INACTIVE">Ngừng kinh doanh</option>
      </select>
      <select id="wh-inv-alert">
        <option value="">Mọi cảnh báo</option>
        <option value="OUT_OF_STOCK">Hết hàng (= 0)</option>
        <option value="LOW_STOCK">Sắp hết (1–10)</option>
        <option value="NORMAL">Bình thường (&gt; 10)</option>
        <option value="ANOMALY">Bất thường (&lt; 0)</option>
      </select>
      <button type="submit" class="button button--ghost">Lọc</button>
    </form>

    <div class="form-alert" id="wh-inv-err" role="alert" hidden></div>
    <div class="notice-box notice-box--success" id="wh-inv-notice" hidden></div>
    <div class="data-panel"><div id="wh-inv-wrap"></div></div>
  `, { active: 'Tồn kho & Xuất kho', eyebrow: 'Nhân Viên Kho' });

  let currentPage = 0;
  let lastRows = [];
  let outboundOpId = newOperationId();

  const outBox = root.querySelector('#wh-out-box');
  const outErr = root.querySelector('#wh-out-err');
  const errBox = root.querySelector('#wh-inv-err');
  const noticeBox = root.querySelector('#wh-inv-notice');
  const wrap = root.querySelector('#wh-inv-wrap');
  const timeEl = root.querySelector('#wh-inv-time');

  const updateExpectedStock = () => {
    const cur = Number(root.querySelector('#wh-out-cur-stock').value || 0);
    const qty = Number(root.querySelector('#wh-out-qty').value || 0);
    const after = cur - qty;
    root.querySelector('#wh-out-after-ro').value = Number.isFinite(after) ? String(after) : '—';
  };

  root.querySelector('#wh-out-qty').addEventListener('input', updateExpectedStock);

  const openOutbound = (p) => {
    outboundOpId = newOperationId();
    outErr.hidden = true;
    root.querySelector('#wh-out-opid').textContent = `Mã thao tác: ${outboundOpId}`;
    root.querySelector('#wh-out-pro-id').value = String(p.id);
    root.querySelector('#wh-out-cur-stock').value = String(p.stockQuantity);
    root.querySelector('#wh-out-pro-label').value = `${p.code} — ${p.name} (${p.unit})${p.status === 'INACTIVE' ? ' [Ngừng bán]' : ''}`;
    root.querySelector('#wh-out-stock-ro').value = String(p.stockQuantity);
    root.querySelector('#wh-out-qty').value = '1';
    root.querySelector('#wh-out-qty').max = String(p.stockQuantity);
    root.querySelector('#wh-out-reason').value = '';
    updateExpectedStock();
    outBox.hidden = false;
  };

  async function loadCategories() {
    try {
      const cats = await listWarehouseCategories();
      root.querySelector('#wh-inv-cat').innerHTML = '<option value="">Tất cả danh mục</option>'
        + (cats || []).map((c) => `<option value="${c.id}">${escapeHtml(c.name)}</option>`).join('');
    } catch {
      // ignore
    }
  }

  async function load(page = 0) {
    currentPage = page;
    errBox.hidden = true;
    wrap.innerHTML = '<div class="empty-state">Đang tải tồn kho…</div>';
    try {
      const res = await listWarehouseProducts({
        query: root.querySelector('#wh-inv-q').value.trim(),
        categoryId: root.querySelector('#wh-inv-cat').value,
        status: root.querySelector('#wh-inv-status').value,
        alertLevel: root.querySelector('#wh-inv-alert').value,
        page,
        size: 20,
      });
      timeEl.textContent = `Truy xuất lúc: ${formatDateTime(new Date().toISOString())}`;
      lastRows = res.content || [];
      if (!lastRows.length) {
        wrap.innerHTML = '<div class="empty-state">Không có sản phẩm nào phù hợp điều kiện lọc.</div>';
        return;
      }
      wrap.innerHTML = `
        <table class="data-table">
          <thead><tr><th>Mã SP</th><th>Sản phẩm</th><th>Danh mục</th><th>ĐVT</th><th>Tồn hiện tại</th><th>Mốc biến động</th><th>Trạng thái SP</th><th>Cảnh báo</th><th>Thao tác</th></tr></thead>
          <tbody>
            ${lastRows.map((p) => `
              <tr>
                <td><span class="mono-code">${escapeHtml(p.code)}</span></td>
                <td>${renderProductMedia(p.imagePath, p.name, '', 'sm')}</td>
                <td>${escapeHtml(p.categoryName)}</td>
                <td>${escapeHtml(p.unit)}</td>
                <td><strong>${p.stockQuantity}</strong></td>
                <td>v${p.stockVersion}</td>
                <td><span class="data-status ${p.status === 'ACTIVE' ? 'is-active' : 'is-inactive'}">${p.status === 'ACTIVE' ? 'Kinh doanh' : 'Ngừng bán'}</span></td>
                <td>${stockAlertBadge(p.stockQuantity, p.alertLevel)}</td>
                <td>
                  <div class="table-actions">
                    <button type="button" class="table-action" data-out="${p.id}" ${p.stockQuantity <= 0 ? 'disabled' : ''}>Xuất kho</button>
                    <a class="table-action" href="/warehouse/audit?productId=${p.id}" data-link>Kiểm kê</a>
                  </div>
                </td>
              </tr>`).join('')}
          </tbody>
        </table>
        ${renderPaginationHtml(res, 'whinv')}`;
      bindPagination(wrap, (p) => load(p));
      wrap.querySelectorAll('[data-out]').forEach((b) => b.addEventListener('click', () => {
        const p = lastRows.find((x) => x.id === Number(b.dataset.out));
        if (p) openOutbound(p);
      }));
    } catch (e) {
      wrap.innerHTML = '';
      errBox.textContent = e.message;
      errBox.hidden = false;
    }
  }

  root.querySelector('#wh-out-cancel').addEventListener('click', () => { outBox.hidden = true; });
  root.querySelector('#wh-inv-filter').addEventListener('submit', (e) => { e.preventDefault(); load(0); });

  root.querySelector('#wh-out-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    outErr.hidden = true;
    const productId = Number(root.querySelector('#wh-out-pro-id').value);
    const quantity = Number(root.querySelector('#wh-out-qty').value);
    const reason = root.querySelector('#wh-out-reason').value.trim();
    const btn = root.querySelector('#wh-out-confirm');
    btn.disabled = true;
    try {
      const m = await createStockOutbound({ productId, quantity, reason }, outboundOpId);
      outBox.hidden = true;
      noticeBox.innerHTML = `Xuất kho thành công (${escapeHtml(m.productCode)}: ${m.stockBefore} → <strong>${m.stockAfter}</strong>). Mã thao tác: <span class="mono-code">${escapeHtml(outboundOpId)}</span>`;
      noticeBox.hidden = false;
      await load(currentPage);
    } catch (err) {
      outErr.innerHTML = `${escapeHtml(err.message)} <a href="/warehouse/transactions?op=${encodeURIComponent(outboundOpId)}" data-link style="font-weight:700;margin-left:8px">Xác minh mã thao tác →</a>`;
      outErr.hidden = false;
    } finally {
      btn.disabled = false;
    }
  });

  await loadCategories();
  await load(0);
}
