import {
  confirmPurchaseReceipt, createPurchaseReceipt, getPurchaseReceiptDetail,
  listPurchaseReceipts, listWarehouseProducts, listWarehouseSuppliers, updatePurchaseReceipt,
} from '../api/client.js';
import { renderWarehouseShell } from '../components/WarehouseShell.js';
import {
  bindPagination, escapeHtml, formatCurrency, formatDateTime,
  newOperationId, renderPaginationHtml,
} from '../utils/format.js';

export async function renderWarehouseReceiptPage(root, auth) {
  renderWarehouseShell(root, auth, `
    <div class="admin-page__heading">
      <div>
        <h2>Lập, cập nhật &amp; xác nhận phiếu nhập hàng</h2>
        <p>Phiếu mới lưu ở trạng thái Chờ xác nhận (chưa cộng tồn). Chỉ cộng tồn một lần khi xác nhận nhập hàng.</p>
      </div>
      <button type="button" class="button button--primary" id="pr-new-btn">+ Lập phiếu nhập mới</button>
    </div>

    <div class="data-editor" id="pr-editor" hidden>
      <h3 id="pr-editor-title">Lập phiếu nhập hàng mới (lưu tạm PENDING)</h3>
      <form id="pr-form" novalidate>
        <input type="hidden" id="pr-edit-id" />
        <input type="hidden" id="pr-edit-rv" />
        <div class="editor-grid">
          <label>Nhà cung cấp *<select id="pr-sup" required></select></label>
        </div>

        <div class="receipt-picker-grid" style="margin-top:12px">
          <label>Chọn sản phẩm (đang kinh doanh)<select id="pr-pick-pro"></select></label>
          <label>SL nhập (&gt; 0)<input id="pr-pick-qty" type="number" min="1" step="1" value="1" /></label>
          <label>Đơn giá nhập (VNĐ ≥ 0)<input id="pr-pick-cost" type="number" min="0" step="1" value="0" /></label>
          <button type="button" class="button button--ghost" id="pr-add-line">+ Thêm dòng</button>
        </div>

        <div id="pr-lines-wrap" style="margin-top:14px"></div>
        <div style="margin-top:12px;text-align:right;font-size:1.05rem">
          Tổng giá trị phiếu: <strong id="pr-draft-total">0 ₫</strong>
        </div>

        <div class="form-alert" id="pr-form-err" hidden></div>
        <div class="editor-actions">
          <button type="submit" class="button button--primary" id="pr-save-btn">Lưu tạm phiếu chờ xác nhận</button>
          <button type="button" class="button button--ghost" id="pr-cancel-btn">Đóng</button>
        </div>
      </form>
    </div>

    <div class="invoice-detail" id="pr-detail-box" hidden style="margin-bottom:20px"></div>

    <form class="data-filter data-filter--dates" id="pr-filter" style="grid-template-columns:1fr 180px 150px 150px auto">
      <input id="pr-q" placeholder="Tìm theo mã phiếu (PNK-...) hoặc nhà cung cấp…" />
      <select id="pr-status">
        <option value="">Mọi trạng thái</option>
        <option value="PENDING">Chờ xác nhận (PENDING)</option>
        <option value="CONFIRMED">Đã xác nhận (CONFIRMED)</option>
      </select>
      <input id="pr-from" type="date" />
      <input id="pr-to" type="date" />
      <button type="submit" class="button button--ghost">Lọc phiếu</button>
    </form>

    <div class="form-alert" id="pr-err" role="alert" hidden></div>
    <div class="notice-box notice-box--success" id="pr-notice" hidden></div>
    <div class="data-panel"><div id="pr-wrap"></div></div>
  `, { active: 'Phiếu nhập hàng', eyebrow: 'Nhân Viên Kho' });

  let currentPage = 0;
  let formOpId = newOperationId();
  let activeSuppliers = [];
  let activeProducts = [];
  let draftLines = []; // { productId, productCode, productName, unit, quantity, unitCost }

  const editor = root.querySelector('#pr-editor');
  const detailBox = root.querySelector('#pr-detail-box');
  const formErr = root.querySelector('#pr-form-err');
  const errBox = root.querySelector('#pr-err');
  const noticeBox = root.querySelector('#pr-notice');
  const wrap = root.querySelector('#pr-wrap');

  async function loadDropdownData() {
    const [supRes, proRes] = await Promise.all([
      listWarehouseSuppliers({ status: 'ACTIVE', page: 0, size: 100 }),
      listWarehouseProducts({ status: 'ACTIVE', page: 0, size: 100 }),
    ]);
    activeSuppliers = supRes.content || [];
    activeProducts = proRes.content || [];
    root.querySelector('#pr-pick-pro').innerHTML = activeProducts
      .map((p) => `<option value="${p.id}">${escapeHtml(p.code)} — ${escapeHtml(p.name)} (${escapeHtml(p.unit)})</option>`)
      .join('');
  }

  function renderDraftLines() {
    const linesWrap = root.querySelector('#pr-lines-wrap');
    const totalEl = root.querySelector('#pr-draft-total');
    if (!draftLines.length) {
      linesWrap.innerHTML = '<div class="empty-state">Chưa có dòng sản phẩm nào. Chọn sản phẩm ở trên để thêm vào phiếu.</div>';
      totalEl.textContent = formatCurrency(0);
      return;
    }
    let total = 0;
    linesWrap.innerHTML = `
      <table class="data-table">
        <thead><tr><th>Mã SP</th><th>Tên SP</th><th>ĐVT</th><th style="width:95px">SL nhập</th><th style="width:140px">Đơn giá nhập</th><th>Thành tiền</th><th></th></tr></thead>
        <tbody>
          ${draftLines.map((l, idx) => {
            const sub = l.quantity * l.unitCost;
            total += sub;
            return `
              <tr>
                <td><span class="mono-code">${escapeHtml(l.productCode)}</span></td>
                <td>${escapeHtml(l.productName)}</td>
                <td>${escapeHtml(l.unit)}</td>
                <td><input type="number" min="1" step="1" value="${l.quantity}" data-line-qty="${idx}" style="width:76px;padding:6px" /></td>
                <td><input type="number" min="0" step="1" value="${l.unitCost}" data-line-cost="${idx}" style="width:120px;padding:6px" /></td>
                <td><strong>${formatCurrency(sub)}</strong></td>
                <td><button type="button" class="table-action table-action--danger" data-line-rm="${idx}">Xóa</button></td>
              </tr>`;
          }).join('')}
        </tbody>
      </table>`;
    totalEl.textContent = formatCurrency(total);

    linesWrap.querySelectorAll('[data-line-qty]').forEach((inp) => inp.addEventListener('change', () => {
      const val = Number(inp.value);
      const l = draftLines[Number(inp.dataset.lineQty)];
      if (!Number.isInteger(val) || val < 1) {
        formErr.textContent = 'Số lượng nhập phải là số nguyên dương.';
        formErr.hidden = false;
        inp.value = String(l.quantity);
        return;
      }
      l.quantity = val;
      formOpId = newOperationId();
      renderDraftLines();
    }));
    linesWrap.querySelectorAll('[data-line-cost]').forEach((inp) => inp.addEventListener('change', () => {
      const val = Number(inp.value);
      const l = draftLines[Number(inp.dataset.lineCost)];
      if (!Number.isInteger(val) || val < 0) {
        formErr.textContent = 'Đơn giá nhập phải là số nguyên VNĐ không âm.';
        formErr.hidden = false;
        inp.value = String(l.unitCost);
        return;
      }
      l.unitCost = val;
      formOpId = newOperationId();
      renderDraftLines();
    }));
    linesWrap.querySelectorAll('[data-line-rm]').forEach((btn) => btn.addEventListener('click', () => {
      draftLines.splice(Number(btn.dataset.lineRm), 1);
      formOpId = newOperationId();
      renderDraftLines();
    }));
  }

  async function openEditor(existingReceipt = null) {
    formOpId = newOperationId();
    formErr.hidden = true;
    detailBox.hidden = true;
    await loadDropdownData();

    const supSel = root.querySelector('#pr-sup');
    supSel.innerHTML = activeSuppliers.map((s) => `<option value="${s.id}">${escapeHtml(s.code)} — ${escapeHtml(s.name)}</option>`).join('');

    if (existingReceipt) {
      root.querySelector('#pr-editor-title').textContent = `Cập nhật phiếu nhập chờ ${existingReceipt.receiptCode} (Nhà cung cấp cố định)`;
      root.querySelector('#pr-edit-id').value = String(existingReceipt.id);
      root.querySelector('#pr-edit-rv').value = String(existingReceipt.rowVersion);
      if (!activeSuppliers.some((s) => s.id === existingReceipt.supplierId)) {
        supSel.innerHTML += `<option value="${existingReceipt.supplierId}">${escapeHtml(existingReceipt.supplierCode)} — ${escapeHtml(existingReceipt.supplierName)}</option>`;
      }
      supSel.value = String(existingReceipt.supplierId);
      supSel.disabled = true;
      draftLines = (existingReceipt.items || []).map((i) => ({
        productId: i.productId,
        productCode: i.productCode,
        productName: i.productName,
        unit: i.unit,
        quantity: i.quantity,
        unitCost: Number(i.unitCost),
      }));
    } else {
      root.querySelector('#pr-editor-title').textContent = 'Lập phiếu nhập hàng mới (lưu tạm PENDING)';
      root.querySelector('#pr-edit-id').value = '';
      root.querySelector('#pr-edit-rv').value = '';
      supSel.disabled = false;
      draftLines = [];
    }
    renderDraftLines();
    editor.hidden = false;
  }

  async function openDetail(id) {
    errBox.hidden = true;
    editor.hidden = true;
    try {
      const d = await getPurchaseReceiptDetail(id);
      let confirmOpId = newOperationId();
      detailBox.hidden = false;
      const isPending = d.status === 'PENDING';
      detailBox.innerHTML = `
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
          <h3 style="margin:0">Phiếu nhập ${escapeHtml(d.receiptCode)}</h3>
          <div style="display:flex;gap:8px;align-items:center">
            <span class="badge ${isPending ? 'badge--warn' : 'badge--ok'}">${isPending ? 'CHỜ XÁC NHẬN' : 'ĐÃ XÁC NHẬN'}</span>
            <button type="button" class="button button--ghost button--sm" id="pr-detail-close">Đóng</button>
          </div>
        </div>
        <div class="invoice-meta" style="display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:12px;margin-bottom:14px">
          <div><small>Nhà cung cấp</small><br/><strong>${escapeHtml(d.supplierName)} (${escapeHtml(d.supplierCode)})</strong></div>
          <div><small>Người lập / Thời gian</small><br/><strong>${escapeHtml(d.createdByName)}</strong><br/><small>${formatDateTime(d.createdAt)}</small></div>
          <div><small>Xác nhận bởi</small><br/><strong>${escapeHtml(d.confirmedByName || 'Chưa xác nhận')}</strong><br/><small>${d.confirmedAt ? formatDateTime(d.confirmedAt) : '—'}</small></div>
          <div><small>Tổng giá trị phiếu (v${d.rowVersion})</small><br/><strong>${formatCurrency(d.totalAmount)}</strong></div>
        </div>
        <table class="data-table">
          <thead><tr><th>Mã SP</th><th>Tên sản phẩm</th><th>ĐVT</th><th>SL nhập</th><th>Đơn giá nhập</th><th>Thành tiền</th></tr></thead>
          <tbody>
            ${(d.items || []).map((i) => `
              <tr>
                <td><span class="mono-code">${escapeHtml(i.productCode)}</span></td>
                <td>${escapeHtml(i.productName)}</td>
                <td>${escapeHtml(i.unit)}</td>
                <td>${i.quantity}</td>
                <td>${formatCurrency(i.unitCost)}</td>
                <td><strong>${formatCurrency(i.lineTotal)}</strong></td>
              </tr>`).join('')}
          </tbody>
        </table>
        <div style="display:flex;gap:10px;justify-content:flex-end;align-items:center;margin-top:16px">
          ${isPending ? `
            <span class="mono-code">Mã xác nhận: ${confirmOpId}</span>
            <button type="button" class="button button--ghost button--sm" id="pr-edit-draft-btn">Sửa dòng hàng</button>
            <button type="button" class="button button--primary" id="pr-confirm-btn">Xác nhận nhập hàng &amp; tăng tồn kho</button>
          ` : '<span style="color:#647188;font-size:.78rem">Phiếu nhập đã xác nhận chỉ đọc, không thể sửa hoặc xác nhận lại.</span>'}
        </div>`;

      detailBox.querySelector('#pr-detail-close').addEventListener('click', () => { detailBox.hidden = true; });
      if (isPending) {
        detailBox.querySelector('#pr-edit-draft-btn').addEventListener('click', () => openEditor(d));
        detailBox.querySelector('#pr-confirm-btn').addEventListener('click', async () => {
          if (!confirm(`Xác nhận đã kiểm nhận thực tế đầy đủ hàng cho phiếu ${d.receiptCode}? Sau khi xác nhận tồn kho sẽ tăng và phiếu chuyển sang chỉ đọc.`)) return;
          const btn = detailBox.querySelector('#pr-confirm-btn');
          btn.disabled = true;
          try {
            const confirmed = await confirmPurchaseReceipt(d.id, d.rowVersion, confirmOpId);
            noticeBox.innerHTML = `Đã xác nhận phiếu nhập <strong>${escapeHtml(confirmed.receiptCode)}</strong> và cập nhật tồn kho thành công.`;
            noticeBox.hidden = false;
            await openDetail(d.id);
            await load(currentPage);
          } catch (err) {
            errBox.innerHTML = `${escapeHtml(err.message)} <a href="/warehouse/transactions?op=${encodeURIComponent(confirmOpId)}" data-link style="font-weight:700;margin-left:8px">Xác minh mã yêu cầu →</a>`;
            errBox.hidden = false;
            btn.disabled = false;
          }
        });
      }
    } catch (e) {
      errBox.textContent = e.message;
      errBox.hidden = false;
    }
  }

  async function load(page = 0) {
    currentPage = page;
    errBox.hidden = true;
    wrap.innerHTML = '<div class="empty-state">Đang tải danh sách phiếu nhập…</div>';
    try {
      const res = await listPurchaseReceipts({
        query: root.querySelector('#pr-q').value.trim(),
        status: root.querySelector('#pr-status').value,
        fromDate: root.querySelector('#pr-from').value,
        toDate: root.querySelector('#pr-to').value,
        page,
        size: 20,
      });
      const rows = res.content || [];
      if (!rows.length) {
        wrap.innerHTML = '<div class="empty-state">Không tìm thấy phiếu nhập hàng nào phù hợp.</div>';
        return;
      }
      wrap.innerHTML = `
        <table class="data-table">
          <thead><tr><th>Mã phiếu</th><th>Nhà cung cấp</th><th>Ngày lập (VN)</th><th>Người lập</th><th>Tổng giá trị</th><th>Trạng thái</th><th>Thao tác</th></tr></thead>
          <tbody>
            ${rows.map((r) => `
              <tr>
                <td><span class="mono-code">${escapeHtml(r.receiptCode)}</span></td>
                <td><strong>${escapeHtml(r.supplierName)}</strong><br/><small>${escapeHtml(r.supplierCode)}</small></td>
                <td>${formatDateTime(r.createdAt)}</td>
                <td>${escapeHtml(r.createdByName)}</td>
                <td><strong>${formatCurrency(r.totalAmount)}</strong></td>
                <td><span class="badge ${r.status === 'CONFIRMED' ? 'badge--ok' : 'badge--warn'}">${r.status === 'CONFIRMED' ? 'Đã xác nhận' : 'Chờ xác nhận'}</span></td>
                <td><button type="button" class="table-action" data-pr-detail="${r.id}">${r.status === 'PENDING' ? 'Xem / Sửa / Xác nhận' : 'Xem chi tiết'}</button></td>
              </tr>`).join('')}
          </tbody>
        </table>
        ${renderPaginationHtml(res, 'whpr')}`;
      bindPagination(wrap, (p) => load(p));
      wrap.querySelectorAll('[data-pr-detail]').forEach((b) =>
        b.addEventListener('click', () => openDetail(Number(b.dataset.prDetail))));
    } catch (e) {
      wrap.innerHTML = '';
      errBox.textContent = e.message;
      errBox.hidden = false;
    }
  }

  root.querySelector('#pr-new-btn').addEventListener('click', () => openEditor(null));
  root.querySelector('#pr-cancel-btn').addEventListener('click', () => { editor.hidden = true; });
  root.querySelector('#pr-filter').addEventListener('submit', (e) => { e.preventDefault(); load(0); });

  root.querySelector('#pr-add-line').addEventListener('click', () => {
    formErr.hidden = true;
    const pid = Number(root.querySelector('#pr-pick-pro').value);
    const qty = Number(root.querySelector('#pr-pick-qty').value);
    const cost = Number(root.querySelector('#pr-pick-cost').value);
    const p = activeProducts.find((x) => x.id === pid);
    if (!p) { formErr.textContent = 'Vui lòng chọn sản phẩm.'; formErr.hidden = false; return; }
    if (!Number.isInteger(qty) || qty < 1) { formErr.textContent = 'Số lượng nhập phải là số nguyên dương.'; formErr.hidden = false; return; }
    if (!Number.isInteger(cost) || cost < 0) { formErr.textContent = 'Đơn giá nhập phải là số nguyên không âm.'; formErr.hidden = false; return; }

    const existing = draftLines.find((l) => l.productId === pid);
    if (existing) {
      if (existing.unitCost !== cost) {
        formErr.textContent = `Sản phẩm "${p.name}" đã có trên phiếu với đơn giá ${formatCurrency(existing.unitCost)}. Khác đơn giá nhập phải tách thành phiếu nhập riêng.`;
        formErr.hidden = false;
        return;
      }
      existing.quantity += qty;
    } else {
      draftLines.push({
        productId: p.id,
        productCode: p.code,
        productName: p.name,
        unit: p.unit,
        quantity: qty,
        unitCost: cost,
      });
    }
    formOpId = newOperationId();
    renderDraftLines();
  });

  root.querySelector('#pr-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    formErr.hidden = true;
    if (!draftLines.length) {
      formErr.textContent = 'Phiếu nhập phải có ít nhất một dòng sản phẩm.';
      formErr.hidden = false;
      return;
    }
    const editId = root.querySelector('#pr-edit-id').value;
    const editRv = root.querySelector('#pr-edit-rv').value;
    const btn = root.querySelector('#pr-save-btn');
    btn.disabled = true;
    try {
      const items = draftLines.map((l) => ({
        productId: l.productId,
        quantity: l.quantity,
        unitCost: l.unitCost,
      }));
      const saved = editId
        ? await updatePurchaseReceipt(Number(editId), { rowVersion: Number(editRv), items }, formOpId)
        : await createPurchaseReceipt({ supplierId: Number(root.querySelector('#pr-sup').value), items }, formOpId);
      editor.hidden = true;
      noticeBox.textContent = editId
        ? `Đã cập nhật phiếu nhập chờ ${saved.receiptCode}.`
        : `Đã lập phiếu nhập tạm ${saved.receiptCode} (chưa cộng tồn kho).`;
      noticeBox.hidden = false;
      await openDetail(saved.id);
      await load(0);
    } catch (err) {
      if (err.status === 400 || err.status === 409) formOpId = newOperationId();
      formErr.innerHTML = `${escapeHtml(err.message)} <a href="/warehouse/transactions?op=${encodeURIComponent(formOpId)}" data-link style="font-weight:700;margin-left:8px">Xác minh mã thao tác →</a>`;
      formErr.hidden = false;
    } finally {
      btn.disabled = false;
    }
  });

  await load(0);
}
