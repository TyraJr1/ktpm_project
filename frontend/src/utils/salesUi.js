export const salesIcons = {
  store: '<path d="M3 9l1.5-5h15L21 9"/><path d="M3 9a3 3 0 0 0 6 0 3 3 0 0 0 6 0 3 3 0 0 0 6 0"/><path d="M5 12v8h14v-8"/><path d="M10 20v-5h4v5"/>',
  home: '<path d="M3 10.5L12 3l9 7.5"/><path d="M5 9.5V20h5v-5h4v5h5V9.5"/>',
  cart: '<circle cx="9" cy="20" r="1.4"/><circle cx="17" cy="20" r="1.4"/><path d="M3 4h2.5l2.2 11h10.8l2-8H6.2"/>',
  receipt: '<path d="M6 3h12v18l-2.5-1.6L13 21l-2.5-1.6L8 21l-2-1.6z"/><path d="M9 8h6M9 12h6M9 16h4"/>',
  reconcile: '<path d="M20 11a8 8 0 0 0-14-4"/><path d="M4 4v4h4"/><path d="M4 13a8 8 0 0 0 14 4"/><path d="M20 20v-4h-4"/>',
  users: '<path d="M16 20v-2a4 4 0 0 0-4-4H7a4 4 0 0 0-4 4v2"/><circle cx="9.5" cy="7" r="3.5"/><path d="M17 11a3.5 3.5 0 0 1 3.5 3.5V20"/>',
  lock: '<rect x="5" y="11" width="14" height="9" rx="2"/><path d="M8 11V7a4 4 0 0 1 8 0v4"/>',
  box: '<path d="M12 3l8 4.5v9L12 21l-8-4.5v-9L12 3z"/><path d="M12 12l8-4.5M12 12v9M12 12L4 7.5"/>',
  search: '<circle cx="11" cy="11" r="7"/><path d="M20 20l-3.5-3.5"/>',
  user: '<circle cx="12" cy="8" r="4"/><path d="M4 20a8 8 0 0 1 16 0"/>',
  trash: '<path d="M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3"/>',
  cash: '<rect x="3" y="6" width="18" height="12" rx="2"/><circle cx="12" cy="12" r="2.5"/>',
  bank: '<path d="M3 10h18M5 10v7M9 10v7M15 10v7M19 10v7M3 20h18M12 3l9 5H3l9-5z"/>',
  card: '<rect x="2" y="5" width="20" height="14" rx="2"/><path d="M2 10h20M6 15h4"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  refresh: '<path d="M21 12a9 9 0 1 1-2.6-6.3"/><path d="M21 4v5h-5"/>',
  check: '<path d="M5 13l4 4L19 7"/>',
  clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
  doc: '<path d="M14 3H6a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9z"/><path d="M14 3v6h6M8 13h8M8 17h5"/>',
  logout: '<path d="M10 17l5-5-5-5M15 12H3M14 3h7v18h-7"/>',
  stationery: '<path d="M14 19h52v34H14z"/><path d="M18 53h46v8H18z"/><path d="M46 19V7h14v12"/><path d="M50 7l-2-5M56 7l2-5"/><path d="M22 28h18v16H22z"/>',
};

export function salesIcon(name, className = '') {
  const cls = className ? ` class="${className}"` : '';
  return `<svg${cls} aria-hidden="true" viewBox="0 0 24 24">${salesIcons[name] || ''}</svg>`;
}

function buildPageList(current, total) {
  if (total <= 7) {
    return Array.from({ length: total }, (_, i) => i);
  }
  const pages = new Set([0, total - 1, current - 1, current, current + 1]);
  if (current <= 2) {
    pages.add(1);
    pages.add(2);
    pages.add(3);
  }
  if (current >= total - 3) {
    pages.add(total - 2);
    pages.add(total - 3);
    pages.add(total - 4);
  }
  const sorted = [...pages].filter((p) => p >= 0 && p < total).sort((a, b) => a - b);
  const out = [];
  for (let i = 0; i < sorted.length; i += 1) {
    if (i > 0 && sorted[i] - sorted[i - 1] > 1) out.push('...');
    out.push(sorted[i]);
  }
  return out;
}

export function renderSalesPaginationHtml(pageData, options = {}) {
  const { noun = 'bản ghi', pageSize = 10, idPrefix = 'spg' } = options;
  const page = Number(pageData?.page ?? 0);
  const size = Number(pageData?.size ?? pageSize) || pageSize;
  const totalPages = Math.max(1, Number(pageData?.totalPages ?? 0));
  const totalElements = Number(pageData?.totalElements ?? 0);
  if (totalElements === 0) return '';

  const start = page * size + 1;
  const end = Math.min((page + 1) * size, totalElements);
  const items = buildPageList(page, totalPages);

  return `
    <div class="sales-pagination" data-sales-pagination="${idPrefix}">
      <span class="sales-pagination__info">Hiển thị ${start} – ${end} của ${totalElements} ${noun}</span>
      <div class="sales-pagination__pages">
        <button type="button" class="sales-page-btn" data-sales-page="${page - 1}" ${page <= 0 ? 'disabled' : ''} aria-label="Trang trước">&laquo;</button>
        ${items.map((item) => (item === '...'
          ? '<span class="sales-page-ellipsis">&hellip;</span>'
          : `<button type="button" class="sales-page-btn ${item === page ? 'is-active' : ''}" data-sales-page="${item}">${item + 1}</button>`)).join('')}
        <button type="button" class="sales-page-btn" data-sales-page="${page + 1}" ${page + 1 >= totalPages ? 'disabled' : ''} aria-label="Trang sau">&raquo;</button>
      </div>
      <select class="sales-page-size" data-sales-page-size aria-label="Số dòng mỗi trang">
        ${[10, 20, 50].map((s) => `<option value="${s}" ${size === s ? 'selected' : ''}>${s} / trang</option>`).join('')}
      </select>
    </div>`;
}

export function bindSalesPagination(container, { onPageChange, onSizeChange } = {}) {
  if (onPageChange) {
    container.querySelectorAll('[data-sales-page]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const target = Number(btn.getAttribute('data-sales-page'));
        if (!Number.isNaN(target) && target >= 0) onPageChange(target);
      });
    });
  }
  const sizeSel = container.querySelector('[data-sales-page-size]');
  if (sizeSel && onSizeChange) {
    sizeSel.addEventListener('change', () => {
      onSizeChange(Number(sizeSel.value));
    });
  }
}
