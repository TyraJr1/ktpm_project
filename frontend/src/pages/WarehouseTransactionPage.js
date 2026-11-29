import {
  listStockMovements, listWarehouseOperations, lookupWarehouseOperation,
} from '../api/client.js';
import { renderWarehouseShell } from '../components/WarehouseShell.js';
import {
  bindPagination, escapeHtml, formatDateTime, movementTypeLabel, renderPaginationHtml,
} from '../utils/format.js';

export async function renderWarehouseTransactionPage(root, auth) {
  const initialOpId = new URLSearchParams(window.location.search).get('op') || '';

  renderWarehouseShell(root, auth, `
    <div class="admin-page__heading">
      <div>
        <h2>Lịch sử biến động &amp; Xác minh yêu cầu kho</h2>
        <p>Lịch sử biến động chỉ đọc (UC-KHO06) và công cụ xác minh kết quả yêu cầu kho sau mất kết nối (UC-KHO07).</p>
      </div>
      <div style="display:flex;gap:8px">
        <a class="button button--ghost button--sm" href="/warehouse/audit" data-link>Kiểm kê &amp; Điều chỉnh</a>
        <a class="button button--primary button--sm" href="/warehouse/receipts" data-link>Phiếu nhập hàng</a>
      </div>
    </div>

    <section class="data-editor" style="margin-bottom:20px">
      <h3 style="margin:0 0 10px">Xác minh kết quả yêu cầu kho (UC-KHO07)</h3>
      <form id="op-lookup-form" style="display:flex;gap:10px;flex-wrap:wrap">
        <input id="op-id-input" value="${escapeHtml(initialOpId)}" placeholder="Nhập mã yêu cầu thao tác (UUID)…" style="flex:1;min-width:260px" />
        <button type="submit" class="button button--primary button--sm">Kiểm tra kết quả yêu cầu</button>
        <button type="button" class="button button--ghost button--sm" id="op-recent-toggle">Xem yêu cầu gần đây</button>
      </form>
      <div class="form-alert" id="op-err" hidden style="margin-top:10px"></div>
      <div id="op-result-box" hidden style="margin-top:14px"></div>
      <div id="op-recent-box" hidden style="margin-top:14px"></div>
    </section>

    <form class="data-filter" id="wh-tx-filter">
      <input id="tx-q" placeholder="Tìm mã SP, tên SP hoặc mã thao tác…" />
      <select id="tx-type">
        <option value="">Tất cả loại biến động</option>
        <option value="IMPORT">Nhập kho (IMPORT)</option>
        <option value="EXPORT">Xuất kho (EXPORT)</option>
        <option value="SALE">Xuất bán (SALE)</option>
        <option value="ADJUSTMENT">Điều chỉnh kiểm kê (ADJUSTMENT)</option>
      </select>
      <input id="tx-from" type="date" title="Từ ngày (VN)" />
      <input id="tx-to" type="date" title="Đến ngày (VN)" />
      <button type="submit" class="button button--ghost">Tra cứu</button>
      <button type="button" class="button button--ghost" id="tx-reset">Tất cả</button>
    </form>

    <div class="form-alert" id="tx-err" role="alert" hidden></div>
    <div class="data-panel"><div id="tx-wrap"></div></div>
  `, { active: 'Lịch sử & Đối soát kho', eyebrow: 'Nhân Viên Kho' });

  const opErr = root.querySelector('#op-err');
  const opResultBox = root.querySelector('#op-result-box');
  const opRecentBox = root.querySelector('#op-recent-box');
  const txErr = root.querySelector('#tx-err');
  const txWrap = root.querySelector('#tx-wrap');

  async function lookupOp(opId) {
    opErr.hidden = true;
    opResultBox.hidden = false;
    opResultBox.innerHTML = '<div class="empty-state">Đang kiểm tra kết quả yêu cầu…</div>';
    try {
      const res = await lookupWarehouseOperation(opId);
      const cls = res.status === 'SUCCEEDED'
        ? 'notice-box--success'
        : (res.status === 'FAILED_NO_COMMIT' ? 'notice-box--info' : 'notice-box--warn');
      opResultBox.innerHTML = `
        <div class="notice-box ${cls}">
          <strong>Trạng thái: ${escapeHtml(res.status)}</strong> (${escapeHtml(res.operationType)})<br/>
          ${escapeHtml(res.guidance)}<br/>
          <small>Người gửi: ${escapeHtml(res.actorName)} · Tiếp nhận: ${formatDateTime(res.createdAt)} · Cập nhật: ${formatDateTime(res.updatedAt)}${res.errorCode ? ` · Mã lỗi: ${escapeHtml(res.errorCode)}` : ''}</small>
        </div>
        ${res.receipt ? `<p style="font-size:.78rem">Phiếu nhập liên quan: <span class="mono-code">${escapeHtml(res.receipt.receiptCode)}</span> (${escapeHtml(res.receipt.status)})</p>` : ''}
        ${(res.movements || []).length ? `
          <table class="data-table">
            <thead><tr><th>Mã SP</th><th>Loại</th><th>Biến động</th><th>Tồn trước → sau</th><th>Mốc</th></tr></thead>
            <tbody>
              ${res.movements.map((m) => `
                <tr>
                  <td><span class="mono-code">${escapeHtml(m.productCode)}</span></td>
                  <td>${movementTypeLabel(m.movementType)}</td>
                  <td><strong>${m.quantityChange > 0 ? `+${m.quantityChange}` : m.quantityChange}</strong></td>
                  <td>${m.stockBefore} → <strong>${m.stockAfter}</strong></td>
                  <td>v${m.stockVersionAfter}</td>
                </tr>`).join('')}
            </tbody>
          </table>` : ''}`;
    } catch (e) {
      opResultBox.hidden = true;
      opErr.textContent = e.message;
      opErr.hidden = false;
    }
  }

  root.querySelector('#op-lookup-form').addEventListener('submit', (e) => {
    e.preventDefault();
    const id = root.querySelector('#op-id-input').value.trim();
    if (id) lookupOp(id);
  });

  root.querySelector('#op-recent-toggle').addEventListener('click', async () => {
    opRecentBox.hidden = !opRecentBox.hidden;
    if (opRecentBox.hidden) return;
    opRecentBox.innerHTML = '<div class="empty-state">Đang tải yêu cầu kho gần đây…</div>';
    try {
      const res = await listWarehouseOperations({ page: 0, size: 10 });
      const rows = res.content || [];
      if (!rows.length) {
        opRecentBox.innerHTML = '<div class="empty-state">Chưa có yêu cầu thao tác kho nào.</div>';
        return;
      }
      opRecentBox.innerHTML = `
        <table class="data-table">
          <thead><tr><th>Mã yêu cầu</th><th>Loại</th><th>Trạng thái</th><th>Thời gian</th><th></th></tr></thead>
          <tbody>
            ${rows.map((r) => `
              <tr>
                <td><span class="mono-code">${escapeHtml(r.operationRequestId)}</span></td>
                <td>${escapeHtml(r.operationType)}</td>
                <td><strong>${escapeHtml(r.status)}</strong></td>
                <td>${formatDateTime(r.createdAt)}</td>
                <td><button type="button" class="table-action" data-pick-op="${escapeHtml(r.operationRequestId)}">Xem</button></td>
              </tr>`).join('')}
          </tbody>
        </table>`;
      opRecentBox.querySelectorAll('[data-pick-op]').forEach((b) => b.addEventListener('click', () => {
        root.querySelector('#op-id-input').value = b.dataset.pickOp;
        lookupOp(b.dataset.pickOp);
      }));
    } catch (e) {
      opRecentBox.innerHTML = '';
      opErr.textContent = e.message;
      opErr.hidden = false;
    }
  });

  async function loadMovements(page = 0) {
    txErr.hidden = true;
    txWrap.innerHTML = '<div class="empty-state">Đang tải lịch sử biến động kho…</div>';
    try {
      const res = await listStockMovements({
        query: root.querySelector('#tx-q').value.trim(),
        movementType: root.querySelector('#tx-type').value,
        fromDate: root.querySelector('#tx-from').value,
        toDate: root.querySelector('#tx-to').value,
        page,
        size: 20,
      });
      const rows = res.content || [];
      if (!rows.length) {
        txWrap.innerHTML = '<div class="empty-state">Không có biến động tồn kho nào phù hợp bộ lọc.</div>';
        return;
      }
      txWrap.innerHTML = `
        <table class="data-table">
          <thead><tr><th>Thời gian (VN)</th><th>Sản phẩm</th><th>Loại</th><th>Tồn trước</th><th>Biến động</th><th>Tồn sau</th><th>Chứng từ / Lý do</th><th>Người thực hiện</th></tr></thead>
          <tbody>
            ${rows.map((m) => `
              <tr>
                <td>${formatDateTime(m.createdAt)}</td>
                <td><span class="mono-code">${escapeHtml(m.productCode)}</span> ${escapeHtml(m.productName)}${m.productStatus === 'INACTIVE' ? ' <small>(Ngừng bán)</small>' : ''}</td>
                <td>${movementTypeLabel(m.movementType)}</td>
                <td>${m.stockBefore}</td>
                <td><strong>${m.quantityChange > 0 ? `+${m.quantityChange}` : m.quantityChange}</strong></td>
                <td><strong>${m.stockAfter}</strong> <small>(v${m.stockVersionAfter})</small>${m.formulaAnomaly ? ' <span class="badge badge--danger">Bất thường công thức</span>' : ''}</td>
                <td><small>${escapeHtml(m.receiptCode || m.orderCode || m.reason || '—')}<br/>Op: <span class="mono-code">${escapeHtml(m.operationRequestId)}</span></small></td>
                <td>${escapeHtml(m.performedByName)}</td>
              </tr>`).join('')}
          </tbody>
        </table>
        ${renderPaginationHtml(res, 'whtx')}`;
      bindPagination(txWrap, (p) => loadMovements(p));
    } catch (e) {
      txWrap.innerHTML = '';
      txErr.textContent = e.message;
      txErr.hidden = false;
    }
  }

  root.querySelector('#wh-tx-filter').addEventListener('submit', (e) => { e.preventDefault(); loadMovements(0); });
  root.querySelector('#tx-reset').addEventListener('click', () => {
    root.querySelector('#tx-q').value = '';
    root.querySelector('#tx-type').value = '';
    root.querySelector('#tx-from').value = '';
    root.querySelector('#tx-to').value = '';
    loadMovements(0);
  });

  if (initialOpId) await lookupOp(initialOpId);
  await loadMovements(0);
}
