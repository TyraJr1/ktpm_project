import {
  cancelSaleRequest, confirmSaleRequest, getSaleReconciliation,
  listSaleRequests, recordSaleHandover, recordSaleRefund, updateSalePayment,
} from '../api/client.js';
import { renderSalesShell } from '../components/SalesShell.js';
import {
  escapeHtml, formatCurrency, formatDateTime,
  newOperationId, paymentMethodLabel, saleStatusLabel,
} from '../utils/format.js';
import { bindSalesPagination, renderSalesPaginationHtml, salesIcon } from '../utils/salesUi.js';

export async function renderSalesReconciliationPage(root, auth) {
  const initialCode = new URLSearchParams(window.location.search).get('code') || '';

  renderSalesShell(root, auth, `
    <div class="sales-alert" id="rec-err" role="alert" hidden></div>
    <div class="sales-notice" id="rec-notice" hidden></div>

    <div class="sales-reconcile-grid">
      <div class="sales-stack">
        <section class="sales-card">
          <div class="sales-card__head">
            <h2 class="sales-card__title">${salesIcon('search')}<span>Điều kiện tra cứu yêu cầu</span></h2>
          </div>
          <form id="rec-filter">
            <div class="sales-filter-grid">
              <label class="sales-field-label">Mã yêu cầu bán
                <div class="sales-search-wrap">
                  ${salesIcon('search')}
                  <input class="sales-input" id="rec-code-q" value="${escapeHtml(initialCode)}" placeholder="Nhập mã yêu cầu (UUID)…" />
                </div>
              </label>
              <label class="sales-field-label">Trạng thái
                <select class="sales-select" id="rec-status-q">
                  <option value="">Tất cả trạng thái</option>
                  <option value="CHO_DOI_SOAT">Chờ đối soát</option>
                  <option value="CHOT">Đã chốt</option>
                  <option value="DANG_XU_LY">Đang xử lý</option>
                  <option value="HOAN_TAT">Hoàn tất</option>
                  <option value="HUY">Đã hủy</option>
                </select>
              </label>
            </div>
            <div class="sales-filter-actions" style="justify-content:flex-end;margin-top:10px">
              <button type="submit" class="sales-btn sales-btn--primary">${salesIcon('search')}<span>Tra cứu</span></button>
              <button type="button" class="sales-btn sales-btn--outline" id="rec-reset">${salesIcon('refresh')}<span>Làm mới</span></button>
            </div>
          </form>
        </section>

        <section class="sales-card">
          <div class="sales-card__head">
            <h2 class="sales-card__title">${salesIcon('doc')}<span>Danh sách yêu cầu bán hàng</span></h2>
          </div>
          <div id="rec-list-wrap"></div>
        </section>
      </div>

      <section class="sales-card" id="rec-detail-panel">
        <div class="sales-card__head">
          <h2 class="sales-card__title">${salesIcon('reconcile')}<span>Chi tiết đối soát</span></h2>
        </div>
        <div class="sales-empty">Chọn một yêu cầu ở danh sách bên trái để kiểm tra trạng thái ghi nhận và xử lý đối soát.</div>
      </section>
    </div>
  `, {
    active: 'Đối soát giao dịch',
    title: 'Đối soát giao dịch bán hàng',
    titleIcon: 'reconcile',
  });

  const errBox = root.querySelector('#rec-err');
  const noticeBox = root.querySelector('#rec-notice');
  const detailPanel = root.querySelector('#rec-detail-panel');
  const listWrap = root.querySelector('#rec-list-wrap');
  let currentPage = 0;
  let pageSize = 10;
  let selectedCode = initialCode || null;

  const setErr = (msg) => {
    errBox.hidden = !msg;
    errBox.textContent = msg || '';
  };
  const setNotice = (msg) => {
    noticeBox.hidden = !msg;
    noticeBox.textContent = msg || '';
  };

  function highlightSelected() {
    listWrap.querySelectorAll('tr[data-open-rec]').forEach((row) => {
      row.classList.toggle('is-selected', row.dataset.openRec === selectedCode);
    });
  }

  function renderEmptyDetail(message = 'Chọn một yêu cầu ở danh sách bên trái để kiểm tra trạng thái ghi nhận và xử lý đối soát.') {
    detailPanel.innerHTML = `
      <div class="sales-card__head">
        <h2 class="sales-card__title">${salesIcon('reconcile')}<span>Chi tiết đối soát</span></h2>
      </div>
      <div class="sales-empty">${escapeHtml(message)}</div>`;
  }

  async function openReconciliation(requestCode) {
    selectedCode = requestCode;
    highlightSelected();
    setErr('');
    detailPanel.innerHTML = `
      <div class="sales-card__head">
        <h2 class="sales-card__title">${salesIcon('reconcile')}<span>Chi tiết đối soát</span></h2>
      </div>
      <div class="sales-empty">Đang truy xuất trạng thái đối soát…</div>`;
    try {
      const data = await getSaleReconciliation(requestCode);
      const sr = data.saleRequest;
      const netPaid = Math.max(0, Number(sr.verifiedReceivedAmount || 0) - Number(sr.verifiedRefundedAmount || 0));
      const stateClass = data.commitState === 'RECORDED'
        ? 'sales-notice--success'
        : (data.commitState === 'UNKNOWN_OR_PROCESSING' ? 'sales-notice--warn' : '');
      const stateLabel = data.commitState === 'RECORDED'
        ? 'ĐÃ GHI NHẬN ĐƠN HÀNG & HÓA ĐƠN'
        : (data.commitState === 'UNKNOWN_OR_PROCESSING'
          ? 'ĐANG XỬ LÝ HOẶC CHƯA RÕ KẾT QUẢ'
          : 'CHẮC CHẮN CHƯA GHI NHẬN & KHÔNG CÒN XỬ LÝ');
      const statusBadgeClass = sr.saleStatus === 'HOAN_TAT'
        ? 'sales-badge--success'
        : (sr.saleStatus === 'CHO_DOI_SOAT' ? 'sales-badge--danger' : 'sales-badge--warning');

      detailPanel.innerHTML = `
        <div class="sales-card__head">
          <h2 class="sales-card__title">${salesIcon('reconcile')}<span>Chi tiết đối soát</span></h2>
          <div style="display:flex;align-items:center;gap:8px">
            <span class="sales-badge ${statusBadgeClass}">${saleStatusLabel(sr.saleStatus)}</span>
            <button type="button" class="sales-btn sales-btn--outline sales-btn--sm" id="rec-refresh-one">${salesIcon('refresh')}<span>Kiểm tra lại</span></button>
          </div>
        </div>

        <div class="sales-notice ${stateClass}">
          <strong>${stateLabel}</strong><br/>${escapeHtml(data.guidance)}
        </div>

        <div class="sales-meta-grid">
          <div class="sales-meta-col">
            <div class="sales-meta-row"><span>Mã yêu cầu:</span><strong class="sales-mono">${escapeHtml(sr.requestCode)}</strong></div>
            <div class="sales-meta-row"><span>Khách hàng:</span><strong>${escapeHtml(sr.customerName)}</strong></div>
            <div class="sales-meta-row"><span>Phương thức TT:</span><strong>${paymentMethodLabel(sr.paymentMethod)}</strong></div>
          </div>
          <div class="sales-meta-col">
            <div class="sales-meta-row"><span>Tổng đã chốt:</span><strong style="color:#1659e6">${formatCurrency(sr.totalAmount)}</strong></div>
            <div class="sales-meta-row"><span>Thực thu / Đã hoàn:</span><strong>${formatCurrency(sr.verifiedReceivedAmount)} / ${formatCurrency(sr.verifiedRefundedAmount)}</strong></div>
            <div class="sales-meta-row"><span>Bàn giao / Tiền thừa:</span><strong>${escapeHtml(sr.handoverStatus)} / ${escapeHtml(sr.changeStatus)}</strong></div>
          </div>
        </div>

        ${data.invoice ? `
          <div class="sales-notice sales-notice--success">
            Hóa đơn liên kết: <strong>${escapeHtml(data.invoice.invoiceCode)}</strong> (Đơn: <strong>${escapeHtml(data.invoice.orderCode)}</strong>) · Tổng: <strong>${formatCurrency(data.invoice.totalAmount)}</strong>
          </div>` : ''}

        <div class="sales-section-label"><span>Sự kiện thanh toán (${(sr.paymentEvents || []).length})</span></div>
        <div class="sales-table-wrap" style="margin-bottom:12px">
          <table class="sales-table">
            <thead>
              <tr>
                <th>Loại</th>
                <th class="is-num">Số tiền</th>
                <th>Xác minh</th>
                <th>Tham chiếu / Ghi chú</th>
                <th class="is-center">Cập nhật</th>
              </tr>
            </thead>
            <tbody>
              ${!(sr.paymentEvents || []).length ? '<tr><td colspan="5" class="is-center" style="padding:16px;color:#64748b">Chưa có sự kiện thanh toán nào.</td></tr>'
                : sr.paymentEvents.map((ev) => `
                  <tr>
                    <td>${escapeHtml(ev.eventType)}</td>
                    <td class="is-num">${ev.amount != null ? formatCurrency(ev.amount) : '—'}</td>
                    <td><span class="sales-badge ${ev.verificationStatus === 'CONFIRMED' ? 'sales-badge--success' : (ev.verificationStatus === 'UNKNOWN' ? 'sales-badge--danger' : 'sales-badge--warning')}">${escapeHtml(ev.verificationStatus)}</span></td>
                    <td><small>${escapeHtml(ev.externalReference || '')} ${escapeHtml(ev.evidenceNote || '')}</small></td>
                    <td class="is-center">${sr.saleStatus !== 'HOAN_TAT' && ev.verificationStatus !== 'CONFIRMED' ? `
                      <div style="display:inline-flex;gap:6px;flex-wrap:wrap;justify-content:center">
                        <button type="button" class="sales-btn sales-btn--outline-blue sales-btn--sm" data-ev-confirm="${ev.id}">CONFIRMED</button>
                        <button type="button" class="sales-btn sales-btn--outline sales-btn--sm" style="color:#dc2626;border-color:#fecaca" data-ev-none="${ev.id}">NOT_OCCURRED</button>
                      </div>
                    ` : '—'}</td>
                  </tr>`).join('')}
            </tbody>
          </table>
        </div>

        ${data.commitState === 'RECORDED' ? `
          <div class="sales-inline-box">
            <div class="sales-section-label"><span>Hoàn tất bàn giao hàng &amp; trả tiền thừa</span></div>
            <div class="sales-inline-grid">
              <label class="sales-field-label">Bàn giao hàng
                <select class="sales-select" id="rec-ho">
                  <option value="DONE" ${sr.handoverStatus === 'DONE' ? 'selected' : ''}>DONE</option>
                  <option value="NOT_DONE" ${sr.handoverStatus === 'NOT_DONE' ? 'selected' : ''}>NOT_DONE</option>
                  <option value="UNKNOWN" ${sr.handoverStatus === 'UNKNOWN' ? 'selected' : ''}>UNKNOWN</option>
                </select>
              </label>
              <label class="sales-field-label">Trả tiền thừa (${formatCurrency(sr.changeAmount)})
                <select class="sales-select" id="rec-chg" ${Number(sr.changeAmount) <= 0 ? 'disabled' : ''}>
                  ${Number(sr.changeAmount) <= 0
                    ? '<option value="NOT_REQUIRED" selected>NOT_REQUIRED</option>'
                    : `<option value="DONE" ${sr.changeStatus === 'DONE' ? 'selected' : ''}>DONE</option>
                       <option value="NOT_DONE" ${sr.changeStatus === 'NOT_DONE' ? 'selected' : ''}>NOT_DONE</option>
                       <option value="UNKNOWN" ${sr.changeStatus === 'UNKNOWN' ? 'selected' : ''}>UNKNOWN</option>`}
                </select>
              </label>
              <label class="sales-field-label">Ghi chú<input class="sales-input" id="rec-ho-note" /></label>
            </div>
            <div style="display:flex;justify-content:flex-end;margin-top:10px">
              <button type="button" class="sales-btn sales-btn--primary sales-btn--sm" id="rec-ho-btn">Cập nhật bàn giao / tiền thừa</button>
            </div>
          </div>` : ''}

        ${data.commitState === 'NOT_RECORDED_IDLE' && sr.saleStatus !== 'HUY' ? `
          <div style="display:flex;gap:8px;flex-wrap:wrap;margin-bottom:14px">
            ${sr.paymentReady ? '<button type="button" class="sales-btn sales-btn--primary sales-btn--sm" id="rec-retry-confirm">Thử xác nhận bán lại (UC-BH02.04)</button>' : ''}
            ${netPaid > 0 ? `<button type="button" class="sales-btn sales-btn--outline-blue sales-btn--sm" id="rec-refund-btn">Ghi nhận hoàn tiền (${formatCurrency(netPaid)})</button>` : ''}
            <button type="button" class="sales-btn sales-btn--danger sales-btn--sm" id="rec-cancel-btn" ${netPaid > 0 ? 'disabled title="Phải hoàn hết tiền đã thu trước khi hủy"' : ''}>Hủy yêu cầu bán</button>
          </div>` : ''}

        <div class="sales-section-label"><span>Lịch sử thao tác trên hệ thống (${(data.operations || []).length})</span></div>
        <div class="sales-table-wrap">
          <table class="sales-table">
            <thead><tr><th>Mã thao tác</th><th>Loại</th><th>Trạng thái</th><th>Mã lỗi</th><th>Thời điểm</th></tr></thead>
            <tbody>
              ${!(data.operations || []).length ? '<tr><td colspan="5" class="is-center" style="padding:16px;color:#64748b">Chưa có thao tác ghi nhận.</td></tr>'
                : data.operations.map((op) => `
                  <tr>
                    <td><span class="sales-mono">${escapeHtml(op.id)}</span></td>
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
      renderEmptyDetail('Không thể truy xuất chi tiết yêu cầu bán hàng.');
      setErr(e.message);
    }
  }

  async function loadList(page = 0) {
    currentPage = page;
    setErr('');
    listWrap.innerHTML = '<div class="sales-empty">Đang tải danh sách yêu cầu bán hàng…</div>';
    try {
      const res = await listSaleRequests({
        requestCode: root.querySelector('#rec-code-q').value.trim(),
        saleStatus: root.querySelector('#rec-status-q').value,
        page,
        size: pageSize,
      });
      const rows = res.content || [];
      if (!rows.length) {
        listWrap.innerHTML = '<div class="sales-table-wrap"><div class="sales-empty">Không có yêu cầu bán hàng nào phù hợp điều kiện lọc.</div></div>';
        if (!initialCode) renderEmptyDetail('Không có yêu cầu bán hàng nào phù hợp điều kiện lọc.');
        return;
      }
      const keepSelected = selectedCode && rows.some((r) => r.requestCode === selectedCode);
      const autoCode = keepSelected ? selectedCode : (initialCode || rows[0].requestCode);

      listWrap.innerHTML = `
        <div class="sales-table-wrap">
          <table class="sales-table">
            <thead>
              <tr>
                <th class="is-center" style="width:40px">STT</th>
                <th>Mã yêu cầu</th>
                <th>Thời gian chốt</th>
                <th>Khách hàng</th>
                <th class="is-num">Tổng chốt</th>
                <th>Trạng thái</th>
              </tr>
            </thead>
            <tbody>
              ${rows.map((r, idx) => `
                <tr class="is-clickable ${r.requestCode === autoCode ? 'is-selected' : ''}" data-open-rec="${escapeHtml(r.requestCode)}">
                  <td class="is-center">${currentPage * pageSize + idx + 1}</td>
                  <td><span class="sales-code-link">${escapeHtml(r.requestCode.slice(0, 8))}…</span></td>
                  <td>${formatDateTime(r.closedAt)}</td>
                  <td>${escapeHtml(r.customerName)}</td>
                  <td class="is-num"><strong>${formatCurrency(r.totalAmount)}</strong></td>
                  <td><span class="sales-badge ${r.saleStatus === 'HOAN_TAT' ? 'sales-badge--success' : (r.saleStatus === 'CHO_DOI_SOAT' ? 'sales-badge--danger' : 'sales-badge--warning')}">${saleStatusLabel(r.saleStatus)}</span></td>
                </tr>`).join('')}
            </tbody>
          </table>
        </div>
        ${renderSalesPaginationHtml(res, { noun: 'yêu cầu', pageSize, idPrefix: 'salerec' })}`;

      bindSalesPagination(listWrap, {
        onPageChange: (p) => loadList(p),
        onSizeChange: (s) => { pageSize = s; loadList(0); },
      });

      listWrap.querySelectorAll('tr[data-open-rec]').forEach((row) =>
        row.addEventListener('click', () => openReconciliation(row.dataset.openRec)));

      if (!selectedCode && rows.length) {
        await openReconciliation(rows[0].requestCode);
      } else {
        highlightSelected();
      }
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
    selectedCode = null;
    renderEmptyDetail();
    loadList(0);
  });

  if (initialCode) await openReconciliation(initialCode);
  await loadList(0);
}
