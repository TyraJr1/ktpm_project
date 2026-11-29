import {
  confirmSaleRequest, listCustomers, listSalesCategories, listSalesProducts,
  lockSaleRequest, recordSaleHandover, recordSalePayment, saveCustomer, updateSalePayment,
} from '../api/client.js';
import { renderSalesShell } from '../components/SalesShell.js';
import {
  escapeHtml, formatCurrency, newOperationId, paymentMethodLabel, saleStatusLabel,
} from '../utils/format.js';
import { resolveProductImageUrl } from '../utils/productImage.js';
import { navigate } from '../utils/router.js';
import { bindSalesPagination, renderSalesPaginationHtml, salesIcon } from '../utils/salesUi.js';
import { displayName } from '../utils/userDisplay.js';

const POS_STEPS = [
  { step: 1, label: 'Lập giỏ hàng' },
  { step: 2, label: 'Chốt yêu cầu bán hàng' },
  { step: 3, label: 'Xác minh thanh toán' },
  { step: 4, label: 'Xác nhận bán và lập hóa đơn' },
];

export async function renderSalesOrderPage(root, auth) {
  const staffDisplay = auth.username || displayName(auth);

  renderSalesShell(root, auth, `
    <div class="sales-stepper" id="pos-steps" aria-label="Tiến trình bán hàng">
      ${POS_STEPS.map((s, idx) => `
        ${idx > 0 ? `<div class="sales-step__line" data-step-line="${idx}"></div>` : ''}
        <div class="sales-step ${s.step === 1 ? 'is-active' : ''}" data-step="${s.step}">
          <span class="sales-step__num" data-step-num="${s.step}">${s.step}</span>
          <span class="sales-step__label">${s.label}</span>
        </div>
      `).join('')}
    </div>

    <div class="sales-alert" id="pos-error" role="alert" hidden></div>
    <div class="sales-notice" id="pos-notice" hidden></div>

    <div id="pos-step1-view" class="sales-pos-grid">
      <section class="sales-card">
        <div class="sales-card__head">
          <h2 class="sales-card__title">${salesIcon('box')}<span>Danh sách sản phẩm</span></h2>
        </div>

        <form class="sales-filter-row" id="pos-pro-filter">
          <div class="sales-search-wrap">
            ${salesIcon('search')}
            <input class="sales-input" id="pos-q" placeholder="Tìm theo mã sản phẩm hoặc tên sản phẩm…" />
          </div>
          <select class="sales-select" id="pos-cat" aria-label="Danh mục sản phẩm">
            <option value="">Tất cả danh mục</option>
          </select>
          <button type="submit" class="sales-btn sales-btn--outline">Tìm</button>
        </form>

        <div id="pos-pro-wrap"></div>
      </section>

      <section class="sales-card">
        <div class="sales-card__head">
          <h2 class="sales-card__title">${salesIcon('doc')}<span>Thông tin giao dịch</span></h2>
          <span class="sales-badge sales-badge--info" id="pos-status-pill">${salesIcon('clock')}<span>Trạng thái: Đang lập giỏ hàng</span></span>
        </div>

        <div class="sales-info-strip">
          <span>Mã yêu cầu: <strong>Chưa tạo</strong></span>
          <span>Nhân viên: <strong>${escapeHtml(staffDisplay)}</strong></span>
        </div>

        <div style="margin-bottom:12px">
          <div class="sales-section-label">${salesIcon('user')}<span>Khách hàng</span></div>
          <div class="sales-customer-bar">
            <div class="sales-radio-group">
              <label class="sales-radio">
                <input type="radio" name="pos-cus-mode" value="retail" checked />
                <span>Khách mua lẻ</span>
              </label>
              <label class="sales-radio">
                <input type="radio" name="pos-cus-mode" value="existing" />
                <span>Chọn khách hàng</span>
              </label>
            </div>
            <button type="button" class="sales-btn sales-btn--outline-blue sales-btn--sm" id="pos-quick-cus-btn">
              ${salesIcon('plus')}<span>Thêm khách hàng mới</span>
            </button>
          </div>

          <div class="sales-inline-box" id="pos-cus-picker" hidden>
            <div style="display:flex;gap:8px;margin-bottom:8px">
              <div class="sales-search-wrap">
                ${salesIcon('search')}
                <input class="sales-input" id="pos-cus-search" placeholder="Lọc theo tên / SĐT khách hàng…" />
              </div>
              <button type="button" class="sales-btn sales-btn--outline sales-btn--sm" id="pos-cus-search-btn">Tìm</button>
            </div>
            <select class="sales-select" id="pos-cus-select" aria-label="Chọn khách hàng">
              <option value="">-- Chọn khách hàng --</option>
            </select>
          </div>

          <div class="sales-inline-box" id="pos-quick-cus-box" hidden>
            <div class="sales-section-label" style="margin-bottom:8px"><span>Thêm hồ sơ khách hàng nhanh</span></div>
            <div class="sales-inline-grid">
              <label class="sales-field-label">Họ tên *<input class="sales-input" id="qc-name" maxlength="150" /></label>
              <label class="sales-field-label">Số điện thoại<input class="sales-input" id="qc-phone" maxlength="20" /></label>
              <label class="sales-field-label">Email<input class="sales-input" id="qc-email" maxlength="254" /></label>
            </div>
            <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:10px">
              <button type="button" class="sales-btn sales-btn--outline sales-btn--sm" id="qc-cancel">Đóng</button>
              <button type="button" class="sales-btn sales-btn--primary sales-btn--sm" id="qc-save">Lưu khách hàng</button>
            </div>
          </div>
        </div>

        <div style="margin-bottom:12px">
          <div class="sales-section-label">${salesIcon('cart')}<span>Giỏ hàng (<span id="pos-cart-count">0</span> sản phẩm)</span></div>
          <div id="pos-cart-wrap"></div>
        </div>

        <div class="sales-total-bar">
          <span>Tổng tiền</span>
          <strong id="pos-cart-total">0 ₫</strong>
        </div>

        <div style="margin-bottom:12px">
          <div class="sales-section-label">${salesIcon('card')}<span>Phương thức thanh toán</span></div>
          <div class="sales-pay-list" id="pos-method-list">
            <label class="sales-pay-row is-selected">
              <input type="radio" name="pos-method" value="CASH" checked />
              ${salesIcon('cash')}
              <span>Tiền mặt</span>
            </label>
            <label class="sales-pay-row">
              <input type="radio" name="pos-method" value="TRANSFER" />
              ${salesIcon('bank')}
              <span>Chuyển khoản</span>
            </label>
            <label class="sales-pay-row">
              <input type="radio" name="pos-method" value="CARD" />
              ${salesIcon('card')}
              <span>Thẻ</span>
            </label>
          </div>
        </div>

        <div class="sales-action-row">
          <button type="button" class="sales-btn sales-btn--outline sales-btn--lg" id="pos-clear-cart">
            ${salesIcon('trash')}<span>Xóa giỏ hàng</span>
          </button>
          <button type="button" class="sales-btn sales-btn--primary sales-btn--lg sales-btn--full" id="pos-lock-btn">
            ${salesIcon('doc')}<span>Chốt yêu cầu bán hàng</span>
          </button>
        </div>
      </section>
    </div>

    <div id="pos-locked-view" hidden></div>
  `, {
    active: 'Bán hàng tại quầy',
    title: 'Bán hàng tại quầy và thanh toán',
    titleIcon: 'cart',
    headerActions: `
      <a class="sales-btn sales-btn--outline sales-btn--sm" href="/sales/reconciliation" data-link>${salesIcon('reconcile')}<span>Đối soát giao dịch</span></a>
      <button type="button" class="sales-btn sales-btn--outline sales-btn--sm" id="pos-reset-all">${salesIcon('refresh')}<span>Giao dịch mới</span></button>
    `,
  });

  let proPage = 0;
  let proSize = 10;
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

  const getCustomerMode = () => root.querySelector('input[name="pos-cus-mode"]:checked')?.value || 'retail';
  const getPaymentMethod = () => root.querySelector('input[name="pos-method"]:checked')?.value || 'CASH';

  const updateStepStrip = (activeStep) => {
    const completedAll = activeStep === 4 && Boolean(confirmResult);
    root.querySelectorAll('#pos-steps .sales-step').forEach((el) => {
      const s = Number(el.dataset.step);
      const isDone = s < activeStep || completedAll;
      const isActive = !completedAll && s === activeStep;
      el.classList.toggle('is-active', isActive);
      el.classList.toggle('is-done', isDone);
      const numEl = el.querySelector('[data-step-num]');
      if (numEl) {
        numEl.innerHTML = isDone ? salesIcon('check') : String(s);
      }
    });
    root.querySelectorAll('#pos-steps [data-step-line]').forEach((line) => {
      const idx = Number(line.dataset.stepLine);
      line.classList.toggle('is-done', idx < activeStep || completedAll);
    });
  };

  async function loadCategories() {
    try {
      const cats = await listSalesCategories();
      root.querySelector('#pos-cat').innerHTML = '<option value="">Tất cả danh mục</option>'
        + (cats || []).map((c) => `<option value="${c.id}">${escapeHtml(c.name)}</option>`).join('');
    } catch {
      // ignore optional category filter load failure
    }
  }

  async function loadCustomersDropdown(selectedId = null) {
    try {
      const res = await listCustomers({ query: root.querySelector('#pos-cus-search').value.trim(), page: 0, size: 50 });
      const sel = root.querySelector('#pos-cus-select');
      sel.innerHTML = '<option value="">-- Chọn khách hàng --</option>'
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
    const countEl = root.querySelector('#pos-cart-count');
    countEl.textContent = String(cart.length);

    if (!cart.length) {
      wrap.innerHTML = '<div class="sales-table-wrap"><div class="sales-empty">Giỏ hàng đang trống. Chọn sản phẩm bên trái để thêm vào giỏ.</div></div>';
      totalEl.textContent = formatCurrency(0);
      return;
    }

    let total = 0;
    wrap.innerHTML = `
      <div class="sales-table-wrap">
        <table class="sales-table">
          <thead>
            <tr>
              <th class="is-center" style="width:40px">STT</th>
              <th>Tên sản phẩm</th>
              <th class="is-num">Đơn giá</th>
              <th class="is-center" style="width:102px">Số lượng</th>
              <th class="is-num">Thành tiền</th>
              <th class="is-center" style="width:46px">Xóa</th>
            </tr>
          </thead>
          <tbody>
            ${cart.map((item, idx) => {
              const lineTotal = item.unitPrice * item.quantity;
              total += lineTotal;
              return `
                <tr>
                  <td class="is-center">${idx + 1}</td>
                  <td>
                    <strong>${escapeHtml(item.name)}</strong>
                    <div style="font-size:0.7rem;color:#64748b">${escapeHtml(item.code)} · ${escapeHtml(item.unit)} (Tồn: ${item.stockQuantity})</div>
                  </td>
                  <td class="is-num">${formatCurrency(item.unitPrice)}</td>
                  <td class="is-center">
                    <div class="sales-qty">
                      <button type="button" class="sales-qty__btn" data-cart-dec="${idx}" aria-label="Giảm số lượng">−</button>
                      <input type="number" class="sales-qty__input" min="1" max="${item.stockQuantity}" value="${item.quantity}" data-cart-qty="${idx}" aria-label="Số lượng" />
                      <button type="button" class="sales-qty__btn" data-cart-inc="${idx}" aria-label="Tăng số lượng">+</button>
                    </div>
                  </td>
                  <td class="is-num"><strong>${formatCurrency(lineTotal)}</strong></td>
                  <td class="is-center">
                    <button type="button" class="sales-icon-btn" data-cart-rm="${idx}" title="Xóa sản phẩm" aria-label="Xóa sản phẩm">${salesIcon('trash')}</button>
                  </td>
                </tr>`;
            }).join('')}
          </tbody>
        </table>
      </div>`;
    totalEl.textContent = formatCurrency(total);

    const updateQty = (idx, nextQty) => {
      const item = cart[idx];
      if (!item) return false;
      if (!Number.isInteger(nextQty) || nextQty < 1) {
        setErr('Số lượng bán phải là số nguyên dương (≥ 1).');
        return false;
      }
      if (nextQty > item.stockQuantity) {
        setErr(`Sản phẩm "${item.name}" chỉ còn tồn ${item.stockQuantity}.`);
        return false;
      }
      setErr('');
      item.quantity = nextQty;
      lockOpId = newOperationId();
      renderCart();
      return true;
    };

    wrap.querySelectorAll('[data-cart-dec]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const idx = Number(btn.dataset.cartDec);
        const item = cart[idx];
        if (!item) return;
        if (item.quantity <= 1) {
          cart.splice(idx, 1);
          lockOpId = newOperationId();
          setErr('');
          renderCart();
        } else {
          updateQty(idx, item.quantity - 1);
        }
      });
    });

    wrap.querySelectorAll('[data-cart-inc]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const idx = Number(btn.dataset.cartInc);
        const item = cart[idx];
        if (item) updateQty(idx, item.quantity + 1);
      });
    });

    wrap.querySelectorAll('[data-cart-qty]').forEach((input) => {
      input.addEventListener('change', () => {
        const idx = Number(input.dataset.cartQty);
        const raw = Number(input.value);
        if (!updateQty(idx, raw) && cart[idx]) {
          input.value = String(cart[idx].quantity);
        }
      });
    });

    wrap.querySelectorAll('[data-cart-rm]').forEach((btn) => {
      btn.addEventListener('click', () => {
        cart.splice(Number(btn.dataset.cartRm), 1);
        lockOpId = newOperationId();
        setErr('');
        renderCart();
      });
    });
  }

  async function loadProducts(page = 0) {
    proPage = page;
    const wrap = root.querySelector('#pos-pro-wrap');
    wrap.innerHTML = '<div class="sales-empty">Đang tải sản phẩm…</div>';
    try {
      const res = await listSalesProducts({
        query: root.querySelector('#pos-q').value.trim(),
        categoryId: root.querySelector('#pos-cat').value,
        page,
        size: proSize,
      });
      products = res.content || [];
      if (!products.length) {
        wrap.innerHTML = '<div class="sales-table-wrap"><div class="sales-empty">Không tìm thấy sản phẩm đang kinh doanh nào phù hợp.</div></div>';
        return;
      }
      wrap.innerHTML = `
        <div class="sales-table-wrap">
          <table class="sales-table">
            <thead>
              <tr>
                <th class="is-center" style="width:44px">STT</th>
                <th>Mã sản phẩm</th>
                <th>Tên sản phẩm</th>
                <th>Đơn vị tính</th>
                <th class="is-num">Giá bán</th>
                <th class="is-num">Tồn kho</th>
                <th class="is-center" style="width:94px">Thao tác</th>
              </tr>
            </thead>
            <tbody>
              ${products.map((p, idx) => {
                const imgUrl = p.imagePath ? resolveProductImageUrl(p.imagePath) : '';
                return `
                  <tr>
                    <td class="is-center">${proPage * proSize + idx + 1}</td>
                    <td><span class="sales-mono">${escapeHtml(p.code)}</span></td>
                    <td>
                      <div class="sales-pro-cell">
                        ${imgUrl ? `<img class="sales-pro-thumb" src="${escapeHtml(imgUrl)}" alt="" loading="lazy" onerror="this.style.display='none'" />` : ''}
                        <span>${escapeHtml(p.name)}</span>
                      </div>
                    </td>
                    <td>${escapeHtml(p.unit)}</td>
                    <td class="is-num"><strong>${formatCurrency(p.salePrice)}</strong></td>
                    <td class="is-num">${p.stockQuantity}</td>
                    <td class="is-center">
                      <button type="button" class="sales-add-btn" data-add-pro="${p.id}" ${p.stockQuantity <= 0 ? 'disabled' : ''}>
                        ${salesIcon('cart')}<span>${p.stockQuantity <= 0 ? 'Hết' : 'Thêm'}</span>
                      </button>
                    </td>
                  </tr>`;
              }).join('')}
            </tbody>
          </table>
        </div>
        ${renderSalesPaginationHtml(res, { noun: 'sản phẩm', pageSize: proSize, idPrefix: 'pospro' })}`;

      bindSalesPagination(wrap, {
        onPageChange: (p) => loadProducts(p),
        onSizeChange: (s) => { proSize = s; loadProducts(0); },
      });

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
        <section class="sales-card">
          <div class="sales-card__head">
            <h2 class="sales-card__title">${salesIcon('receipt')}<span>Hóa đơn hoàn tất</span></h2>
            <span class="sales-badge sales-badge--success">${salesIcon('check')}<span>Hoàn tất</span></span>
          </div>

          <div class="sales-notice sales-notice--success">
            <strong>Xác nhận bán hàng thành công!</strong> Đã ghi nhận đơn hàng <strong>${escapeHtml(confirmResult.orderCode)}</strong>, hóa đơn <strong>${escapeHtml(confirmResult.invoiceCode)}</strong> và trừ tồn kho đồng bộ.
          </div>

          <div class="sales-meta-grid">
            <div class="sales-meta-col">
              <div class="sales-meta-row"><span>Mã yêu cầu bán:</span><strong class="sales-mono">${escapeHtml(confirmResult.requestCode)}</strong></div>
              <div class="sales-meta-row"><span>Mã hóa đơn:</span><strong class="sales-code-link">${escapeHtml(confirmResult.invoiceCode)}</strong></div>
            </div>
            <div class="sales-meta-col">
              <div class="sales-meta-row"><span>Thực thu (${paymentMethodLabel(confirmResult.paymentMethod)}):</span><strong>${formatCurrency(confirmResult.verifiedReceivedAmount)}</strong></div>
              <div class="sales-meta-row"><span>Tiền thừa trả khách:</span><strong>${formatCurrency(confirmResult.changeAmount)}</strong></div>
            </div>
          </div>

          <div class="sales-table-wrap" style="margin-bottom:14px">
            <table class="sales-table">
              <thead>
                <tr>
                  <th class="is-center" style="width:44px">STT</th>
                  <th>Mã sản phẩm</th>
                  <th>Tên sản phẩm</th>
                  <th>Đơn vị</th>
                  <th class="is-num">SL</th>
                  <th class="is-num">Đơn giá</th>
                  <th class="is-num">Thành tiền</th>
                </tr>
              </thead>
              <tbody>
                ${(inv?.items || []).map((it, idx) => `
                  <tr>
                    <td class="is-center">${idx + 1}</td>
                    <td><span class="sales-mono">${escapeHtml(it.productCode)}</span></td>
                    <td>${escapeHtml(it.productName)}</td>
                    <td>${escapeHtml(it.unit)}</td>
                    <td class="is-num">${it.quantity}</td>
                    <td class="is-num">${formatCurrency(it.unitPrice)}</td>
                    <td class="is-num"><strong>${formatCurrency(it.lineTotal)}</strong></td>
                  </tr>`).join('')}
              </tbody>
            </table>
          </div>

          <div class="sales-inline-box" style="margin-bottom:0">
            <div class="sales-section-label"><span>Xác nhận bàn giao hàng &amp; trả tiền thừa (chỉ đánh dấu sau khi thực hiện thực tế)</span></div>
            <div class="sales-inline-grid">
              <label class="sales-field-label">Trạng thái bàn giao hàng
                <select class="sales-select" id="ho-status">
                  <option value="DONE" ${confirmResult.handoverStatus === 'DONE' ? 'selected' : ''}>Đã giao đủ hàng (DONE)</option>
                  <option value="NOT_DONE" ${confirmResult.handoverStatus === 'NOT_DONE' ? 'selected' : ''}>Chưa giao (NOT_DONE)</option>
                  <option value="UNKNOWN" ${confirmResult.handoverStatus === 'UNKNOWN' ? 'selected' : ''}>Chưa rõ / Giao một phần (UNKNOWN)</option>
                </select>
              </label>
              <label class="sales-field-label">Trạng thái trả tiền thừa
                <select class="sales-select" id="ho-change" ${Number(confirmResult.changeAmount) <= 0 ? 'disabled' : ''}>
                  ${Number(confirmResult.changeAmount) <= 0
                    ? '<option value="NOT_REQUIRED" selected>Không phát sinh tiền thừa</option>'
                    : `<option value="DONE" ${confirmResult.changeStatus === 'DONE' ? 'selected' : ''}>Đã trả đủ ${formatCurrency(confirmResult.changeAmount)} (DONE)</option>
                       <option value="NOT_DONE" ${confirmResult.changeStatus === 'NOT_DONE' ? 'selected' : ''}>Chưa trả (NOT_DONE)</option>
                       <option value="UNKNOWN" ${confirmResult.changeStatus === 'UNKNOWN' ? 'selected' : ''}>Chưa rõ (UNKNOWN)</option>`}
                </select>
              </label>
              <label class="sales-field-label">Ghi chú đối soát bàn giao
                <input class="sales-input" id="ho-note" placeholder="Tùy chọn" />
              </label>
            </div>
            <div style="display:flex;justify-content:flex-end;gap:8px;margin-top:12px;flex-wrap:wrap">
              <button type="button" class="sales-btn sales-btn--outline" id="pos-done-new">${salesIcon('plus')}<span>Bán đơn mới</span></button>
              <button type="button" class="sales-btn sales-btn--primary" id="ho-save-btn">${salesIcon('check')}<span>Lưu trạng thái bàn giao / tiền thừa</span></button>
            </div>
          </div>
        </section>`;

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
      <div class="sales-pos-grid">
        <section class="sales-card">
          <div class="sales-card__head">
            <h2 class="sales-card__title">${salesIcon('doc')}<span>Nội dung đã chốt (chỉ đọc)</span></h2>
            <span class="sales-badge sales-badge--info">${saleStatusLabel(sr.saleStatus)}</span>
          </div>

          <div class="sales-info-strip">
            <span>Mã yêu cầu: <strong class="sales-mono">${escapeHtml(sr.requestCode)}</strong></span>
            <span>Khách hàng: <strong>${escapeHtml(sr.customerName)}</strong></span>
            <span>Phương thức: <strong>${paymentMethodLabel(sr.paymentMethod)}</strong></span>
          </div>

          <div class="sales-table-wrap">
            <table class="sales-table">
              <thead>
                <tr>
                  <th class="is-center" style="width:40px">STT</th>
                  <th>Mã SP</th>
                  <th>Sản phẩm</th>
                  <th class="is-num">SL</th>
                  <th class="is-num">Đơn giá</th>
                  <th class="is-num">Thành tiền</th>
                </tr>
              </thead>
              <tbody>
                ${(sr.items || []).map((i, idx) => `
                  <tr>
                    <td class="is-center">${idx + 1}</td>
                    <td><span class="sales-mono">${escapeHtml(i.productCode)}</span></td>
                    <td>${escapeHtml(i.productName)}</td>
                    <td class="is-num">${i.quantity}</td>
                    <td class="is-num">${formatCurrency(i.unitPrice)}</td>
                    <td class="is-num"><strong>${formatCurrency(i.lineTotal)}</strong></td>
                  </tr>`).join('')}
              </tbody>
            </table>
          </div>

          <div class="sales-total-bar">
            <span>Tổng tiền phải thanh toán</span>
            <strong>${formatCurrency(total)}</strong>
          </div>

          <button type="button" class="sales-btn sales-btn--outline sales-btn--sm" id="goto-rec-btn">
            ${salesIcon('reconcile')}<span>Mở Đối soát yêu cầu này (nếu hủy / đổi phương thức / lỗi mạng)</span>
          </button>
        </section>

        <section class="sales-card">
          <div class="sales-card__head">
            <h2 class="sales-card__title">${salesIcon('card')}<span>Bước 3 · Xác minh thanh toán (${paymentMethodLabel(sr.paymentMethod)})</span></h2>
          </div>

          <div class="sales-notice ${sr.paymentReady ? 'sales-notice--success' : ''}">
            Đã xác minh thu: <strong>${formatCurrency(received)}</strong> · Còn thiếu: <strong>${formatCurrency(remaining)}</strong> · Tiền thừa dự kiến: <strong>${formatCurrency(sr.changeAmount)}</strong>
          </div>

          <form id="pay-form" class="sales-inline-box">
            ${total === 0 ? `
              <p style="margin:0 0 10px;font-size:0.79rem;color:#334155">Đơn hàng có tổng tiền 0 ₫. Nhấn nút dưới để xác nhận không cần thu tiền trước khi lập hóa đơn.</p>
              <button type="button" class="sales-btn sales-btn--primary sales-btn--sm" id="pay-zero-btn">Xác nhận đơn 0 ₫</button>
            ` : `
              ${sr.paymentMethod !== 'CASH' ? '<div class="sales-notice sales-notice--warn" style="margin-bottom:10px">Chuyển khoản / Thẻ: Chỉ xác minh khi đã kiểm chứng trực tiếp trên tài khoản cửa hàng hoặc thiết bị thanh toán (không nhập số thẻ đầy đủ, CVV, PIN).</div>' : ''}
              <div class="sales-filter-grid">
                <label class="sales-field-label">Số tiền thực nhận lần này (VNĐ) *
                  <input class="sales-input" id="pay-amt" type="number" min="0" step="1" value="${remaining}" required />
                </label>
                <label class="sales-field-label">Trạng thái xác minh *
                  <select class="sales-select" id="pay-status">
                    <option value="CONFIRMED">Đã xác minh khớp thực tế (CONFIRMED)</option>
                    <option value="PENDING">Chờ xác minh thêm (PENDING)</option>
                    <option value="UNKNOWN">Chưa rõ kết quả (UNKNOWN)</option>
                  </select>
                </label>
                ${sr.paymentMethod !== 'CASH' ? '<label class="sales-field-label">Mã tham chiếu giao dịch (4 số cuối / mã GD)<input class="sales-input" id="pay-ref" maxlength="150" placeholder="Không nhập số thẻ đầy đủ" /></label>' : ''}
                <label class="sales-field-label" style="${sr.paymentMethod === 'CASH' ? 'grid-column:1 / -1' : ''}">Ghi chú / căn cứ xác minh
                  <input class="sales-input" id="pay-note" maxlength="500" placeholder="VD: Đếm tiền mặt đủ / Biến động TK" />
                </label>
              </div>
              <div style="display:flex;justify-content:flex-end;margin-top:10px">
                <button type="submit" class="sales-btn sales-btn--primary" id="pay-submit-btn">Ghi nhận &amp; xác minh thanh toán</button>
              </div>
            `}
          </form>

          ${events.length ? `
            <div class="sales-section-label" style="margin-top:4px"><span>Lịch sử sự kiện thanh toán</span></div>
            <div class="sales-table-wrap" style="margin-bottom:14px">
              <table class="sales-table">
                <thead><tr><th>Loại</th><th class="is-num">Số tiền</th><th>Trạng thái</th><th>Tham chiếu</th><th class="is-center">Thao tác</th></tr></thead>
                <tbody>
                  ${events.map((ev) => `
                    <tr>
                      <td>${escapeHtml(ev.eventType)}</td>
                      <td class="is-num">${ev.amount != null ? formatCurrency(ev.amount) : '—'}</td>
                      <td><span class="sales-badge ${ev.verificationStatus === 'CONFIRMED' ? 'sales-badge--success' : (ev.verificationStatus === 'UNKNOWN' ? 'sales-badge--danger' : 'sales-badge--warning')}">${escapeHtml(ev.verificationStatus)}</span></td>
                      <td><small>${escapeHtml(ev.externalReference || ev.evidenceNote || '—')}</small></td>
                      <td class="is-center">${ev.verificationStatus !== 'CONFIRMED' ? `<button type="button" class="sales-btn sales-btn--outline-blue sales-btn--sm" data-verify-ev="${ev.id}">Xác nhận đủ</button>` : '—'}</td>
                    </tr>`).join('')}
                </tbody>
              </table>
            </div>` : ''}

          <div class="sales-section-label"><span>Bước 4 · Xác nhận bán hàng &amp; Lập hóa đơn</span></div>
          <button type="button" class="sales-btn sales-btn--primary sales-btn--lg sales-btn--full" id="pos-confirm-btn" ${sr.paymentReady ? '' : 'disabled'}>
            ${salesIcon('check')}<span>Xác nhận bán hàng, trừ kho &amp; lập hóa đơn</span>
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
        setErr(`${escapeHtml(err.message)} <a href="/sales/reconciliation?code=${encodeURIComponent(sr.requestCode)}" data-link style="font-weight:700;margin-left:8px;color:#1659e6">Mở Đối soát yêu cầu ${escapeHtml(sr.requestCode)} →</a>`);
        btn.disabled = false;
        btn.innerHTML = `${salesIcon('check')}<span>Xác nhận bán hàng, trừ kho &amp; lập hóa đơn</span>`;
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

  root.querySelectorAll('input[name="pos-cus-mode"]').forEach((radio) => {
    radio.addEventListener('change', () => {
      const isExisting = getCustomerMode() === 'existing';
      root.querySelector('#pos-cus-picker').hidden = !isExisting;
      if (!isExisting) {
        root.querySelector('#pos-cus-select').value = '';
      }
    });
  });

  root.querySelectorAll('input[name="pos-method"]').forEach((radio) => {
    radio.addEventListener('change', () => {
      root.querySelectorAll('#pos-method-list .sales-pay-row').forEach((row) => {
        row.classList.toggle('is-selected', row.querySelector('input')?.checked);
      });
    });
  });

  root.querySelector('#pos-reset-all').addEventListener('click', resetAll);
  root.querySelector('#pos-clear-cart').addEventListener('click', () => {
    if (!cart.length) return;
    cart = [];
    lockOpId = newOperationId();
    setErr('');
    renderCart();
  });

  root.querySelector('#pos-pro-filter').addEventListener('submit', (e) => {
    e.preventDefault();
    loadProducts(0);
  });
  root.querySelector('#pos-cat').addEventListener('change', () => loadProducts(0));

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
      const existingRadio = root.querySelector('input[name="pos-cus-mode"][value="existing"]');
      if (existingRadio) existingRadio.checked = true;
      root.querySelector('#pos-cus-picker').hidden = false;
      await loadCustomersDropdown(saved.id);
      setNotice(`Đã thêm khách hàng "${escapeHtml(saved.fullName)}" và chọn vào giỏ.`);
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
    const mode = getCustomerMode();
    const customerVal = mode === 'existing' ? root.querySelector('#pos-cus-select').value : '';
    if (mode === 'existing' && !customerVal) {
      setErr('Vui lòng chọn khách hàng trong danh sách hoặc chuyển về Khách mua lẻ.');
      return;
    }

    const lockBtn = root.querySelector('#pos-lock-btn');
    lockBtn.disabled = true;
    updateStepStrip(2);
    try {
      lockedReq = await lockSaleRequest({
        customerId: customerVal ? Number(customerVal) : null,
        paymentMethod: getPaymentMethod(),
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
