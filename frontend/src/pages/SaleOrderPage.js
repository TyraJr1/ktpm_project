import {
  confirmSaleRequest, listCustomers, listSalesCategories, listSalesProducts,
  lockSaleRequest, recordSaleHandover, recordSalePayment, saveCustomer, updateSalePayment,
} from '../api/client.js';
import { renderSalesShell } from '../components/SalesShell.js';
import {
  bindPagination, escapeHtml, formatCurrency, formatDateTime,
  newOperationId, paymentMethodLabel, renderPaginationHtml, saleStatusLabel,
} from '../utils/format.js';
import { renderProductMedia } from '../utils/productImage.js';
import { navigate } from '../utils/router.js';

export async function renderSalesOrderPage(root, auth) {
  renderSalesShell(root, auth, `
    <div class="admin-page__heading">
      <div>
        <h2>Bán hàng tại quầy (POS)</h2>
        <p>Quy trình 4 bước: Lập giỏ hàng → Chốt yêu cầu bán → Xác minh thanh toán → Xác nhận bán &amp; Hóa đơn.</p>
      </div>
      <div style="display:flex;gap:8px">
        <a class="button button--ghost button--sm" href="/sales/reconciliation" data-link>Đối soát giao dịch cũ</a>
        <button type="button" class="button button--ghost button--sm" id="pos-reset-all">Giao dịch mới</button>
      </div>
    </div>

    <div class="step-strip" id="pos-steps">
      <div class="step-pill is-active" data-step="1"><strong>Bước 1 · Lập giỏ</strong>Sản phẩm đang bán, khách hàng, phương thức</div>
      <div class="step-pill" data-step="2"><strong>Bước 2 · Chốt yêu cầu</strong>Lưu mã nhận diện &amp; đơn giá trước thu tiền</div>
      <div class="step-pill" data-step="3"><strong>Bước 3 · Thanh toán</strong>Xác minh thực thu (TM / CK / Thẻ)</div>
      <div class="step-pill" data-step="4"><strong>Bước 4 · Hóa đơn &amp; Giao hàng</strong>Trừ kho đồng bộ &amp; xuất hóa đơn</div>
    </div>

    <div class="form-alert" id="pos-error" role="alert" hidden></div>
    <div class="notice-box notice-box--info" id="pos-notice" hidden></div>

    <div id="pos-step1-view" class="pos-layout">
      <section class="data-panel" style="padding:18px">
        <h3 style="margin:0 0 12px">Sản phẩm đang kinh doanh</h3>
        <form class="data-filter" id="pos-pro-filter" style="grid-template-columns:1fr 170px auto">
          <input id="pos-q" placeholder="Tìm theo mã hoặc tên sản phẩm…" />
          <select id="pos-cat"><option value="">Tất cả danh mục</option></select>
          <button type="submit" class="button button--ghost">Tìm</button>
        </form>
        <div id="pos-pro-wrap"></div>
      </section>

      <section class="data-panel" style="padding:18px">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
          <h3 style="margin:0">Giỏ hàng &amp; Khách hàng</h3>
          <button type="button" class="button button--ghost button--sm" id="pos-quick-cus-btn">+ Khách mới</button>
        </div>

        <div class="data-editor" id="pos-quick-cus-box" hidden style="padding:14px;margin-bottom:12px">
          <h4 style="margin:0 0 8px">Thêm hồ sơ khách hàng nhanh</h4>
          <div class="editor-grid">
            <label>Họ tên *<input id="qc-name" maxlength="150" /></label>
            <label>Số điện thoại<input id="qc-phone" maxlength="20" /></label>
            <label>Email<input id="qc-email" maxlength="254" /></label>
          </div>
          <div class="editor-actions" style="margin-top:8px">
            <button type="button" class="button button--primary button--sm" id="qc-save">Lưu khách hàng</button>
            <button type="button" class="button button--ghost button--sm" id="qc-cancel">Đóng</button>
          </div>
        </div>

        <div class="field" style="margin-bottom:12px">
          <label for="pos-cus-select">Khách hàng giao dịch</label>
          <div style="display:flex;gap:8px">
            <input id="pos-cus-search" placeholder="Lọc theo tên / SĐT khách…" style="flex:1" />
            <button type="button" class="button button--ghost button--sm" id="pos-cus-search-btn">Tìm KH</button>
          </div>
          <select id="pos-cus-select" style="width:100%;margin-top:6px">
            <option value="">Khách mua lẻ (không lưu hồ sơ)</option>
          </select>
        </div>

        <div id="pos-cart-wrap" style="margin-bottom:14px"></div>

        <div class="field" style="margin-bottom:14px">
          <label for="pos-method">Phương thức thanh toán (chọn 1)</label>
          <select id="pos-method" style="width:100%">
            <option value="CASH">Tiền mặt (CASH)</option>
            <option value="TRANSFER">Chuyển khoản (TRANSFER)</option>
            <option value="CARD">Thẻ (CARD)</option>
          </select>
        </div>

        <div style="display:flex;justify-content:space-between;align-items:center;padding:12px 14px;background:#f8fafc;border-radius:10px;margin-bottom:14px">
          <span>Tổng tiền dự kiến:</span>
          <strong id="pos-cart-total" style="font-size:1.15rem;color:#102544">0 ₫</strong>
        </div>

        <button type="button" class="button button--primary button--full" id="pos-lock-btn">Chốt yêu cầu bán hàng</button>
      </section>
    </div>

    <div id="pos-locked-view" hidden></div>
  `, { active: 'Bán hàng POS', eyebrow: 'Bán hàng tại quầy' });

  let proPage = 0;
  let products = [];
  let cart = []; // { productId, code, name, unit, unitPrice, stockQuantity, quantity }
  let lockOpId = newOperationId();
  let payOpId = newOperationId();
  let confirmOpId = newOperationId();
  let lockedReq = null;
  let confirmResult = null;

  const errBox = root.querySelector('#pos-error');
  const noticeBox = root.querySelector('#pos-notice');
  const step1View = root.querySelector('#pos-step1-view');
  const lockedView = root.querySelector('#pos-locked-view');

  const setErr = (msg) => {
    errBox.hidden = !msg;
    errBox.innerHTML = msg || '';
  };
  const setNotice = (msg) => {
    noticeBox.hidden = !msg;
    noticeBox.innerHTML = msg || '';
  };
  const updateStepStrip = (activeStep) => {
    root.querySelectorAll('#pos-steps .step-pill').forEach((el) => {
      const s = Number(el.dataset.step);
      el.classList.toggle('is-active', s === activeStep);
      el.classList.toggle('is-done', s < activeStep || (activeStep === 4 && confirmResult));
    });
  };

  async function loadCategories() {
    try {
      const cats = await listSalesCategories();
      root.querySelector('#pos-cat').innerHTML = '<option value="">Tất cả danh mục</option>'
        + (cats || []).map((c) => `<option value="${c.id}">${escapeHtml(c.name)}</option>`).join('');
    } catch {
      // ignore
    }
  }

  async function loadCustomersDropdown(selectedId = null) {
    try {
      const res = await listCustomers({ query: root.querySelector('#pos-cus-search').value.trim(), page: 0, size: 50 });
      const sel = root.querySelector('#pos-cus-select');
      sel.innerHTML = '<option value="">Khách mua lẻ (không lưu hồ sơ)</option>'
        + (res.content || []).map((c) =>
          `<option value="${c.id}">${escapeHtml(c.fullName)}${c.phone ? ` — ${escapeHtml(c.phone)}` : ''}</option>`
        ).join('');
      if (selectedId) sel.value = String(selectedId);
    } catch (e) {
      setErr(escapeHtml(e.message));
    }
  }

  function renderCart() {
    const wrap = root.querySelector('#pos-cart-wrap');
    const totalEl = root.querySelector('#pos-cart-total');
    if (!cart.length) {
      wrap.innerHTML = '<div class="empty-state">Giỏ hàng đang trống. Chọn sản phẩm bên trái để thêm vào giỏ.</div>';
      totalEl.textContent = formatCurrency(0);
      return;
    }
    let total = 0;
    wrap.innerHTML = `
      <table class="data-table">
        <thead><tr><th>Sản phẩm</th><th>Đơn giá</th><th style="width:95px">Số lượng</th><th>Thành tiền</th><th></th></tr></thead>
        <tbody>
          ${cart.map((item, idx) => {
            const lineTotal = item.unitPrice * item.quantity;
            total += lineTotal;
            return `
              <tr>
                <td><strong>${escapeHtml(item.name)}</strong><br/><small>${escapeHtml(item.code)} · ${escapeHtml(item.unit)} (Tồn: ${item.stockQuantity})</small></td>
                <td>${formatCurrency(item.unitPrice)}</td>
                <td><input type="number" min="1" max="${item.stockQuantity}" value="${item.quantity}" data-cart-qty="${idx}" style="width:76px;padding:6px" /></td>
                <td><strong>${formatCurrency(lineTotal)}</strong></td>
                <td><button type="button" class="table-action table-action--danger" data-cart-rm="${idx}">Xóa</button></td>
              </tr>`;
          }).join('')}
        </tbody>
      </table>`;
    totalEl.textContent = formatCurrency(total);

    wrap.querySelectorAll('[data-cart-qty]').forEach((input) => {
      input.addEventListener('change', () => {
        const idx = Number(input.dataset.cartQty);
        const raw = Number(input.value);
        const item = cart[idx];
        if (!item) return;
        if (!Number.isInteger(raw) || raw < 1) {
          setErr('Số lượng bán phải là số nguyên dương (≥ 1).');
          input.value = String(item.quantity);
          return;
        }
        if (raw > item.stockQuantity) {
          setErr(`Sản phẩm "${item.name}" chỉ còn tồn ${item.stockQuantity}.`);
          input.value = String(item.quantity);
          return;
        }
        setErr('');
        item.quantity = raw;
        lockOpId = newOperationId();
        renderCart();
      });
    });
    wrap.querySelectorAll('[data-cart-rm]').forEach((btn) => {
      btn.addEventListener('click', () => {
        cart.splice(Number(btn.dataset.cartRm), 1);
        lockOpId = newOperationId();
        renderCart();
      });
    });
  }

  async function loadProducts(page = 0) {
    proPage = page;
    const wrap = root.querySelector('#pos-pro-wrap');
    wrap.innerHTML = '<div class="empty-state">Đang tải sản phẩm…</div>';
    try {
      const res = await listSalesProducts({
        query: root.querySelector('#pos-q').value.trim(),
        categoryId: root.querySelector('#pos-cat').value,
        page,
        size: 20,
      });
      products = res.content || [];
      if (!products.length) {
        wrap.innerHTML = '<div class="empty-state">Không tìm thấy sản phẩm đang kinh doanh nào phù hợp.</div>';
        return;
      }
      wrap.innerHTML = `
        <table class="data-table">
          <thead><tr><th>Mã</th><th>Sản phẩm</th><th>Giá bán</th><th>Tồn</th><th></th></tr></thead>
          <tbody>
            ${products.map((p) => `
              <tr>
                <td><span class="mono-code">${escapeHtml(p.code)}</span></td>
                <td>${renderProductMedia(p.imagePath, p.name, p.unit, 'sm')}</td>
                <td><strong>${formatCurrency(p.salePrice)}</strong></td>
                <td>${p.stockQuantity}</td>
                <td><button type="button" class="table-action" data-add-pro="${p.id}" ${p.stockQuantity <= 0 ? 'disabled' : ''}>${p.stockQuantity <= 0 ? 'Hết' : '+ Chọn'}</button></td>
              </tr>`).join('')}
          </tbody>
        </table>
        ${renderPaginationHtml(res, 'pospro')}`;
      bindPagination(wrap, (p) => loadProducts(p));
      wrap.querySelectorAll('[data-add-pro]').forEach((btn) => {
        btn.addEventListener('click', () => {
          const p = products.find((x) => x.id === Number(btn.dataset.addPro));
          if (!p) return;
          setErr('');
          const existing = cart.find((c) => c.productId === p.id);
          const nextQty = (existing ? existing.quantity : 0) + 1;
          if (nextQty > p.stockQuantity) {
            setErr(`Sản phẩm "${p.name}" chỉ còn tồn ${p.stockQuantity}, không thể thêm vượt tồn.`);
            return;
          }
          if (existing) {
            existing.quantity = nextQty;
            existing.stockQuantity = p.stockQuantity;
            existing.unitPrice = Number(p.salePrice);
          } else {
            cart.push({
              productId: p.id,
              code: p.code,
              name: p.name,
              unit: p.unit,
              unitPrice: Number(p.salePrice),
              stockQuantity: p.stockQuantity,
              quantity: 1,
            });
          }
          lockOpId = newOperationId();
          renderCart();
        });
      });
    } catch (e) {
      wrap.innerHTML = '';
      setErr(escapeHtml(e.message));
    }
  }

  function renderLockedAndPaymentView() {
    step1View.hidden = true;
    lockedView.hidden = false;

    if (confirmResult) {
      updateStepStrip(4);
      const inv = confirmResult.invoice;
      lockedView.innerHTML = `
        <div class="invoice-detail">
          <div class="notice-box notice-box--success">
            <strong>Xác nhận bán hàng thành công!</strong> Đã ghi nhận đơn hàng <strong>${escapeHtml(confirmResult.orderCode)}</strong>, hóa đơn <strong>${escapeHtml(confirmResult.invoiceCode)}</strong> và trừ tồn kho đồng bộ.
          </div>
          <div class="invoice-meta" style="display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:12px;margin-bottom:16px">
            <div><small>Mã yêu cầu bán</small><br/><span class="mono-code">${escapeHtml(confirmResult.requestCode)}</span></div>
            <div><small>Mã hóa đơn</small><br/><strong>${escapeHtml(confirmResult.invoiceCode)}</strong></div>
            <div><small>Thanh toán (${paymentMethodLabel(confirmResult.paymentMethod)})</small><br/><strong>Thực thu: ${formatCurrency(confirmResult.verifiedReceivedAmount)}</strong></div>
            <div><small>Tiền thừa trả khách</small><br/><strong>${formatCurrency(confirmResult.changeAmount)}</strong></div>
          </div>
          <table class="data-table">
            <thead><tr><th>Mã SP</th><th>Tên sản phẩm</th><th>ĐVT</th><th>SL</th><th>Đơn giá</th><th>Thành tiền</th></tr></thead>
            <tbody>
              ${(inv?.items || []).map((it) => `
                <tr>
                  <td><span class="mono-code">${escapeHtml(it.productCode)}</span></td>
                  <td>${escapeHtml(it.productName)}</td>
                  <td>${escapeHtml(it.unit)}</td>
                  <td>${it.quantity}</td>
                  <td>${formatCurrency(it.unitPrice)}</td>
                  <td><strong>${formatCurrency(it.lineTotal)}</strong></td>
                </tr>`).join('')}
            </tbody>
          </table>
          <div class="data-editor" style="margin-top:18px;padding:16px">
            <h4 style="margin:0 0 10px">Xác nhận bàn giao hàng &amp; trả tiền thừa (chỉ đánh dấu sau khi thực hiện thực tế)</h4>
            <div class="editor-grid editor-grid--three">
              <label>Trạng thái bàn giao hàng
                <select id="ho-status">
                  <option value="DONE" ${confirmResult.handoverStatus === 'DONE' ? 'selected' : ''}>Đã giao đủ hàng (DONE)</option>
                  <option value="NOT_DONE" ${confirmResult.handoverStatus === 'NOT_DONE' ? 'selected' : ''}>Chưa giao (NOT_DONE)</option>
                  <option value="UNKNOWN" ${confirmResult.handoverStatus === 'UNKNOWN' ? 'selected' : ''}>Chưa rõ / Giao một phần (UNKNOWN)</option>
                </select>
              </label>
              <label>Trạng thái trả tiền thừa
                <select id="ho-change" ${Number(confirmResult.changeAmount) <= 0 ? 'disabled' : ''}>
                  ${Number(confirmResult.changeAmount) <= 0
                    ? '<option value="NOT_REQUIRED" selected>Không phát sinh tiền thừa</option>'
                    : `<option value="DONE" ${confirmResult.changeStatus === 'DONE' ? 'selected' : ''}>Đã trả đủ ${formatCurrency(confirmResult.changeAmount)} (DONE)</option>
                       <option value="NOT_DONE" ${confirmResult.changeStatus === 'NOT_DONE' ? 'selected' : ''}>Chưa trả (NOT_DONE)</option>
                       <option value="UNKNOWN" ${confirmResult.changeStatus === 'UNKNOWN' ? 'selected' : ''}>Chưa rõ (UNKNOWN)</option>`}
                </select>
              </label>
              <label>Ghi chú đối soát bàn giao<input id="ho-note" placeholder="Tùy chọn" /></label>
            </div>
            <div class="editor-actions" style="margin-top:12px">
              <button type="button" class="button button--primary button--sm" id="ho-save-btn">Lưu trạng thái bàn giao / tiền thừa</button>
              <button type="button" class="button button--ghost button--sm" id="pos-done-new">Bán đơn mới</button>
            </div>
          </div>
        </div>`;
      lockedView.querySelector('#ho-save-btn').addEventListener('click', async () => {
        setErr('');
        try {
          const updated = await recordSaleHandover(confirmResult.requestCode, {
            handoverStatus: lockedView.querySelector('#ho-status').value,
            changeStatus: Number(confirmResult.changeAmount) > 0 ? lockedView.querySelector('#ho-change').value : 'NOT_REQUIRED',
            changeReturnedAmount: Number(confirmResult.changeAmount) > 0 ? Number(confirmResult.changeAmount) : 0,
            note: lockedView.querySelector('#ho-note').value.trim() || null,
          }, newOperationId());
          confirmResult = {
            ...confirmResult,
            handoverStatus: updated.handoverStatus,
            changeStatus: updated.changeStatus,
          };
          setNotice('Đã cập nhật trạng thái bàn giao hàng và trả tiền thừa.');
          renderLockedAndPaymentView();
        } catch (e) {
          setErr(escapeHtml(e.message));
        }
      });
      lockedView.querySelector('#pos-done-new').addEventListener('click', resetAll);
      return;
    }

    const sr = lockedReq;
    updateStepStrip(sr.paymentReady ? 4 : 3);
    const total = Number(sr.totalAmount || 0);
    const received = Number(sr.verifiedReceivedAmount || 0);
    const remaining = Math.max(0, total - received);
    const events = sr.paymentEvents || [];

    lockedView.innerHTML = `
      <div class="pos-layout">
        <section class="data-panel" style="padding:18px">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px">
            <h3 style="margin:0">Nội dung đã chốt (chỉ đọc)</h3>
            <span class="badge badge--info">${saleStatusLabel(sr.saleStatus)}</span>
          </div>
          <p style="margin:0 0 12px;font-size:.78rem">
            Mã yêu cầu bán: <span class="mono-code">${escapeHtml(sr.requestCode)}</span><br/>
            Khách hàng: <strong>${escapeHtml(sr.customerName)}</strong> · Phương thức: <strong>${paymentMethodLabel(sr.paymentMethod)}</strong>
          </p>
          <table class="data-table">
            <thead><tr><th>Mã</th><th>Sản phẩm</th><th>SL</th><th>Đơn giá</th><th>Thành tiền</th></tr></thead>
            <tbody>
              ${(sr.items || []).map((i) => `
                <tr>
                  <td><span class="mono-code">${escapeHtml(i.productCode)}</span></td>
                  <td>${escapeHtml(i.productName)}</td>
                  <td>${i.quantity}</td>
                  <td>${formatCurrency(i.unitPrice)}</td>
                  <td><strong>${formatCurrency(i.lineTotal)}</strong></td>
                </tr>`).join('')}
            </tbody>
          </table>
          <div style="margin-top:12px;padding:12px;background:#f8fafc;border-radius:10px;display:flex;justify-content:space-between">
            <span>Tổng tiền phải thanh toán:</span>
            <strong style="font-size:1.15rem">${formatCurrency(total)}</strong>
          </div>
          <div style="margin-top:14px">
            <button type="button" class="button button--ghost button--sm" id="goto-rec-btn">Mở Đối soát yêu cầu này (nếu hủy / đổi phương thức / lỗi mạng)</button>
          </div>
        </section>

        <section class="data-panel" style="padding:18px">
          <h3 style="margin:0 0 10px">Bước 3 · Xác minh thanh toán (${paymentMethodLabel(sr.paymentMethod)})</h3>
          <div class="notice-box ${sr.paymentReady ? 'notice-box--success' : 'notice-box--info'}">
            Đã xác minh thu: <strong>${formatCurrency(received)}</strong> · Còn thiếu: <strong>${formatCurrency(remaining)}</strong> · Tiền thừa dự kiến: <strong>${formatCurrency(sr.changeAmount)}</strong>
          </div>

          <form id="pay-form" class="data-editor" style="padding:14px;margin-bottom:14px">
            ${total === 0 ? `
              <p style="margin:0 0 10px;font-size:.8rem">Đơn hàng có tổng tiền 0 ₫. Nhấn nút dưới để xác nhận không cần thu tiền trước khi lập hóa đơn.</p>
              <button type="button" class="button button--primary button--sm" id="pay-zero-btn">Xác nhận đơn 0 ₫</button>
            ` : `
              ${sr.paymentMethod !== 'CASH' ? '<p class="notice-box notice-box--warn" style="margin-bottom:10px">Chuyển khoản / Thẻ: Chỉ xác minh khi đã kiểm chứng trực tiếp trên tài khoản cửa hàng hoặc thiết bị thanh toán (không nhập số thẻ đầy đủ, CVV, PIN).</p>' : ''}
              <div class="editor-grid">
                <label>Số tiền thực nhận lần này (VNĐ) *<input id="pay-amt" type="number" min="0" step="1" value="${remaining}" required /></label>
                <label>Trạng thái xác minh *
                  <select id="pay-status">
                    <option value="CONFIRMED">Đã xác minh khớp thực tế (CONFIRMED)</option>
                    <option value="PENDING">Chờ xác minh thêm (PENDING)</option>
                    <option value="UNKNOWN">Chưa rõ kết quả (UNKNOWN)</option>
                  </select>
                </label>
                ${sr.paymentMethod !== 'CASH' ? '<label>Mã tham chiếu giao dịch (4 số cuối / mã GD)<input id="pay-ref" maxlength="150" placeholder="Không nhập số thẻ đầy đủ" /></label>' : ''}
                <label>Ghi chú / căn cứ xác minh<input id="pay-note" maxlength="500" placeholder="VD: Đếm tiền mặt đủ / Biến động TK" /></label>
              </div>
              <div class="editor-actions" style="margin-top:10px">
                <button type="submit" class="button button--primary button--sm" id="pay-submit-btn">Ghi nhận &amp; xác minh thanh toán</button>
              </div>
            `}
          </form>

          ${events.length ? `
            <h4 style="margin:0 0 8px">Lịch sử sự kiện thanh toán</h4>
            <table class="data-table" style="margin-bottom:14px">
              <thead><tr><th>Loại</th><th>Số tiền</th><th>Trạng thái</th><th>Tham chiếu</th><th>Thao tác</th></tr></thead>
              <tbody>
                ${events.map((ev) => `
                  <tr>
                    <td>${escapeHtml(ev.eventType)}</td>
                    <td>${ev.amount != null ? formatCurrency(ev.amount) : '—'}</td>
                    <td><span class="badge ${ev.verificationStatus === 'CONFIRMED' ? 'badge--ok' : (ev.verificationStatus === 'UNKNOWN' ? 'badge--danger' : 'badge--warn')}">${escapeHtml(ev.verificationStatus)}</span></td>
                    <td><small>${escapeHtml(ev.externalReference || ev.evidenceNote || '—')}</small></td>
                    <td>${ev.verificationStatus !== 'CONFIRMED' ? `<button type="button" class="table-action" data-verify-ev="${ev.id}">Xác nhận đủ</button>` : '—'}</td>
                  </tr>`).join('')}
              </tbody>
            </table>` : ''}

          <h3 style="margin:0 0 10px">Bước 4 · Xác nhận bán hàng &amp; Lập hóa đơn</h3>
          <button type="button" class="button button--primary button--full" id="pos-confirm-btn" ${sr.paymentReady ? '' : 'disabled'}>
            Xác nhận bán hàng, trừ kho &amp; lập hóa đơn
          </button>
        </section>
      </div>`;

    lockedView.querySelector('#goto-rec-btn').addEventListener('click', () => {
      navigate(`/sales/reconciliation?code=${encodeURIComponent(sr.requestCode)}`);
    });

    const zeroBtn = lockedView.querySelector('#pay-zero-btn');
    if (zeroBtn) {
      zeroBtn.addEventListener('click', async () => {
        setErr('');
        try {
          lockedReq = await recordSalePayment(sr.requestCode, {
            eventType: 'RECEIVE',
            amount: 0,
            verificationStatus: 'CONFIRMED',
            evidenceNote: 'Giao dịch tổng tiền 0 đồng — không cần thu tiền.',
          }, payOpId);
          payOpId = newOperationId();
          renderLockedAndPaymentView();
        } catch (e) {
          setErr(escapeHtml(e.message));
        }
      });
    }

    const payForm = lockedView.querySelector('#pay-form');
    if (payForm && total > 0) {
      payForm.addEventListener('submit', async (e) => {
        e.preventDefault();
        setErr('');
        const submitBtn = lockedView.querySelector('#pay-submit-btn');
        submitBtn.disabled = true;
        try {
          lockedReq = await recordSalePayment(sr.requestCode, {
            eventType: 'RECEIVE',
            amount: Number(lockedView.querySelector('#pay-amt').value),
            verificationStatus: lockedView.querySelector('#pay-status').value,
            externalReference: lockedView.querySelector('#pay-ref')?.value.trim() || null,
            evidenceNote: lockedView.querySelector('#pay-note')?.value.trim() || null,
          }, payOpId);
          payOpId = newOperationId();
          if (lockedReq.saleStatus === 'CHO_DOI_SOAT') {
            setNotice('Yêu cầu đã chuyển sang trạng thái Chờ đối soát do khoản thu không khớp hoặc chưa rõ. Vui lòng kiểm tra tại màn hình Đối soát.');
          } else {
            setNotice('Đã ghi nhận xác minh thanh toán.');
          }
          renderLockedAndPaymentView();
        } catch (err) {
          if (err.status === 400 || err.status === 409) payOpId = newOperationId();
          setErr(escapeHtml(err.message));
        } finally {
          submitBtn.disabled = false;
        }
      });
    }

    lockedView.querySelectorAll('[data-verify-ev]').forEach((btn) => {
      btn.addEventListener('click', async () => {
        const ev = events.find((x) => x.id === Number(btn.dataset.verifyEv));
        if (!ev) return;
        setErr('');
        try {
          lockedReq = await updateSalePayment(sr.requestCode, ev.id, {
            amount: ev.amount ?? total,
            verificationStatus: 'CONFIRMED',
            evidenceNote: 'Xác minh lại khớp thực tế',
          }, newOperationId());
          renderLockedAndPaymentView();
        } catch (err) {
          setErr(escapeHtml(err.message));
        }
      });
    });

    lockedView.querySelector('#pos-confirm-btn').addEventListener('click', async () => {
      const btn = lockedView.querySelector('#pos-confirm-btn');
      setErr('');
      btn.disabled = true;
      btn.textContent = 'Đang xác nhận…';
      try {
        confirmResult = await confirmSaleRequest(sr.requestCode, confirmOpId);
        renderLockedAndPaymentView();
      } catch (err) {
        setErr(`${escapeHtml(err.message)} <a href="/sales/reconciliation?code=${encodeURIComponent(sr.requestCode)}" data-link style="font-weight:700;margin-left:8px">Mở Đối soát yêu cầu ${escapeHtml(sr.requestCode)} →</a>`);
        btn.disabled = false;
        btn.textContent = 'Xác nhận bán hàng, trừ kho & lập hóa đơn';
      }
    });
  }

  function resetAll() {
    cart = [];
    lockedReq = null;
    confirmResult = null;
    lockOpId = newOperationId();
    payOpId = newOperationId();
    confirmOpId = newOperationId();
    step1View.hidden = false;
    lockedView.hidden = true;
    setErr('');
    setNotice('');
    updateStepStrip(1);
    renderCart();
    loadProducts(0);
  }

  root.querySelector('#pos-reset-all').addEventListener('click', resetAll);
  root.querySelector('#pos-pro-filter').addEventListener('submit', (e) => { e.preventDefault(); loadProducts(0); });
  root.querySelector('#pos-cus-search-btn').addEventListener('click', () => loadCustomersDropdown());
  root.querySelector('#pos-quick-cus-btn').addEventListener('click', () => {
    root.querySelector('#pos-quick-cus-box').hidden = false;
  });
  root.querySelector('#qc-cancel').addEventListener('click', () => {
    root.querySelector('#pos-quick-cus-box').hidden = true;
  });
  root.querySelector('#qc-save').addEventListener('click', async () => {
    setErr('');
    try {
      const saved = await saveCustomer(null, {
        fullName: root.querySelector('#qc-name').value.trim(),
        phone: root.querySelector('#qc-phone').value.trim() || null,
        email: root.querySelector('#qc-email').value.trim() || null,
      }, newOperationId());
      root.querySelector('#pos-quick-cus-box').hidden = true;
      root.querySelector('#qc-name').value = '';
      root.querySelector('#qc-phone').value = '';
      root.querySelector('#qc-email').value = '';
      await loadCustomersDropdown(saved.id);
      setNotice(`Đã thêm khách hàng "${saved.fullName}" và chọn vào giỏ.`);
    } catch (e) {
      setErr(escapeHtml(e.message));
    }
  });

  root.querySelector('#pos-lock-btn').addEventListener('click', async () => {
    setErr('');
    setNotice('');
    if (!cart.length) {
      setErr('Giỏ hàng phải có ít nhất một sản phẩm trước khi chốt yêu cầu bán.');
      return;
    }
    const lockBtn = root.querySelector('#pos-lock-btn');
    lockBtn.disabled = true;
    updateStepStrip(2);
    try {
      const customerVal = root.querySelector('#pos-cus-select').value;
      lockedReq = await lockSaleRequest({
        customerId: customerVal ? Number(customerVal) : null,
        paymentMethod: root.querySelector('#pos-method').value,
        items: cart.map((c) => ({
          productId: c.productId,
          quantity: c.quantity,
          expectedUnitPrice: c.unitPrice,
        })),
      }, lockOpId);
      setNotice('Đã chốt yêu cầu bán hàng. Hãy kiểm tra và xác minh khoản thanh toán từ khách.');
      renderLockedAndPaymentView();
    } catch (err) {
      updateStepStrip(1);
      if (err.errorCode === 'PRICE_CHANGED') {
        lockOpId = newOperationId();
        await loadProducts(proPage);
        const match = products.find((p) => p.id === err.details?.productId);
        if (match) {
          const line = cart.find((c) => c.productId === match.id);
          if (line) line.unitPrice = Number(match.salePrice);
          renderCart();
        }
        setErr(`${escapeHtml(err.message)} Giỏ hàng đã được cập nhật giá mới; vui lòng thống nhất lại với khách trước khi chốt.`);
      } else {
        if (err.status === 400 || err.status === 409) lockOpId = newOperationId();
        setErr(escapeHtml(err.message));
      }
    } finally {
      lockBtn.disabled = false;
    }
  });

  await Promise.all([loadCategories(), loadCustomersDropdown()]);
  renderCart();
  await loadProducts(0);
}
