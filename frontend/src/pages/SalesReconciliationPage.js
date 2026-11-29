import {
  cancelSaleRequest, confirmSaleRequest, getSaleReconciliation,
  listSaleRequests, recordSaleHandover, recordSaleRefund, updateSalePayment,
} from '../api/client.js';
import { renderSalesShell } from '../components/SalesShell.js';
import {
  bindPagination, escapeHtml, formatCurrency, formatDateTime,
  newOperationId, paymentMethodLabel, renderPaginationHtml, saleStatusLabel,
} from '../utils/format.js';

export async function renderSalesReconciliationPage(root, auth) {
  const initialCode = new URLSearchParams(window.location.search).get('code') || '';

  renderSalesShell(root, auth, `
    <div class="admin-page__heading">
      <div>
        <h2>Đối soát giao dịch bán hàng (UC-BH03)</h2>
        <p>Tra cứu mã yêu cầu bán cũ, phân biệt Đã ghi nhận / Chắc chắn chưa ghi nhận / Chưa rõ, và xử lý hoàn tiền hoặc bàn giao an toàn.</p>
      </div>
    </div>

    <form class="data-filter" id="rec-filter" style="grid-template-columns:1fr 200px auto auto">
      <input id="rec-code-q" value="${escapeHtml(initialCode)}" placeholder="Nhập mã yêu cầu bán (UUID)…" />
      <select id="rec-status-q">
        <option value="">Tất cả trạng thái</option>
        <option value="CHO_DOI_SOAT">Chờ đối soát</option>
        <option value="CHOT">Đã chốt</option>
        <option value="DANG_XU_LY">Đang xử lý</option>
        <option value="HOAN_TAT">Hoàn tất</option>
        <option value="HUY">Đã hủy</option>
      </select>
      <button type="submit" class="button button--primary">Tra cứu / Lọc</button>
      <button type="button" class="button button--ghost" id="rec-reset">Tất cả</button>
    </form>

    <div class="form-alert" id="rec-err" role="alert" hidden></div>
    <div class="notice-box notice-box--info" id="rec-notice" hidden></div>
    <div id="rec-detail-panel" hidden style="margin-bottom:20px"></div>
    <div class="data-panel"><div id="rec-list-wrap"></div></div>
  `, { active: 'Đối soát giao dịch', eyebrow: 'Nhân Viên Bán Hàng' });

  const errBox = root.querySelector('#rec-err');
  const noticeBox = root.querySelector('#rec-notice');
  const detailPanel = root.querySelector('#rec-detail-panel');
  const listWrap = root.querySelector('#rec-list-wrap');
  let currentPage = 0;

  const setErr = (msg) => { errBox.hidden = !msg; errBox.textContent = msg || ''; };
  const setNotice = (msg) => { noticeBox.hidden = !msg; noticeBox.textContent = msg || ''; };

  async function openReconciliation(requestCode) {
    setErr('');
    detailPanel.hidden = false;
    detailPanel.innerHTML = '<div class="empty-state">Đang truy xuất trạng thái đối soát…</div>';
    try {
      const data = await getSaleReconciliation(requestCode);
      const sr = data.saleRequest;
      const netPaid = Math.max(0, Number(sr.verifiedReceivedAmount || 0) - Number(sr.verifiedRefundedAmount || 0));
      const stateClass = data.commitState === 'RECORDED'
        ? 'notice-box--success'
        : (data.commitState === 'UNKNOWN_OR_PROCESSING' ? 'notice-box--warn' : 'notice-box--info');
      const stateLabel = data.commitState === 'RECORDED'
        ? 'ĐÃ GHI NHẬN ĐƠN HÀNG & HÓA ĐƠN'
        : (data.commitState === 'UNKNOWN_OR_PROCESSING'
            ? 'ĐANG XỬ LÝ HOẶC CHƯA RÕ KẾT QUẢ'
            : 'CHẮC CHẮN CHƯA GHI NHẬN & KHÔNG CÒN XỬ LÝ');

      detailPanel.innerHTML = `
        <div class="invoice-detail">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
            <h3 style="margin:0">Đối soát yêu cầu <span class="mono-code">${escapeHtml(sr.requestCode)}</span></h3>
            <button type="button" class="button button--ghost button--sm" id="rec-refresh-one">Kiểm tra lại</button>
          </div>
          <div class="notice-box ${stateClass}">
            <strong>${stateLabel}</strong><br/>${escapeHtml(data.guidance)}
          </div>
          <div class="invoice-meta" style="display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:12px;margin-bottom:14px">
            <div><small>Trạng thái yêu cầu</small><br/><strong>${saleStatusLabel(sr.saleStatus)}</strong></div>
            <div><small>Tổng đã chốt (${paymentMethodLabel(sr.paymentMethod)})</small><br/><strong>${formatCurrency(sr.totalAmount)}</strong></div>
            <div><small>Thực thu / Đã hoàn</small><br/><strong>${formatCurrency(sr.verifiedReceivedAmount)} / ${formatCurrency(sr.verifiedRefundedAmount)}</strong></div>
            <div><small>Bàn giao / Tiền thừa</small><br/><strong>${escapeHtml(sr.handoverStatus)} / ${escapeHtml(sr.changeStatus)}</strong></div>
          </div>

          ${data.invoice ? `
            <div class="notice-box notice-box--success">
              Hóa đơn liên kết: <strong>${escapeHtml(data.invoice.invoiceCode)}</strong> (Đơn: <strong>${escapeHtml(data.invoice.orderCode)}</strong>) · Tổng: <strong>${formatCurrency(data.invoice.totalAmount)}</strong>
            </div>` : ''}

          <h4>Sự kiện thanh toán (${(sr.paymentEvents || []).length})</h4>
          <table class="data-table" style="margin-bottom:14px">
            <thead><tr><th>Loại</th><th>Số tiền</th><th>Xác minh</th><th>Tham chiếu / Ghi chú</th><th>Cập nhật</th></tr></thead>
            <tbody>
              ${!(sr.paymentEvents || []).length ? '<tr><td colspan="5">Chưa có sự kiện thanh toán nào.</td></tr>'
                : sr.paymentEvents.map((ev) => `
                  <tr>
                    <td>${escapeHtml(ev.eventType)}</td>
                    <td>${ev.amount != null ? formatCurrency(ev.amount) : '—'}</td>
                    <td><span class="badge ${ev.verificationStatus === 'CONFIRMED' ? 'badge--ok' : (ev.verificationStatus === 'UNKNOWN' ? 'badge--danger' : 'badge--warn')}">${escapeHtml(ev.verificationStatus)}</span></td>
                    <td><small>${escapeHtml(ev.externalReference || '')} ${escapeHtml(ev.evidenceNote || '')}</small></td>
                    <td>${sr.saleStatus !== 'HOAN_TAT' && ev.verificationStatus !== 'CONFIRMED' ? `
                      <button type="button" class="table-action" data-ev-confirm="${ev.id}">Xác minh CONFIRMED</button>
                      <button type="button" class="table-action table-action--danger" data-ev-none="${ev.id}">Chưa thu (NOT_OCCURRED)</button>
                    ` : '—'}</td>
                  </tr>`).join('')}
            </tbody>
          </table>

          ${data.commitState === 'RECORDED' ? `
            <div class="data-editor" style="padding:14px">
              <h4 style="margin:0 0 8px">Hoàn tất bàn giao hàng &amp; trả tiền thừa</h4>
              <div class="editor-grid editor-grid--three">
                <label>Bàn giao hàng
                  <select id="rec-ho">
                    <option value="DONE" ${sr.handoverStatus === 'DONE' ? 'selected' : ''}>DONE</option>
                    <option value="NOT_DONE" ${sr.handoverStatus === 'NOT_DONE' ? 'selected' : ''}>NOT_DONE</option>
                    <option value="UNKNOWN" ${sr.handoverStatus === 'UNKNOWN' ? 'selected' : ''}>UNKNOWN</option>
                  </select>
                </label>
                <label>Trả tiền thừa (${formatCurrency(sr.changeAmount)})
                  <select id="rec-chg" ${Number(sr.changeAmount) <= 0 ? 'disabled' : ''}>
                    ${Number(sr.changeAmount) <= 0
                      ? '<option value="NOT_REQUIRED" selected>NOT_REQUIRED</option>'
                      : `<option value="DONE" ${sr.changeStatus === 'DONE' ? 'selected' : ''}>DONE</option>
                         <option value="NOT_DONE" ${sr.changeStatus === 'NOT_DONE' ? 'selected' : ''}>NOT_DONE</option>
                         <option value="UNKNOWN" ${sr.changeStatus === 'UNKNOWN' ? 'selected' : ''}>UNKNOWN</option>`}
                  </select>
                </label>
                <label>Ghi chú<input id="rec-ho-note" /></label>
              </div>
              <div class="editor-actions" style="margin-top:10px">
                <button type="button" class="button button--primary button--sm" id="rec-ho-btn">Cập nhật bàn giao / tiền thừa</button>
              </div>
            </div>` : ''}

          ${data.commitState === 'NOT_RECORDED_IDLE' && sr.saleStatus !== 'HUY' ? `
            <div style="display:flex;gap:10px;flex-wrap:wrap;margin-top:14px">
              ${sr.paymentReady ? '<button type="button" class="button button--primary button--sm" id="rec-retry-confirm">Thử xác nhận bán lại (UC-BH02.04)</button>' : ''}
              ${netPaid > 0 ? `<button type="button" class="button button--ghost button--sm" id="rec-refund-btn">Ghi nhận hoàn tiền (${formatCurrency(netPaid)})</button>` : ''}
              <button type="button" class="button button--danger button--sm" id="rec-cancel-btn" ${netPaid > 0 ? 'disabled title="Phải hoàn hết tiền đã thu trước khi hủy"' : ''}>Hủy yêu cầu bán</button>
            </div>` : ''}

          <h4 style="margin-top:18px">Lịch sử thao tác trên hệ thống (${(data.operations || []).length})</h4>
          <table class="data-table">
            <thead><tr><th>Mã thao tác</th><th>Loại</th><th>Trạng thái</th><th>Mã lỗi</th><th>Thời điểm</th></tr></thead>
            <tbody>
              ${!(data.operations || []).length ? '<tr><td colspan="5">Chưa có thao tác ghi nhận.</td></tr>'
                : data.operations.map((op) => `
                  <tr>
                    <td><span class="mono-code">${escapeHtml(op.id)}</span></td>
                    <td>${escapeHtml(op.operationType)}</td>
                    <td><strong>${escapeHtml(op.status)}</strong></td>
                    <td>${escapeHtml(op.errorCode || '—')}</td>
                    <td>${formatDateTime(op.createdAt)}</td>
                  </tr>`).join('')}
            </tbody>
          </table>
        </div>`;

      detailPanel.querySelector('#rec-refresh-one').addEventListener('click', () => openReconciliation(requestCode));

      detailPanel.querySelectorAll('[data-ev-confirm]').forEach((b) => b.addEventListener('click', async () => {
        const ev = sr.paymentEvents.find((x) => x.id === Number(b.dataset.evConfirm));
        try {
          await updateSalePayment(sr.requestCode, ev.id, {
            amount: ev.amount ?? sr.totalAmount,
            verificationStatus: 'CONFIRMED',
            evidenceNote: 'Xác minh lại trong màn hình đối soát',
          }, newOperationId());
          await openReconciliation(requestCode);
          await loadList(currentPage);
        } catch (e) { setErr(e.message); }
      }));

      detailPanel.querySelectorAll('[data-ev-none]').forEach((b) => b.addEventListener('click', async () => {
        const ev = sr.paymentEvents.find((x) => x.id === Number(b.dataset.evNone));
        try {
          await updateSalePayment(sr.requestCode, ev.id, {
            amount: 0,
            verificationStatus: 'NOT_OCCURRED',
            evidenceNote: 'Xác minh không phát sinh giao dịch thực tế',
          }, newOperationId());
          await openReconciliation(requestCode);
          await loadList(currentPage);
        } catch (e) { setErr(e.message); }
      }));

      const hoBtn = detailPanel.querySelector('#rec-ho-btn');
      if (hoBtn) {
        hoBtn.addEventListener('click', async () => {
          try {
            await recordSaleHandover(sr.requestCode, {
              handoverStatus: detailPanel.querySelector('#rec-ho').value,
              changeStatus: Number(sr.changeAmount) > 0 ? detailPanel.querySelector('#rec-chg').value : 'NOT_REQUIRED',
              changeReturnedAmount: Number(sr.changeAmount) > 0 ? Number(sr.changeAmount) : 0,
              note: detailPanel.querySelector('#rec-ho-note').value.trim() || null,
            }, newOperationId());
            setNotice('Đã cập nhật trạng thái bàn giao / trả tiền thừa.');
            await openReconciliation(requestCode);
            await loadList(currentPage);
          } catch (e) { setErr(e.message); }
        });
      }

      const retryBtn = detailPanel.querySelector('#rec-retry-confirm');
      if (retryBtn) {
        retryBtn.addEventListener('click', async () => {
          try {
            const res = await confirmSaleRequest(sr.requestCode, newOperationId());
            setNotice(`Xác nhận bán lại thành công: Hóa đơn ${res.invoiceCode}`);
            await openReconciliation(requestCode);
            await loadList(currentPage);
          } catch (e) {
            setErr(e.message);
            await openReconciliation(requestCode);
          }
        });
      }

      const refundBtn = detailPanel.querySelector('#rec-refund-btn');
      if (refundBtn) {
        refundBtn.addEventListener('click', async () => {
          const note = prompt(`Xác nhận đã hoàn trả ${formatCurrency(netPaid)} cho khách? Nhập ghi chú / mã tham chiếu hoàn tiền:`, 'Hoàn đủ tiền cho khách tại quầy');
          if (note === null) return;
          try {
            await recordSaleRefund(sr.requestCode, {
              amount: netPaid,
              verificationStatus: 'CONFIRMED',
              evidenceNote: note.trim() || 'Đã hoàn tiền cho khách',
            }, newOperationId());
            setNotice('Đã ghi nhận hoàn tiền đã xác minh.');
            await openReconciliation(requestCode);
            await loadList(currentPage);
          } catch (e) { setErr(e.message); }
        });
      }

      const cancelBtn = detailPanel.querySelector('#rec-cancel-btn');
      if (cancelBtn) {
        cancelBtn.addEventListener('click', async () => {
          if (!confirm('Xác nhận hủy yêu cầu bán hàng này?')) return;
          try {
            await cancelSaleRequest(sr.requestCode, 'Hủy sau đối soát chưa ghi đơn', newOperationId());
            setNotice('Đã hủy yêu cầu bán hàng.');
            await openReconciliation(requestCode);
            await loadList(currentPage);
          } catch (e) { setErr(e.message); }
        });
      }
    } catch (e) {
      detailPanel.innerHTML = '';
      setErr(e.message);
    }
  }

  async function loadList(page = 0) {
    currentPage = page;
    setErr('');
    listWrap.innerHTML = '<div class="empty-state">Đang tải danh sách yêu cầu bán hàng…</div>';
    try {
      const res = await listSaleRequests({
        requestCode: root.querySelector('#rec-code-q').value.trim(),
        saleStatus: root.querySelector('#rec-status-q').value,
        page,
        size: 20,
      });
      const rows = res.content || [];
      if (!rows.length) {
        listWrap.innerHTML = '<div class="empty-state">Không có yêu cầu bán hàng nào phù hợp điều kiện lọc.</div>';
        return;
      }
      listWrap.innerHTML = `
        <table class="data-table">
          <thead><tr><th>Mã yêu cầu</th><th>Thời gian chốt</th><th>Khách hàng</th><th>Tổng chốt</th><th>Thực thu</th><th>Trạng thái</th><th>Hóa đơn</th><th>Thao tác</th></tr></thead>
          <tbody>
            ${rows.map((r) => `
              <tr>
                <td><span class="mono-code">${escapeHtml(r.requestCode)}</span></td>
                <td>${formatDateTime(r.closedAt)}</td>
                <td>${escapeHtml(r.customerName)}</td>
                <td><strong>${formatCurrency(r.totalAmount)}</strong></td>
                <td>${formatCurrency(r.verifiedReceivedAmount)}</td>
                <td><span class="badge ${r.saleStatus === 'HOAN_TAT' ? 'badge--ok' : (r.saleStatus === 'CHO_DOI_SOAT' ? 'badge--danger' : 'badge--warn')}">${saleStatusLabel(r.saleStatus)}</span></td>
                <td>${r.invoiceCode ? `<span class="mono-code">${escapeHtml(r.invoiceCode)}</span>` : '—'}</td>
                <td><button type="button" class="table-action" data-open-rec="${escapeHtml(r.requestCode)}">Đối soát</button></td>
              </tr>`).join('')}
          </tbody>
        </table>
        ${renderPaginationHtml(res, 'salerec')}`;
      bindPagination(listWrap, (p) => loadList(p));
      listWrap.querySelectorAll('[data-open-rec]').forEach((b) =>
        b.addEventListener('click', () => openReconciliation(b.dataset.openRec)));
    } catch (e) {
      listWrap.innerHTML = '';
      setErr(e.message);
    }
  }

  root.querySelector('#rec-filter').addEventListener('submit', async (e) => {
    e.preventDefault();
    const q = root.querySelector('#rec-code-q').value.trim();
    if (q && q.length >= 32) await openReconciliation(q);
    await loadList(0);
  });
  root.querySelector('#rec-reset').addEventListener('click', () => {
    root.querySelector('#rec-code-q').value = '';
    root.querySelector('#rec-status-q').value = '';
    detailPanel.hidden = true;
    loadList(0);
  });

  if (initialCode) await openReconciliation(initialCode);
  await loadList(0);
}
