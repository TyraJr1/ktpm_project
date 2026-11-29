import {
  checkStockAudit, createStockAdjustment, getAuditCheckpoint, listWarehouseProducts,
} from '../api/client.js';
import { renderWarehouseShell } from '../components/WarehouseShell.js';
import { escapeHtml, formatDateTime, newOperationId } from '../utils/format.js';

export async function renderWarehouseAuditPage(root, auth) {
  const initialProductId = new URLSearchParams(window.location.search).get('productId') || '';

  renderWarehouseShell(root, auth, `
    <div class="admin-page__heading">
      <div>
        <h2>Kiểm kê &amp; Điều chỉnh tồn kho (UC-KHO05)</h2>
        <p>Mỗi lượt kiểm kê áp dụng cho 1 sản phẩm theo định danh mốc biến động (stockVersion). Nếu mốc thay đổi (kể cả tồn trở về số cũ), phải lấy mốc mới và đếm lại.</p>
      </div>
    </div>

    <div class="data-editor">
      <div class="editor-grid">
        <label>Chọn sản phẩm cần kiểm kê (gồm cả ngừng bán)<select id="au-pro"></select></label>
        <div style="display:flex;align-items:flex-end">
          <button type="button" class="button button--primary" id="au-fetch-cp">Lấy mốc kiểm kê hiện tại</button>
        </div>
      </div>
    </div>

    <div class="form-alert" id="au-err" role="alert" hidden></div>
    <div class="notice-box notice-box--success" id="au-notice" hidden></div>

    <div class="invoice-detail" id="au-panel" hidden></div>
  `, { active: 'Kiểm kê & Điều chỉnh', eyebrow: 'Nhân Viên Kho' });

  const errBox = root.querySelector('#au-err');
  const noticeBox = root.querySelector('#au-notice');
  const panel = root.querySelector('#au-panel');
  const proSel = root.querySelector('#au-pro');

  let checkpoint = null;
  let checkResult = null;
  let adjustOpId = newOperationId();

  async function loadProducts() {
    const res = await listWarehouseProducts({ page: 0, size: 100 });
    const list = res.content || [];
    proSel.innerHTML = list.map((p) =>
      `<option value="${p.id}">${escapeHtml(p.code)} — ${escapeHtml(p.name)} (${escapeHtml(p.unit)} · Tồn: ${p.stockQuantity})</option>`
    ).join('');
    if (initialProductId && list.some((p) => String(p.id) === initialProductId)) {
      proSel.value = initialProductId;
    }
  }

  function renderPanel() {
    if (!checkpoint) { panel.hidden = true; return; }
    panel.hidden = false;
    panel.innerHTML = `
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
        <h3 style="margin:0">Mốc kiểm kê: ${escapeHtml(checkpoint.productCode)} — ${escapeHtml(checkpoint.productName)}</h3>
        <span class="mono-code">Mã thao tác: ${adjustOpId}</span>
      </div>
      <div class="invoice-meta" style="display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:12px;margin-bottom:16px">
        <div><small>Tồn hệ thống tại mốc</small><br/><strong style="font-size:1.25rem">${checkpoint.stockQuantity}</strong> ${escapeHtml(checkpoint.unit)}</div>
        <div><small>Định danh mốc (stockVersion)</small><br/><strong style="font-size:1.25rem">v${checkpoint.stockVersion}</strong></div>
        <div><small>Trạng thái SP</small><br/><strong>${checkpoint.productStatus === 'ACTIVE' ? 'Đang kinh doanh' : 'Ngừng bán'}</strong></div>
        <div><small>Thời điểm lấy mốc (VN)</small><br/><strong>${formatDateTime(checkpoint.retrievedAt)}</strong></div>
      </div>

      <div class="notice-box notice-box--info">
        Hướng dẫn: Tạm ngừng di chuyển hàng của mặt hàng này, đếm số lượng thực tế đúng đơn vị tính <strong>${escapeHtml(checkpoint.unit)}</strong> (loại trừ hàng chưa nhập phiếu hoặc hàng đã xuất chờ bàn giao).
      </div>

      <form id="au-check-form">
        <div class="editor-grid">
          <label>Số lượng đếm thực tế (số nguyên ≥ 0) *<input id="au-actual" type="number" min="0" step="1" required value="${checkResult ? checkResult.actualQuantity : checkpoint.stockQuantity}" /></label>
          <div style="display:flex;align-items:flex-end;gap:8px">
            <button type="submit" class="button button--primary button--sm">Kiểm tra mốc &amp; chênh lệch</button>
            <button type="button" class="button button--ghost button--sm" id="au-recount-btn">Kiểm kê lại (lấy mốc mới)</button>
          </div>
        </div>
      </form>

      ${checkResult ? `
        <div class="notice-box ${!checkResult.checkpointValid ? 'badge--danger' : (checkResult.difference === 0 ? 'notice-box--success' : 'notice-box--warn')}" style="margin-top:16px">
          <strong>${!checkResult.checkpointValid ? 'MỐC ĐÃ THAY ĐỔI — BỊ TỪ CHỐI' : (checkResult.difference === 0 ? 'KHỚP TỒN KHO' : `CHÊNH LỆCH: ${checkResult.difference > 0 ? '+' : ''}${checkResult.difference}`)}</strong><br/>
          ${escapeHtml(checkResult.message)}
        </div>
        ${checkResult.checkpointValid ? `
          <form id="au-confirm-form" style="margin-top:12px">
            ${checkResult.requiresReason ? `
              <div class="field">
                <label for="au-reason">Lý do &amp; căn cứ điều chỉnh (bắt buộc 1–500 ký tự) *</label>
                <input id="au-reason" maxlength="500" required placeholder="VD: Đếm lại phát hiện thiếu 1 hộp do hư vỡ" />
              </div>
            ` : ''}
            <button type="submit" class="button button--primary" id="au-submit-adj">
              ${checkResult.difference === 0 ? 'Xác nhận khớp tồn (không ghi biến động)' : `Xác nhận điều chỉnh tồn thành ${checkResult.actualQuantity}`}
            </button>
          </form>
        ` : ''}` : ''}`;

    panel.querySelector('#au-recount-btn').addEventListener('click', fetchCheckpoint);
    panel.querySelector('#au-check-form').addEventListener('submit', async (e) => {
      e.preventDefault();
      errBox.hidden = true;
      const actual = Number(panel.querySelector('#au-actual').value);
      if (!Number.isInteger(actual) || actual < 0) {
        errBox.textContent = 'Số lượng thực tế phải là số nguyên không âm (≥ 0).';
        errBox.hidden = false;
        return;
      }
      try {
        checkResult = await checkStockAudit({
          productId: checkpoint.productId,
          expectedStockVersion: checkpoint.stockVersion,
          expectedStockQuantity: checkpoint.stockQuantity,
          actualQuantity: actual,
        });
        renderPanel();
      } catch (err) {
        errBox.textContent = err.message;
        errBox.hidden = false;
      }
    });

    const confirmForm = panel.querySelector('#au-confirm-form');
    if (confirmForm) {
      confirmForm.addEventListener('submit', async (e) => {
        e.preventDefault();
        errBox.hidden = true;
        const reason = panel.querySelector('#au-reason')?.value.trim() || null;
        if (checkResult.requiresReason && !reason) {
          errBox.textContent = 'Vui lòng nhập lý do điều chỉnh hợp lệ (1–500 ký tự).';
          errBox.hidden = false;
          return;
        }
        const btn = panel.querySelector('#au-submit-adj');
        btn.disabled = true;
        try {
          const res = await createStockAdjustment({
            productId: checkpoint.productId,
            expectedStockVersion: checkpoint.stockVersion,
            expectedStockQuantity: checkpoint.stockQuantity,
            actualQuantity: checkResult.actualQuantity,
            reason,
          }, adjustOpId);
          noticeBox.innerHTML = `${escapeHtml(res.message)} (Tồn mới: <strong>${res.stockAfter}</strong>, mốc v${res.stockVersionAfter}) · <span class="mono-code">${escapeHtml(res.operationRequestId)}</span>`;
          noticeBox.hidden = false;
          checkResult = null;
          adjustOpId = newOperationId();
          await fetchCheckpoint();
        } catch (err) {
          if (err.errorCode === 'STOCK_CHECKPOINT_CHANGED') {
            errBox.innerHTML = `${escapeHtml(err.message)} Hãy nhấn "Kiểm kê lại" để lấy mốc mới.`;
          } else {
            errBox.innerHTML = `${escapeHtml(err.message)} <a href="/warehouse/transactions?op=${encodeURIComponent(adjustOpId)}" data-link style="font-weight:700;margin-left:8px">Xác minh mã thao tác →</a>`;
          }
          errBox.hidden = false;
          btn.disabled = false;
        }
      });
    }
  }

  async function fetchCheckpoint() {
    errBox.hidden = true;
    checkResult = null;
    adjustOpId = newOperationId();
    try {
      checkpoint = await getAuditCheckpoint(Number(proSel.value));
      renderPanel();
    } catch (e) {
      errBox.textContent = e.message;
      errBox.hidden = false;
    }
  }

  root.querySelector('#au-fetch-cp').addEventListener('click', () => {
    noticeBox.hidden = true;
    fetchCheckpoint();
  });

  await loadProducts();
  if (proSel.value) await fetchCheckpoint();
}
