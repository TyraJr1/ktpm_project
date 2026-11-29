import {
  deleteCategory, deleteProduct, deleteSupplier, getInvoiceDetail, listActiveCategories,
  listCategories, listInventory, listInvoices, listProducts, listSuppliers,
  saveCategory, saveProduct, saveSupplier, updateCategoryStatus, updateProductStatus,
  updateSupplierStatus, uploadProductImage,
} from '../api/client.js';
import { renderShell } from '../components/AppShell.js';
import {
  bindPagination, escapeHtml, formatCurrency, formatDateOnly, formatDateTime,
  newOperationId, paymentMethodLabel, renderPaginationHtml, stockAlertBadge,
} from '../utils/format.js';
import { renderProductMedia, renderProductThumb } from '../utils/productImage.js';

const showErr = (box, err) => {
  box.textContent = err?.message || 'Thao tác không thành công.';
  box.hidden = false;
};

// ── 1. Danh mục sản phẩm (UC-QL02.01..05) ──
export async function renderCategoryPage(root, auth) {
  renderShell(root, auth, `
    <div class="admin-page__heading">
      <div><h2>Quản lý danh mục sản phẩm</h2><p>Tên danh mục duy nhất không phân biệt hoa/thường. Chỉ xóa được khi chưa có sản phẩm liên kết.</p></div>
      <button class="button button--primary" id="cat-add" type="button">+ Thêm danh mục</button>
    </div>
    <div class="data-editor" id="cat-editor" hidden>
      <h3 id="cat-editor-title">Thêm danh mục</h3>
      <form id="cat-form" novalidate>
        <input type="hidden" id="cat-id" />
        <input type="hidden" id="cat-rv" />
        <div class="editor-grid">
          <label>Tên danh mục *<input id="cat-name" maxlength="150" required placeholder="VD: Bút viết" /></label>
        </div>
        <div class="form-alert" id="cat-form-err" hidden></div>
        <div class="editor-actions">
          <button class="button button--primary" type="submit" id="cat-save">Lưu</button>
          <button class="button button--ghost" type="button" id="cat-cancel">Hủy</button>
        </div>
      </form>
    </div>
    <form class="data-filter" id="cat-filter">
      <input id="cat-q" placeholder="Tìm theo tên danh mục…" />
      <select id="cat-status">
        <option value="">Tất cả trạng thái</option>
        <option value="ACTIVE">Đang hoạt động</option>
        <option value="INACTIVE">Ngừng hoạt động</option>
      </select>
      <button class="button button--ghost" type="submit">Lọc</button>
      <button class="button button--ghost" type="button" id="cat-reset">Tất cả</button>
    </form>
    <div class="form-alert" id="cat-list-err" hidden></div>
    <div class="notice-box notice-box--info" id="cat-notice" hidden></div>
    <div class="data-panel"><div id="cat-table-wrap"></div></div>
  `, { active: 'Danh mục', eyebrow: 'Quản trị Danh mục' });

  let currentPage = 0;
  let editorOpId = newOperationId();
  let lastRows = [];
  const editor = root.querySelector('#cat-editor');
  const formErr = root.querySelector('#cat-form-err');
  const listErr = root.querySelector('#cat-list-err');
  const notice = root.querySelector('#cat-notice');
  const tableWrap = root.querySelector('#cat-table-wrap');

  const openEditor = (row = null) => {
    editorOpId = newOperationId();
    formErr.hidden = true;
    root.querySelector('#cat-editor-title').textContent = row ? `Cập nhật danh mục #${row.id}` : 'Thêm danh mục';
    root.querySelector('#cat-id').value = row ? String(row.id) : '';
    root.querySelector('#cat-rv').value = row ? String(row.rowVersion ?? 0) : '';
    root.querySelector('#cat-name').value = row ? row.name : '';
    editor.hidden = false;
  };

  async function load(page = 0) {
    currentPage = page;
    listErr.hidden = true;
    tableWrap.innerHTML = '<div class="empty-state">Đang tải danh mục…</div>';
    try {
      const res = await listCategories({
        query: root.querySelector('#cat-q').value.trim(),
        status: root.querySelector('#cat-status').value,
        page,
        size: 20,
      });
      lastRows = res.content || [];
      if (!lastRows.length) {
        tableWrap.innerHTML = '<div class="empty-state">Không có danh mục nào phù hợp điều kiện tìm kiếm.</div>';
        return;
      }
      tableWrap.innerHTML = `
        <table class="data-table">
          <thead><tr><th>ID</th><th>Tên danh mục</th><th>Số SP</th><th>Trạng thái</th><th>Cập nhật</th><th>Thao tác</th></tr></thead>
          <tbody>
            ${lastRows.map((c) => `
              <tr>
                <td>#${c.id}</td>
                <td><strong>${escapeHtml(c.name)}</strong></td>
                <td>${c.productCount}</td>
                <td><span class="data-status ${c.status === 'ACTIVE' ? 'is-active' : 'is-inactive'}">${c.status === 'ACTIVE' ? 'Hoạt động' : 'Ngừng hoạt động'}</span></td>
                <td>${formatDateTime(c.updatedAt)}</td>
                <td>
                  <div class="table-actions">
                    <button type="button" class="table-action" data-edit="${c.id}">Sửa</button>
                    <button type="button" class="table-action" data-toggle="${c.id}">${c.status === 'ACTIVE' ? 'Ngừng' : 'Kích hoạt'}</button>
                    <button type="button" class="table-action table-action--danger" data-del="${c.id}">Xóa</button>
                  </div>
                </td>
              </tr>`).join('')}
          </tbody>
        </table>
        ${renderPaginationHtml(res, 'cat')}`;

      bindPagination(tableWrap, (p) => load(p));
      tableWrap.querySelectorAll('[data-edit]').forEach((b) => b.addEventListener('click', () => {
        const row = lastRows.find((r) => r.id === Number(b.dataset.edit));
        if (row) openEditor(row);
      }));
      tableWrap.querySelectorAll('[data-toggle]').forEach((b) => b.addEventListener('click', async () => {
        const row = lastRows.find((r) => r.id === Number(b.dataset.toggle));
        if (!row) return;
        const nextStatus = row.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
        if (!confirm(`Xác nhận ${nextStatus === 'INACTIVE' ? 'ngừng hoạt động' : 'kích hoạt lại'} danh mục "${row.name}"?`)) return;
        try {
          await updateCategoryStatus(row.id, { status: nextStatus, rowVersion: row.rowVersion }, newOperationId());
          notice.textContent = 'Cập nhật trạng thái danh mục thành công.';
          notice.hidden = false;
          await load(currentPage);
        } catch (err) {
          showErr(listErr, err);
        }
      }));
      tableWrap.querySelectorAll('[data-del]').forEach((b) => b.addEventListener('click', async () => {
        const row = lastRows.find((r) => r.id === Number(b.dataset.del));
        if (!row) return;
        if (!confirm(`Xác nhận xóa vĩnh viễn danh mục "${row.name}"? (Chỉ xóa được khi không còn sản phẩm liên kết)`)) return;
        try {
          await deleteCategory(row.id, row.rowVersion, newOperationId());
          notice.textContent = 'Đã xóa danh mục.';
          notice.hidden = false;
          await load(currentPage);
        } catch (err) {
          showErr(listErr, err);
          if (err.errorCode === 'CATEGORY_HAS_PRODUCTS' && row.status === 'ACTIVE'
            && confirm(`${err.message}\n\nBạn có muốn chuyển danh mục "${row.name}" sang Ngừng hoạt động ngay bây giờ không?`)) {
            try {
              await updateCategoryStatus(row.id, { status: 'INACTIVE', rowVersion: row.rowVersion }, newOperationId());
              notice.textContent = `Đã chuyển danh mục "${row.name}" sang Ngừng hoạt động.`;
              notice.hidden = false;
              listErr.hidden = true;
              await load(currentPage);
            } catch (e2) {
              showErr(listErr, e2);
            }
          }
        }
      }));
    } catch (err) {
      tableWrap.innerHTML = '';
      showErr(listErr, err);
    }
  }

  root.querySelector('#cat-add').addEventListener('click', () => openEditor(null));
  root.querySelector('#cat-cancel').addEventListener('click', () => { editor.hidden = true; });
  root.querySelector('#cat-filter').addEventListener('submit', (e) => { e.preventDefault(); load(0); });
  root.querySelector('#cat-reset').addEventListener('click', () => {
    root.querySelector('#cat-q').value = '';
    root.querySelector('#cat-status').value = '';
    load(0);
  });

  root.querySelector('#cat-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    formErr.hidden = true;
    const id = root.querySelector('#cat-id').value;
    const rv = root.querySelector('#cat-rv').value;
    const name = root.querySelector('#cat-name').value.trim();
    if (!name) {
      showErr(formErr, { message: 'Tên danh mục không được để trống.' });
      return;
    }
    const saveBtn = root.querySelector('#cat-save');
    saveBtn.disabled = true;
    try {
      await saveCategory(id || null, { name, rowVersion: id ? Number(rv) : null }, editorOpId);
      editor.hidden = true;
      notice.textContent = id ? 'Cập nhật danh mục thành công.' : 'Thêm danh mục thành công.';
      notice.hidden = false;
      await load(id ? currentPage : 0);
    } catch (err) {
      if (err.status === 400 || err.status === 409) editorOpId = newOperationId();
      showErr(formErr, err);
    } finally {
      saveBtn.disabled = false;
    }
  });

  await load(0);
}

// ── 2. Sản phẩm (UC-QL03.01..04) ──
export async function renderProductPage(root, auth) {
  renderShell(root, auth, `
    <div class="admin-page__heading">
      <div><h2>Quản lý sản phẩm</h2><p>Không cho sửa trực tiếp tồn kho tại đây; sản phẩm mới tồn ban đầu = 0. Chỉ chấp nhận ảnh JPG, PNG, WEBP tối đa 5 MB.</p></div>
      <button class="button button--primary" id="pro-add" type="button">+ Thêm sản phẩm</button>
    </div>
    <div class="data-editor" id="pro-editor" hidden>
      <h3 id="pro-editor-title">Thêm sản phẩm</h3>
      <form id="pro-form" novalidate>
        <input type="hidden" id="pro-id" />
        <input type="hidden" id="pro-rv" />
        <div class="editor-grid editor-grid--three">
          <label>Mã sản phẩm *<input id="pro-code" maxlength="50" required placeholder="VD: SP009" /></label>
          <label>Tên sản phẩm *<input id="pro-name" maxlength="255" required placeholder="VD: Bút bi xanh" /></label>
          <label>Danh mục *<select id="pro-category" required></select></label>
          <label>Đơn vị tính *<input id="pro-unit" maxlength="50" required placeholder="VD: Cây" /></label>
          <label>Giá bán (VNĐ nguyên ≥ 0) *<input id="pro-price" type="number" min="0" step="1" required /></label>
          <label>Tồn hiện tại (chỉ đọc)<input id="pro-stock-ro" disabled value="0" /></label>
        </div>
        <div class="product-upload-field">
          <div id="pro-img-preview"></div>
          <div class="product-upload-field__controls">
            <label style="font-size:.74rem;font-weight:600">Ảnh sản phẩm (tùy chọn)</label>
            <div class="product-upload-field__actions">
              <input id="pro-file" type="file" accept=".jpg,.jpeg,.png,.webp,image/jpeg,image/png,image/webp" />
              <button type="button" class="button button--ghost button--sm" id="pro-clear-img">Bỏ ảnh</button>
            </div>
            <input type="hidden" id="pro-img-path" />
            <span class="product-upload-field__hint">Định dạng JPG / PNG / WEBP, dung lượng tối đa 5 MB (không hỗ trợ GIF).</span>
          </div>
        </div>
        <div class="form-alert" id="pro-form-err" hidden></div>
        <div class="editor-actions">
          <button class="button button--primary" type="submit" id="pro-save">Lưu sản phẩm</button>
          <button class="button button--ghost" type="button" id="pro-cancel">Hủy</button>
        </div>
      </form>
    </div>
    <form class="data-filter" id="pro-filter" style="grid-template-columns:minmax(200px,1fr) minmax(160px,220px) minmax(150px,190px) auto auto">
      <input id="pro-q" placeholder="Tìm theo mã hoặc tên sản phẩm…" />
      <select id="pro-cat-filter"><option value="">Tất cả danh mục</option></select>
      <select id="pro-status-filter">
        <option value="">Tất cả trạng thái</option>
        <option value="ACTIVE">Đang kinh doanh</option>
        <option value="INACTIVE">Ngừng kinh doanh</option>
      </select>
      <button class="button button--ghost" type="submit">Lọc</button>
      <button class="button button--ghost" type="button" id="pro-reset">Tất cả</button>
    </form>
    <div class="form-alert" id="pro-list-err" hidden></div>
    <div class="notice-box notice-box--info" id="pro-notice" hidden></div>
    <div class="data-panel"><div id="pro-table-wrap"></div></div>
  `, { active: 'Sản phẩm', eyebrow: 'Quản trị Sản phẩm' });

  let currentPage = 0;
  let editorOpId = newOperationId();
  let lastRows = [];
  let allCategories = [];

  const editor = root.querySelector('#pro-editor');
  const formErr = root.querySelector('#pro-form-err');
  const listErr = root.querySelector('#pro-list-err');
  const notice = root.querySelector('#pro-notice');
  const tableWrap = root.querySelector('#pro-table-wrap');
  const imgPreview = root.querySelector('#pro-img-preview');
  const imgPathInput = root.querySelector('#pro-img-path');

  const refreshImgPreview = (path, name = 'SP') => {
    imgPreview.innerHTML = renderProductThumb(path, name, 'lg');
  };

  async function loadCategoriesDropdowns(selectedInactiveCat = null) {
    const [allPage, activeList] = await Promise.all([
      listCategories({ size: 100, page: 0 }),
      listActiveCategories(),
    ]);
    allCategories = allPage.content || [];
    const filterSel = root.querySelector('#pro-cat-filter');
    const prevFilter = filterSel.value;
    filterSel.innerHTML = '<option value="">Tất cả danh mục</option>'
      + allCategories.map((c) => `<option value="${c.id}">${escapeHtml(c.name)}${c.status === 'INACTIVE' ? ' (Ngừng)' : ''}</option>`).join('');
    filterSel.value = prevFilter;

    const formSel = root.querySelector('#pro-category');
    const options = [...activeList];
    if (selectedInactiveCat && !options.some((c) => c.id === selectedInactiveCat.id)) {
      options.push(selectedInactiveCat);
    }
    formSel.innerHTML = options.map((c) =>
      `<option value="${c.id}">${escapeHtml(c.name)}${c.status === 'INACTIVE' ? ' (Đang ngừng - chỉ giữ nguyên)' : ''}</option>`
    ).join('');
  }

  const openEditor = async (row = null) => {
    editorOpId = newOperationId();
    formErr.hidden = true;
    const inactiveCat = row && row.categoryStatus === 'INACTIVE'
      ? { id: row.categoryId, name: row.categoryName, status: 'INACTIVE' }
      : null;
    await loadCategoriesDropdowns(inactiveCat);

    root.querySelector('#pro-editor-title').textContent = row ? `Cập nhật sản phẩm ${row.code}` : 'Thêm sản phẩm';
    root.querySelector('#pro-id').value = row ? String(row.id) : '';
    root.querySelector('#pro-rv').value = row ? String(row.rowVersion ?? 0) : '';
    root.querySelector('#pro-code').value = row ? row.code : '';
    root.querySelector('#pro-name').value = row ? row.name : '';
    if (row) root.querySelector('#pro-category').value = String(row.categoryId);
    root.querySelector('#pro-unit').value = row ? row.unit : '';
    root.querySelector('#pro-price').value = row ? String(row.salePrice) : '0';
    root.querySelector('#pro-stock-ro').value = row ? String(row.stockQuantity) : '0';
    imgPathInput.value = row?.imagePath || '';
    root.querySelector('#pro-file').value = '';
    refreshImgPreview(row?.imagePath || '', row?.name || 'SP');
    editor.hidden = false;
  };

  root.querySelector('#pro-file').addEventListener('change', async (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    formErr.hidden = true;
    if (file.size > 5 * 1024 * 1024) {
      showErr(formErr, { message: 'Kích thước ảnh vượt quá giới hạn tối đa 5 MB.' });
      e.target.value = '';
      return;
    }
    try {
      const res = await uploadProductImage(file);
      imgPathInput.value = res.imagePath;
      refreshImgPreview(res.imagePath, root.querySelector('#pro-name').value || 'SP');
    } catch (err) {
      showErr(formErr, err);
      e.target.value = '';
    }
  });

  root.querySelector('#pro-clear-img').addEventListener('click', () => {
    imgPathInput.value = '';
    root.querySelector('#pro-file').value = '';
    refreshImgPreview('', root.querySelector('#pro-name').value || 'SP');
  });

  async function load(page = 0) {
    currentPage = page;
    listErr.hidden = true;
    tableWrap.innerHTML = '<div class="empty-state">Đang tải danh sách sản phẩm…</div>';
    try {
      const res = await listProducts({
        query: root.querySelector('#pro-q').value.trim(),
        categoryId: root.querySelector('#pro-cat-filter').value,
        status: root.querySelector('#pro-status-filter').value,
        page,
        size: 20,
      });
      lastRows = res.content || [];
      if (!lastRows.length) {
        tableWrap.innerHTML = '<div class="empty-state">Không có sản phẩm nào phù hợp điều kiện lọc.</div>';
        return;
      }
      tableWrap.innerHTML = `
        <table class="data-table">
          <thead><tr><th>Mã</th><th>Sản phẩm</th><th>Danh mục</th><th>ĐVT</th><th>Giá bán</th><th>Tồn</th><th>Trạng thái</th><th>Thao tác</th></tr></thead>
          <tbody>
            ${lastRows.map((p) => `
              <tr>
                <td><span class="mono-code">${escapeHtml(p.code)}</span></td>
                <td>${renderProductMedia(p.imagePath, p.name, '', 'sm')}</td>
                <td>${escapeHtml(p.categoryName)}</td>
                <td>${escapeHtml(p.unit)}</td>
                <td><strong>${formatCurrency(p.salePrice)}</strong></td>
                <td>${p.stockQuantity} ${stockAlertBadge(p.stockQuantity, p.alertLevel)}</td>
                <td><span class="data-status ${p.status === 'ACTIVE' ? 'is-active' : 'is-inactive'}">${p.status === 'ACTIVE' ? 'Kinh doanh' : 'Ngừng bán'}</span></td>
                <td>
                  <div class="table-actions">
                    <button type="button" class="table-action" data-edit="${p.id}">Sửa</button>
                    <button type="button" class="table-action" data-toggle="${p.id}">${p.status === 'ACTIVE' ? 'Ngừng bán' : 'Khôi phục'}</button>
                    <button type="button" class="table-action table-action--danger" data-del="${p.id}">Xóa</button>
                  </div>
                </td>
              </tr>`).join('')}
          </tbody>
        </table>
        ${renderPaginationHtml(res, 'pro')}`;

      bindPagination(tableWrap, (p) => load(p));
      tableWrap.querySelectorAll('[data-edit]').forEach((b) => b.addEventListener('click', () => {
        const row = lastRows.find((r) => r.id === Number(b.dataset.edit));
        if (row) openEditor(row);
      }));
      tableWrap.querySelectorAll('[data-toggle]').forEach((b) => b.addEventListener('click', async () => {
        const row = lastRows.find((r) => r.id === Number(b.dataset.toggle));
        if (!row) return;
        const nextStatus = row.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
        const msg = nextStatus === 'INACTIVE'
          ? `Xác nhận NGỪNG KINH DOANH sản phẩm "${row.name}"? (Lịch sử và tồn hiện tại vẫn giữ nguyên)`
          : `Xác nhận KHÔI PHỤC kinh doanh sản phẩm "${row.name}"?`;
        if (!confirm(msg)) return;
        try {
          await updateProductStatus(row.id, { status: nextStatus, rowVersion: row.rowVersion }, newOperationId());
          notice.textContent = 'Cập nhật trạng thái sản phẩm thành công.';
          notice.hidden = false;
          await load(currentPage);
        } catch (err) {
          showErr(listErr, err);
        }
      }));
      tableWrap.querySelectorAll('[data-del]').forEach((b) => b.addEventListener('click', async () => {
        const row = lastRows.find((r) => r.id === Number(b.dataset.del));
        if (!row) return;
        if (!confirm(`Xác nhận xóa vĩnh viễn sản phẩm "${row.name}"? (Chỉ xóa được khi tồn = 0 và chưa phát sinh chứng từ/phiếu chờ)`)) return;
        try {
          await deleteProduct(row.id, row.rowVersion, newOperationId());
          notice.textContent = 'Đã xóa sản phẩm.';
          notice.hidden = false;
          await load(currentPage);
        } catch (err) {
          showErr(listErr, err);
          if ((err.errorCode === 'PRODUCT_HAS_LINKED_DATA' || err.errorCode === 'PRODUCT_HAS_STOCK')
            && row.status === 'ACTIVE'
            && confirm(`${err.message}\n\nBạn có muốn NGỪNG KINH DOANH sản phẩm "${row.name}" thay cho việc xóa không?`)) {
            try {
              await updateProductStatus(row.id, { status: 'INACTIVE', rowVersion: row.rowVersion }, newOperationId());
              notice.textContent = `Đã chuyển "${row.name}" sang Ngừng kinh doanh.`;
              notice.hidden = false;
              listErr.hidden = true;
              await load(currentPage);
            } catch (e2) {
              showErr(listErr, e2);
            }
          }
        }
      }));
    } catch (err) {
      tableWrap.innerHTML = '';
      showErr(listErr, err);
    }
  }

  root.querySelector('#pro-add').addEventListener('click', () => openEditor(null));
  root.querySelector('#pro-cancel').addEventListener('click', () => { editor.hidden = true; });
  root.querySelector('#pro-filter').addEventListener('submit', (e) => { e.preventDefault(); load(0); });
  root.querySelector('#pro-reset').addEventListener('click', () => {
    root.querySelector('#pro-q').value = '';
    root.querySelector('#pro-cat-filter').value = '';
    root.querySelector('#pro-status-filter').value = '';
    load(0);
  });

  root.querySelector('#pro-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    formErr.hidden = true;
    const id = root.querySelector('#pro-id').value;
    const rv = root.querySelector('#pro-rv').value;
    const payload = {
      code: root.querySelector('#pro-code').value.trim(),
      name: root.querySelector('#pro-name').value.trim(),
      categoryId: Number(root.querySelector('#pro-category').value),
      unit: root.querySelector('#pro-unit').value.trim(),
      salePrice: Number(root.querySelector('#pro-price').value),
      imagePath: imgPathInput.value.trim() || null,
      rowVersion: id ? Number(rv) : null,
    };
    const saveBtn = root.querySelector('#pro-save');
    saveBtn.disabled = true;
    try {
      await saveProduct(id || null, payload, editorOpId);
      editor.hidden = true;
      notice.textContent = id ? 'Cập nhật sản phẩm thành công.' : 'Thêm sản phẩm thành công.';
      notice.hidden = false;
      await load(id ? currentPage : 0);
    } catch (err) {
      if (err.status === 400 || err.status === 409) editorOpId = newOperationId();
      showErr(formErr, err);
    } finally {
      saveBtn.disabled = false;
    }
  });

  await loadCategoriesDropdowns();
  await load(0);
}

// ── 3. Nhà cung cấp (UC-QL04.01..04) ──
export async function renderSupplierPage(root, auth) {
  renderShell(root, auth, `
    <div class="admin-page__heading">
      <div><h2>Quản lý nhà cung cấp</h2><p>Chỉ xóa được nhà cung cấp khi chưa có phiếu nhập liên kết (kể cả phiếu đang chờ).</p></div>
      <button class="button button--primary" id="sup-add" type="button">+ Thêm nhà cung cấp</button>
    </div>
    <div class="data-editor" id="sup-editor" hidden>
      <h3 id="sup-editor-title">Thêm nhà cung cấp</h3>
      <form id="sup-form" novalidate>
        <input type="hidden" id="sup-id" />
        <input type="hidden" id="sup-rv" />
        <div class="editor-grid">
          <label>Mã NCC *<input id="sup-code" maxlength="50" required placeholder="VD: NCC004" /></label>
          <label>Tên nhà cung cấp *<input id="sup-name" maxlength="255" required /></label>
          <label>Số điện thoại<input id="sup-phone" maxlength="20" placeholder="Tùy chọn" /></label>
          <label>Email<input id="sup-email" maxlength="254" placeholder="Tùy chọn" /></label>
        </div>
        <div class="form-alert" id="sup-form-err" hidden></div>
        <div class="editor-actions">
          <button class="button button--primary" type="submit" id="sup-save">Lưu</button>
          <button class="button button--ghost" type="button" id="sup-cancel">Hủy</button>
        </div>
      </form>
    </div>
    <form class="data-filter" id="sup-filter">
      <input id="sup-q" placeholder="Tìm theo mã hoặc tên nhà cung cấp…" />
      <select id="sup-status">
        <option value="">Tất cả trạng thái</option>
        <option value="ACTIVE">Đang hợp tác</option>
        <option value="INACTIVE">Ngừng hợp tác</option>
      </select>
      <button class="button button--ghost" type="submit">Lọc</button>
      <button class="button button--ghost" type="button" id="sup-reset">Tất cả</button>
    </form>
    <div class="form-alert" id="sup-list-err" hidden></div>
    <div class="notice-box notice-box--info" id="sup-notice" hidden></div>
    <div class="data-panel"><div id="sup-table-wrap"></div></div>
  `, { active: 'Nhà cung cấp', eyebrow: 'Quản trị Nhà cung cấp' });

  let currentPage = 0;
  let editorOpId = newOperationId();
  let lastRows = [];
  const editor = root.querySelector('#sup-editor');
  const formErr = root.querySelector('#sup-form-err');
  const listErr = root.querySelector('#sup-list-err');
  const notice = root.querySelector('#sup-notice');
  const tableWrap = root.querySelector('#sup-table-wrap');

  const openEditor = (row = null) => {
    editorOpId = newOperationId();
    formErr.hidden = true;
    root.querySelector('#sup-editor-title').textContent = row ? `Cập nhật NCC ${row.code}` : 'Thêm nhà cung cấp';
    root.querySelector('#sup-id').value = row ? String(row.id) : '';
    root.querySelector('#sup-rv').value = row ? String(row.rowVersion ?? 0) : '';
    root.querySelector('#sup-code').value = row ? row.code : '';
    root.querySelector('#sup-name').value = row ? row.name : '';
    root.querySelector('#sup-phone').value = row?.phone || '';
    root.querySelector('#sup-email').value = row?.email || '';
    editor.hidden = false;
  };

  async function load(page = 0) {
    currentPage = page;
    listErr.hidden = true;
    tableWrap.innerHTML = '<div class="empty-state">Đang tải danh sách nhà cung cấp…</div>';
    try {
      const res = await listSuppliers({
        query: root.querySelector('#sup-q').value.trim(),
        status: root.querySelector('#sup-status').value,
        page,
        size: 20,
      });
      lastRows = res.content || [];
      if (!lastRows.length) {
        tableWrap.innerHTML = '<div class="empty-state">Không tìm thấy nhà cung cấp nào.</div>';
        return;
      }
      tableWrap.innerHTML = `
        <table class="data-table">
          <thead><tr><th>Mã</th><th>Tên nhà cung cấp</th><th>Điện thoại</th><th>Email</th><th>Trạng thái</th><th>Thao tác</th></tr></thead>
          <tbody>
            ${lastRows.map((s) => `
              <tr>
                <td><span class="mono-code">${escapeHtml(s.code)}</span></td>
                <td><strong>${escapeHtml(s.name)}</strong></td>
                <td>${escapeHtml(s.phone || '—')}</td>
                <td>${escapeHtml(s.email || '—')}</td>
                <td><span class="data-status ${s.status === 'ACTIVE' ? 'is-active' : 'is-inactive'}">${s.status === 'ACTIVE' ? 'Hoạt động' : 'Ngừng hợp tác'}</span></td>
                <td>
                  <div class="table-actions">
                    <button type="button" class="table-action" data-edit="${s.id}">Sửa</button>
                    <button type="button" class="table-action" data-toggle="${s.id}">${s.status === 'ACTIVE' ? 'Ngừng' : 'Kích hoạt'}</button>
                    <button type="button" class="table-action table-action--danger" data-del="${s.id}">Xóa</button>
                  </div>
                </td>
              </tr>`).join('')}
          </tbody>
        </table>
        ${renderPaginationHtml(res, 'sup')}`;

      bindPagination(tableWrap, (p) => load(p));
      tableWrap.querySelectorAll('[data-edit]').forEach((b) => b.addEventListener('click', () => {
        const row = lastRows.find((r) => r.id === Number(b.dataset.edit));
        if (row) openEditor(row);
      }));
      tableWrap.querySelectorAll('[data-toggle]').forEach((b) => b.addEventListener('click', async () => {
        const row = lastRows.find((r) => r.id === Number(b.dataset.toggle));
        if (!row) return;
        const nextStatus = row.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
        if (!confirm(`Xác nhận ${nextStatus === 'INACTIVE' ? 'ngừng hợp tác' : 'kích hoạt lại'} nhà cung cấp "${row.name}"?`)) return;
        try {
          await updateSupplierStatus(row.id, { status: nextStatus, rowVersion: row.rowVersion }, newOperationId());
          notice.textContent = 'Cập nhật trạng thái nhà cung cấp thành công.';
          notice.hidden = false;
          await load(currentPage);
        } catch (err) {
          showErr(listErr, err);
        }
      }));
      tableWrap.querySelectorAll('[data-del]').forEach((b) => b.addEventListener('click', async () => {
        const row = lastRows.find((r) => r.id === Number(b.dataset.del));
        if (!row) return;
        if (!confirm(`Xác nhận xóa vĩnh viễn nhà cung cấp "${row.name}"?`)) return;
        try {
          await deleteSupplier(row.id, row.rowVersion, newOperationId());
          notice.textContent = 'Đã xóa nhà cung cấp.';
          notice.hidden = false;
          await load(currentPage);
        } catch (err) {
          showErr(listErr, err);
          if (err.errorCode === 'SUPPLIER_HAS_RECEIPTS' && row.status === 'ACTIVE'
            && confirm(`${err.message}\n\nBạn có muốn chuyển "${row.name}" sang Ngừng hợp tác ngay bây giờ không?`)) {
            try {
              await updateSupplierStatus(row.id, { status: 'INACTIVE', rowVersion: row.rowVersion }, newOperationId());
              notice.textContent = `Đã chuyển "${row.name}" sang Ngừng hợp tác.`;
              notice.hidden = false;
              listErr.hidden = true;
              await load(currentPage);
            } catch (e2) {
              showErr(listErr, e2);
            }
          }
        }
      }));
    } catch (err) {
      tableWrap.innerHTML = '';
      showErr(listErr, err);
    }
  }

  root.querySelector('#sup-add').addEventListener('click', () => openEditor(null));
  root.querySelector('#sup-cancel').addEventListener('click', () => { editor.hidden = true; });
  root.querySelector('#sup-filter').addEventListener('submit', (e) => { e.preventDefault(); load(0); });
  root.querySelector('#sup-reset').addEventListener('click', () => {
    root.querySelector('#sup-q').value = '';
    root.querySelector('#sup-status').value = '';
    load(0);
  });

  root.querySelector('#sup-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    formErr.hidden = true;
    const id = root.querySelector('#sup-id').value;
    const rv = root.querySelector('#sup-rv').value;
    const payload = {
      code: root.querySelector('#sup-code').value.trim(),
      name: root.querySelector('#sup-name').value.trim(),
      phone: root.querySelector('#sup-phone').value.trim() || null,
      email: root.querySelector('#sup-email').value.trim() || null,
      rowVersion: id ? Number(rv) : null,
    };
    const saveBtn = root.querySelector('#sup-save');
    saveBtn.disabled = true;
    try {
      await saveSupplier(id || null, payload, editorOpId);
      editor.hidden = true;
      notice.textContent = id ? 'Cập nhật nhà cung cấp thành công.' : 'Thêm nhà cung cấp thành công.';
      notice.hidden = false;
      await load(id ? currentPage : 0);
    } catch (err) {
      if (err.status === 400 || err.status === 409) editorOpId = newOperationId();
      showErr(formErr, err);
    } finally {
      saveBtn.disabled = false;
    }
  });

  await load(0);
}

// ── 4. Tồn kho Quản lý (chỉ đọc) ──
export async function renderInventoryPage(root, auth) {
  renderShell(root, auth, `
    <div class="admin-page__heading">
      <div><h2>Theo dõi tồn kho hiện tại (chỉ đọc)</h2><p>Quản lý xem tồn kho và cảnh báo để phối hợp nhập hàng hoặc yêu cầu Nhân viên kho kiểm kê.</p></div>
      <span class="mono-code" id="inv-time">—</span>
    </div>
    <form class="data-filter" id="inv-filter">
      <input id="inv-q" placeholder="Tìm theo mã hoặc tên sản phẩm…" />
      <select id="inv-alert">
        <option value="">Tất cả mức cảnh báo</option>
        <option value="OUT_OF_STOCK">Hết hàng (= 0)</option>
        <option value="LOW_STOCK">Sắp hết (1–10)</option>
        <option value="NORMAL">Bình thường (&gt; 10)</option>
        <option value="ANOMALY">Bất thường (&lt; 0)</option>
      </select>
      <select id="inv-status">
        <option value="">Tất cả trạng thái SP</option>
        <option value="ACTIVE">Đang kinh doanh</option>
        <option value="INACTIVE">Ngừng kinh doanh</option>
      </select>
      <button class="button button--ghost" type="submit">Lọc</button>
    </form>
    <div class="form-alert" id="inv-err" hidden></div>
    <div class="data-panel"><div id="inv-table-wrap"></div></div>
  `, { active: 'Tồn kho', eyebrow: 'Theo dõi Tồn kho' });

  const errBox = root.querySelector('#inv-err');
  const wrap = root.querySelector('#inv-table-wrap');
  const timeEl = root.querySelector('#inv-time');

  async function load(page = 0) {
    errBox.hidden = true;
    wrap.innerHTML = '<div class="empty-state">Đang tải tồn kho…</div>';
    try {
      const res = await listInventory({
        query: root.querySelector('#inv-q').value.trim(),
        alertLevel: root.querySelector('#inv-alert').value,
        status: root.querySelector('#inv-status').value,
        page,
        size: 20,
      });
      timeEl.textContent = `Truy xuất lúc: ${formatDateTime(new Date().toISOString())}`;
      const rows = res.content || [];
      if (!rows.length) {
        wrap.innerHTML = '<div class="empty-state">Không có sản phẩm nào phù hợp điều kiện lọc.</div>';
        return;
      }
      wrap.innerHTML = `
        <table class="data-table">
          <thead><tr><th>Mã</th><th>Sản phẩm</th><th>Danh mục</th><th>ĐVT</th><th>Tồn hiện tại</th><th>Mốc biến động</th><th>Trạng thái SP</th><th>Cảnh báo</th></tr></thead>
          <tbody>
            ${rows.map((r) => `
              <tr>
                <td><span class="mono-code">${escapeHtml(r.code)}</span></td>
                <td>${renderProductMedia(r.imagePath, r.name, '', 'sm')}</td>
                <td>${escapeHtml(r.categoryName)}</td>
                <td>${escapeHtml(r.unit)}</td>
                <td><strong>${r.stockQuantity}</strong></td>
                <td>v${r.stockVersion}</td>
                <td><span class="data-status ${r.status === 'ACTIVE' ? 'is-active' : 'is-inactive'}">${r.status === 'ACTIVE' ? 'Kinh doanh' : 'Ngừng bán'}</span></td>
                <td>${stockAlertBadge(r.stockQuantity, r.alertLevel)}</td>
              </tr>`).join('')}
          </tbody>
        </table>
        ${renderPaginationHtml(res, 'inv')}`;
      bindPagination(wrap, (p) => load(p));
    } catch (err) {
      wrap.innerHTML = '';
      showErr(errBox, err);
    }
  }

  root.querySelector('#inv-filter').addEventListener('submit', (e) => { e.preventDefault(); load(0); });
  await load(0);
}

// ── 5. Tra cứu hóa đơn Quản lý (UC-DC06) ──
export async function renderInvoicePage(root, auth) {
  renderShell(root, auth, `
    <div class="admin-page__heading">
      <div><h2>Tra cứu hóa đơn (chỉ đọc)</h2><p>Hiển thị các hóa đơn đã hoàn tất theo giờ Việt Nam. Giá bán trên hóa đơn là đơn giá lịch sử.</p></div>
    </div>
    <form class="data-filter data-filter--dates" id="ad-inv-filter" style="grid-template-columns:1fr 160px 160px auto auto">
      <input id="ad-inv-code" placeholder="Nhập mã hóa đơn (INV-...) hoặc mã đơn (ORD-...)…" />
      <input id="ad-inv-from" type="date" title="Từ ngày" />
      <input id="ad-inv-to" type="date" title="Đến ngày" />
      <button class="button button--ghost" type="submit">Tra cứu</button>
      <button class="button button--ghost" type="button" id="ad-inv-reset">Tất cả</button>
    </form>
    <div class="form-alert" id="ad-inv-err" hidden></div>
    <div class="invoice-detail" id="ad-inv-detail" hidden></div>
    <div class="data-panel"><div id="ad-inv-wrap"></div></div>
  `, { active: 'Hóa đơn', eyebrow: 'Chứng từ Bán hàng' });

  const errBox = root.querySelector('#ad-inv-err');
  const detailBox = root.querySelector('#ad-inv-detail');
  const wrap = root.querySelector('#ad-inv-wrap');

  async function openDetail(id) {
    errBox.hidden = true;
    try {
      const d = await getInvoiceDetail(id);
      detailBox.hidden = false;
      detailBox.innerHTML = `
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px">
          <h3 style="margin:0">Chi tiết hóa đơn ${escapeHtml(d.invoiceCode)}</h3>
          <button type="button" class="button button--ghost button--sm" id="ad-inv-close">Đóng</button>
        </div>
        <div class="invoice-meta" style="display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:12px;margin-bottom:16px">
          <div><small>Mã đơn hàng</small><br/><strong>${escapeHtml(d.orderCode)}</strong></div>
          <div><small>Thời gian lập (VN)</small><br/><strong>${formatDateTime(d.issuedAt)}</strong></div>
          <div><small>Nhân viên lập</small><br/><strong>${escapeHtml(d.sellerName)}</strong></div>
          <div><small>Khách hàng</small><br/><strong>${escapeHtml(d.customerName)}${d.customerPhone ? ` (${escapeHtml(d.customerPhone)})` : ''}</strong></div>
        </div>
        <table class="data-table">
          <thead><tr><th>Mã SP</th><th>Tên sản phẩm (lịch sử)</th><th>ĐVT</th><th>SL</th><th>Đơn giá lịch sử</th><th>Thành tiền</th></tr></thead>
          <tbody>
            ${(d.items || []).map((it) => `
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
        <div style="display:flex;justify-content:space-between;align-items:center;margin-top:14px;padding-top:12px;border-top:1px solid #e2e8f0">
          <span>Phương thức: <strong>${paymentMethodLabel(d.paymentMethod)}</strong> · Trạng thái: <span class="badge badge--ok">${escapeHtml(d.status)}</span></span>
          <span style="font-size:1.1rem">Tổng thanh toán: <strong>${formatCurrency(d.totalAmount)}</strong></span>
        </div>`;
      detailBox.querySelector('#ad-inv-close').addEventListener('click', () => { detailBox.hidden = true; });
    } catch (err) {
      showErr(errBox, err);
    }
  }

  async function load(page = 0) {
    errBox.hidden = true;
    wrap.innerHTML = '<div class="empty-state">Đang tải danh sách hóa đơn…</div>';
    try {
      const res = await listInvoices({
        code: root.querySelector('#ad-inv-code').value.trim(),
        fromDate: root.querySelector('#ad-inv-from').value,
        toDate: root.querySelector('#ad-inv-to').value,
        page,
        size: 20,
      });
      const rows = res.content || [];
      if (!rows.length) {
        wrap.innerHTML = '<div class="empty-state">Không tìm thấy hóa đơn hoàn tất nào trong phạm vi lọc.</div>';
        return;
      }
      wrap.innerHTML = `
        <table class="data-table">
          <thead><tr><th>Mã hóa đơn</th><th>Ngày lập (VN)</th><th>Mã đơn hàng</th><th>Khách hàng</th><th>Tổng tiền</th><th>Thanh toán</th><th>Trạng thái</th><th>Chi tiết</th></tr></thead>
          <tbody>
            ${rows.map((r) => `
              <tr>
                <td><span class="mono-code">${escapeHtml(r.invoiceCode)}</span></td>
                <td>${formatDateTime(r.issuedAt)}</td>
                <td><span class="mono-code">${escapeHtml(r.orderCode)}</span></td>
                <td>${escapeHtml(r.customerName)}</td>
                <td><strong>${formatCurrency(r.totalAmount)}</strong></td>
                <td>${paymentMethodLabel(r.paymentMethod)}</td>
                <td><span class="badge badge--ok">${escapeHtml(r.status)}</span></td>
                <td><button type="button" class="table-action" data-detail="${r.id}">Chi tiết</button></td>
              </tr>`).join('')}
          </tbody>
        </table>
        ${renderPaginationHtml(res, 'adinv')}`;
      bindPagination(wrap, (p) => load(p));
      wrap.querySelectorAll('[data-detail]').forEach((b) => b.addEventListener('click', () => openDetail(Number(b.dataset.detail))));
    } catch (err) {
      wrap.innerHTML = '';
      showErr(errBox, err);
    }
  }

  root.querySelector('#ad-inv-filter').addEventListener('submit', (e) => { e.preventDefault(); load(0); });
  root.querySelector('#ad-inv-reset').addEventListener('click', () => {
    root.querySelector('#ad-inv-code').value = '';
    root.querySelector('#ad-inv-from').value = '';
    root.querySelector('#ad-inv-to').value = '';
    detailBox.hidden = true;
    load(0);
  });
  await load(0);
}
