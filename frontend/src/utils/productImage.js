import { API_BASE_URL } from '../api/client.js';
import { escapeHtml } from './format.js';

const PLACEHOLDER_ICON = `
  <svg viewBox="0 0 24 24" aria-hidden="true">
    <rect x="3" y="4" width="18" height="16" rx="2.5"></rect>
    <circle cx="9" cy="10" r="1.6"></circle>
    <path d="M21 16l-4.8-4.8a1.5 1.5 0 0 0-2.1 0L7 18"></path>
  </svg>
`;

export function resolveProductImageUrl(imageUrl) {
  const raw = String(imageUrl || '').trim();
  if (!raw) return '';
  if (/^(https?:\/\/|blob:|data:)/i.test(raw)) {
    return raw;
  }
  const normalized = raw.startsWith('/') ? raw : `/${raw}`;
  return `${API_BASE_URL}${normalized}`;
}

export function renderProductThumb(imageUrl, alt = '', size = 'md') {
  const src = resolveProductImageUrl(imageUrl);
  const sizeClass = `product-thumb--${size}`;
  if (!src) {
    return `<span class="product-thumb product-thumb--placeholder ${sizeClass}" title="Chưa có hình ảnh">${PLACEHOLDER_ICON}</span>`;
  }
  return `<img class="product-thumb ${sizeClass}" src="${escapeHtml(src)}" alt="${escapeHtml(alt)}" loading="lazy" onerror="this.outerHTML='<span class=&quot;product-thumb product-thumb--placeholder ${sizeClass}&quot; title=&quot;Không tải được hình ảnh&quot;>${PLACEHOLDER_ICON.replaceAll('\n', '').replaceAll('"', '&quot;')}</span>'">`;
}

export function renderProductMedia(imageUrl, title, subtitle = '', size = 'md') {
  return `
    <div class="product-media">
      ${renderProductThumb(imageUrl, title, size)}
      <div class="product-media__body">
        <strong>${escapeHtml(title || '—')}</strong>
        ${subtitle ? `<small>${escapeHtml(subtitle)}</small>` : ''}
      </div>
    </div>
  `;
}
