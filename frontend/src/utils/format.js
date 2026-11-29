export function escapeHtml(value) {
  return String(value ?? '')
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#039;');
}

export function formatCurrency(value) {
  return `${new Intl.NumberFormat('vi-VN', {
    maximumFractionDigits: 0,
  }).format(Math.round(Number(value || 0)))} ₫`;
}

export function formatNumber(value) {
  return new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 0 }).format(Number(value || 0));
}

export function formatDateTime(value) {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return String(value);
  return new Intl.DateTimeFormat('vi-VN', {
    timeZone: 'Asia/Ho_Chi_Minh',
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false,
  }).format(date);
}

export function formatDateOnly(value) {
  if (!value) return '—';
  const str = String(value);
  if (/^\d{4}-\d{2}-\d{2}$/.test(str)) {
    const [y, m, d] = str.split('-');
    return `${d}/${m}/${y}`;
  }
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return str;
  return new Intl.DateTimeFormat('vi-VN', {
    timeZone: 'Asia/Ho_Chi_Minh',
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  }).format(date);
}

export function todayVnIso() {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Ho_Chi_Minh',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).formatToParts(new Date());
  const y = parts.find((p) => p.type === 'year')?.value;
  const m = parts.find((p) => p.type === 'month')?.value;
  const d = parts.find((p) => p.type === 'day')?.value;
  return `${y}-${m}-${d}`;
}

export function newOperationId() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0;
    const v = c === 'x' ? r : (r & 0x3) | 0x8;
    return v.toString(16);
  });
}

export function paymentMethodLabel(method) {
  if (method === 'CASH') return 'Tiền mặt';
  if (method === 'TRANSFER') return 'Chuyển khoản';
  if (method === 'CARD') return 'Thẻ';
  return method || '—';
}

export function stockAlertBadge(qty, alertLevel = null) {
  const n = Number(qty ?? 0);
  const level = alertLevel || (n < 0 ? 'ANOMALY' : (n === 0 ? 'OUT_OF_STOCK' : (n <= 10 ? 'LOW_STOCK' : 'NORMAL')));
  if (level === 'ANOMALY') return '<span class="badge badge--danger">Bất thường (&lt; 0)</span>';
  if (level === 'OUT_OF_STOCK') return '<span class="badge badge--danger">Hết hàng (0)</span>';
  if (level === 'LOW_STOCK') return '<span class="badge badge--warn">Sắp hết (1–10)</span>';
  return '<span class="badge badge--ok">Bình thường</span>';
}

export function saleStatusLabel(status) {
  return {
    CHOT: 'Đã chốt',
    DANG_XU_LY: 'Đang xử lý',
    HOAN_TAT: 'Hoàn tất',
    HUY: 'Đã hủy',
    CHO_DOI_SOAT: 'Chờ đối soát',
  }[status] || status || '—';
}

export function movementTypeLabel(type) {
  return {
    IMPORT: 'Nhập kho',
    EXPORT: 'Xuất kho',
    SALE: 'Xuất bán',
    ADJUSTMENT: 'Điều chỉnh kiểm kê',
  }[type] || type || '—';
}

export function renderPaginationHtml(pageData, idPrefix = 'pg') {
  const page = Number(pageData?.page ?? 0);
  const totalPages = Number(pageData?.totalPages ?? 0);
  const totalElements = Number(pageData?.totalElements ?? 0);
  if (totalElements === 0) return '';
  return `
    <div class="pagination-bar" data-pagination="${idPrefix}">
      <span class="pagination-bar__info">Trang <strong>${page + 1}</strong> / ${Math.max(1, totalPages)} · Tổng <strong>${totalElements}</strong> bản ghi</span>
      <div class="pagination-bar__actions">
        <button type="button" class="button button--ghost button--sm" data-page-nav="${page - 1}" ${page <= 0 ? 'disabled' : ''}>← Trước</button>
        <button type="button" class="button button--ghost button--sm" data-page-nav="${page + 1}" ${page + 1 >= totalPages ? 'disabled' : ''}>Sau →</button>
      </div>
    </div>`;
}

export function bindPagination(container, onPageChange) {
  container.querySelectorAll('[data-page-nav]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const target = Number(btn.getAttribute('data-page-nav'));
      if (!Number.isNaN(target) && target >= 0) onPageChange(target);
    });
  });
}
