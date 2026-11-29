import { clearAuth, getAuth, markMustChangePassword } from '../auth/authStore.js';

function resolveApiBaseUrl() {
  const configured = (import.meta.env.VITE_API_BASE_URL || '').trim();
  if (!configured) {
    return '';
  }
  if (typeof window !== 'undefined') {
    const host = window.location.hostname;
    const isLocalClient = host === 'localhost' || host === '127.0.0.1';
    const pointsToLocalhost = /^https?:\/\/(localhost|127\.0\.0\.1)(:\d+)?(\/|$)/i.test(configured);
    if (!isLocalClient && pointsToLocalhost) {
      return '';
    }
  }
  return configured.replace(/\/+$/, '');
}

export const API_BASE_URL = resolveApiBaseUrl();

export class ApiError extends Error {
  constructor(status, message, payload = null) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.errorCode = payload?.errorCode || null;
    this.validationErrors = payload?.validationErrors || {};
    this.details = payload?.details || {};
    this.payload = payload;
  }
}

async function parseBody(response) {
  const contentType = response.headers.get('content-type') || '';
  if (response.status === 204) return null;
  if (contentType.includes('application/json')) return response.json();
  return response.text();
}

export async function apiRequest(path, options = {}) {
  const { method = 'GET', body, authenticated = false, operationRequestId = null } = options;
  const headers = { Accept: 'application/json' };
  const isFormData = typeof FormData !== 'undefined' && body instanceof FormData;

  if (body !== undefined && !isFormData) headers['Content-Type'] = 'application/json';
  if (operationRequestId) headers['X-Operation-Request-Id'] = operationRequestId;

  if (authenticated) {
    const auth = getAuth();
    if (auth) headers.Authorization = `${auth.tokenType} ${auth.accessToken}`;
  }

  let response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      method,
      headers,
      body: body === undefined ? undefined : (isFormData ? body : JSON.stringify(body)),
    });
  } catch {
    throw new ApiError(0, 'Không thể kết nối tới máy chủ. Vui lòng kiểm tra trạng thái yêu cầu trước khi thử lại.');
  }

  const payload = await parseBody(response);

  if (response.status === 401 && authenticated) {
    clearAuth();
    window.dispatchEvent(new CustomEvent('auth:unauthorized'));
  }

  if (response.status === 403 && payload?.errorCode === 'PASSWORD_CHANGE_REQUIRED') {
    markMustChangePassword(true);
    window.dispatchEvent(new CustomEvent('auth:password-change-required'));
  }

  if (!response.ok) {
    const fallback = response.status === 403
      ? 'Bạn không có quyền truy cập chức năng này.'
      : 'Yêu cầu không thành công.';
    throw new ApiError(response.status, payload?.message || fallback, payload);
  }

  return payload;
}

function queryString(params = {}) {
  const search = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') search.set(key, value);
  });
  const value = search.toString();
  return value ? `?${value}` : '';
}

// ── Auth (UC-DC01..03) ──
export function login(username, password) {
  return apiRequest('/api/auth/login', {
    method: 'POST',
    body: { username, password },
  });
}

export async function logout() {
  try {
    await apiRequest('/api/auth/logout', { method: 'POST', authenticated: true });
    clearAuth();
    return { revokedConfirmed: true, warning: null };
  } catch (error) {
    clearAuth();
    if (error instanceof ApiError && error.status === 0) {
      return {
        revokedConfirmed: false,
        warning: 'Không kết nối được máy chủ để xác nhận thu hồi phiên; phiên trên trình duyệt đã được xóa.',
      };
    }
    return { revokedConfirmed: true, warning: null };
  }
}

export function changeOwnPassword(body, operationRequestId = null) {
  return apiRequest('/api/auth/change-password', {
    method: 'POST',
    body: operationRequestId ? { ...body, operationRequestId } : body,
    operationRequestId,
    authenticated: true,
  });
}

export function getMyProfile() {
  return apiRequest('/api/auth/me', { authenticated: true });
}

export function verifyAdminAccess() {
  return apiRequest('/api/admin/ping', { authenticated: true });
}

export function verifySalesAccess() {
  return apiRequest('/api/sales/ping', { authenticated: true });
}

export function verifyWarehouseAccess() {
  return apiRequest('/api/warehouse/ping', { authenticated: true });
}

// ── Manager API (UC-QL01..06, UC-DC04..07) ──
export function getAdminDashboard() {
  return apiRequest('/api/admin/dashboard', { authenticated: true });
}

export function listCategories(params = {}) {
  return apiRequest(`/api/admin/categories${queryString(params)}`, { authenticated: true });
}

export function listActiveCategories() {
  return apiRequest('/api/admin/categories/active', { authenticated: true });
}

export function saveCategory(id, body, operationRequestId = null) {
  return apiRequest(`/api/admin/categories${id ? `/${id}` : ''}`, {
    method: id ? 'PUT' : 'POST',
    body: operationRequestId ? { ...body, operationRequestId } : body,
    operationRequestId,
    authenticated: true,
  });
}

export function updateCategoryStatus(id, body, operationRequestId = null) {
  return apiRequest(`/api/admin/categories/${id}/status`, {
    method: 'PATCH',
    body: operationRequestId ? { ...body, operationRequestId } : body,
    operationRequestId,
    authenticated: true,
  });
}

export function deleteCategory(id, rowVersion, operationRequestId = null) {
  return apiRequest(`/api/admin/categories/${id}${queryString({ rowVersion, operationRequestId })}`, {
    method: 'DELETE',
    operationRequestId,
    authenticated: true,
  });
}

export function listProducts(params = {}) {
  return apiRequest(`/api/admin/products${queryString(params)}`, { authenticated: true });
}

export function saveProduct(id, body, operationRequestId = null) {
  return apiRequest(`/api/admin/products${id ? `/${id}` : ''}`, {
    method: id ? 'PUT' : 'POST',
    body: operationRequestId ? { ...body, operationRequestId } : body,
    operationRequestId,
    authenticated: true,
  });
}

export function uploadProductImage(file) {
  const formData = new FormData();
  formData.append('file', file);
  return apiRequest('/api/admin/products/upload-image', {
    method: 'POST',
    body: formData,
    authenticated: true,
  });
}

export function updateProductStatus(id, body, operationRequestId = null) {
  return apiRequest(`/api/admin/products/${id}/status`, {
    method: 'PATCH',
    body: operationRequestId ? { ...body, operationRequestId } : body,
    operationRequestId,
    authenticated: true,
  });
}

export function deleteProduct(id, rowVersion, operationRequestId = null) {
  return apiRequest(`/api/admin/products/${id}${queryString({ rowVersion, operationRequestId })}`, {
    method: 'DELETE',
    operationRequestId,
    authenticated: true,
  });
}

export function listSuppliers(params = {}) {
  return apiRequest(`/api/admin/suppliers${queryString(params)}`, { authenticated: true });
}

export function saveSupplier(id, body, operationRequestId = null) {
  return apiRequest(`/api/admin/suppliers${id ? `/${id}` : ''}`, {
    method: id ? 'PUT' : 'POST',
    body: operationRequestId ? { ...body, operationRequestId } : body,
    operationRequestId,
    authenticated: true,
  });
}

export function updateSupplierStatus(id, body, operationRequestId = null) {
  return apiRequest(`/api/admin/suppliers/${id}/status`, {
    method: 'PATCH',
    body: operationRequestId ? { ...body, operationRequestId } : body,
    operationRequestId,
    authenticated: true,
  });
}

export function deleteSupplier(id, rowVersion, operationRequestId = null) {
  return apiRequest(`/api/admin/suppliers/${id}${queryString({ rowVersion, operationRequestId })}`, {
    method: 'DELETE',
    operationRequestId,
    authenticated: true,
  });
}

export function listInventory(params = {}) {
  return apiRequest(`/api/admin/inventory${queryString(params)}`, { authenticated: true });
}

export function listInvoices(params = {}) {
  return apiRequest(`/api/admin/invoices${queryString(params)}`, { authenticated: true });
}

export function getInvoiceDetail(id) {
  return apiRequest(`/api/admin/invoices/${id}`, { authenticated: true });
}

export function listAccounts(params = {}) {
  return apiRequest(`/api/admin/accounts${queryString(params)}`, { authenticated: true });
}

export function createAccount(body, operationRequestId = null) {
  return apiRequest('/api/admin/accounts', {
    method: 'POST',
    body: operationRequestId ? { ...body, operationRequestId } : body,
    operationRequestId,
    authenticated: true,
  });
}

export function updateAccountInfo(id, body, operationRequestId = null) {
  return apiRequest(`/api/admin/accounts/${id}`, {
    method: 'PUT',
    body: operationRequestId ? { ...body, operationRequestId } : body,
    operationRequestId,
    authenticated: true,
  });
}

export function updateAccountRole(id, body, operationRequestId = null) {
  return apiRequest(`/api/admin/accounts/${id}/role`, {
    method: 'PATCH',
    body: operationRequestId ? { ...body, operationRequestId } : body,
    operationRequestId,
    authenticated: true,
  });
}

export function updateAccountStatus(id, body, operationRequestId = null) {
  return apiRequest(`/api/admin/accounts/${id}/status`, {
    method: 'PATCH',
    body: operationRequestId ? { ...body, operationRequestId } : body,
    operationRequestId,
    authenticated: true,
  });
}

export function resetAccountPassword(id, rowVersion, operationRequestId = null) {
  return apiRequest(`/api/admin/accounts/${id}/reset-password`, {
    method: 'POST',
    body: { rowVersion, operationRequestId },
    operationRequestId,
    authenticated: true,
  });
}

export function deleteAccount(id, rowVersion, operationRequestId = null) {
  return apiRequest(`/api/admin/accounts/${id}${queryString({ rowVersion, operationRequestId })}`, {
    method: 'DELETE',
    operationRequestId,
    authenticated: true,
  });
}

export function getReportSummary(fromDate, toDate) {
  return apiRequest(`/api/admin/reports/summary${queryString({ fromDate, toDate })}`, { authenticated: true });
}

export function getTopProducts(fromDate, toDate, limit = 10) {
  return apiRequest(`/api/admin/reports/top-products${queryString({ fromDate, toDate, limit })}`, { authenticated: true });
}

export function getInventoryReport(params = {}) {
  return apiRequest(`/api/admin/reports/inventory${queryString(params)}`, { authenticated: true });
}

// ── Sales Staff API (UC-BH01..03) ──
export function getSalesDashboard() {
  return apiRequest('/api/sales/dashboard', { authenticated: true });
}

export function listSalesProducts(params = {}) {
  return apiRequest(`/api/sales/products${queryString(params)}`, { authenticated: true });
}

export function listSalesCategories() {
  return apiRequest('/api/sales/categories', { authenticated: true });
}

export function listSaleRequests(params = {}) {
  return apiRequest(`/api/sales/sale-requests${queryString(params)}`, { authenticated: true });
}

export function lockSaleRequest(body, operationRequestId = null) {
  return apiRequest('/api/sales/sale-requests', {
    method: 'POST',
    body: operationRequestId ? { ...body, operationRequestId } : body,
    operationRequestId,
    authenticated: true,
  });
}

export function getSaleRequest(requestCode) {
  return apiRequest(`/api/sales/sale-requests/${encodeURIComponent(requestCode)}`, { authenticated: true });
}

export function recordSalePayment(requestCode, body, operationRequestId = null) {
  return apiRequest(`/api/sales/sale-requests/${encodeURIComponent(requestCode)}/payments`, {
    method: 'POST',
    body: operationRequestId ? { ...body, operationRequestId } : body,
    operationRequestId,
    authenticated: true,
  });
}

export function updateSalePayment(requestCode, eventId, body, operationRequestId = null) {
  return apiRequest(`/api/sales/sale-requests/${encodeURIComponent(requestCode)}/payments/${eventId}`, {
    method: 'PATCH',
    body: operationRequestId ? { ...body, operationRequestId } : body,
    operationRequestId,
    authenticated: true,
  });
}

export function confirmSaleRequest(requestCode, operationRequestId = null) {
  return apiRequest(`/api/sales/sale-requests/${encodeURIComponent(requestCode)}/confirm`, {
    method: 'POST',
    body: { operationRequestId },
    operationRequestId,
    authenticated: true,
  });
}

export function getSaleReconciliation(requestCode) {
  return apiRequest(`/api/sales/sale-requests/${encodeURIComponent(requestCode)}/reconciliation`, { authenticated: true });
}

export function recordSaleHandover(requestCode, body, operationRequestId = null) {
  return apiRequest(`/api/sales/sale-requests/${encodeURIComponent(requestCode)}/handover`, {
    method: 'POST',
    body: operationRequestId ? { ...body, operationRequestId } : body,
    operationRequestId,
    authenticated: true,
  });
}

export function recordSaleRefund(requestCode, body, operationRequestId = null) {
  return apiRequest(`/api/sales/sale-requests/${encodeURIComponent(requestCode)}/refunds`, {
    method: 'POST',
    body: operationRequestId ? { ...body, operationRequestId } : body,
    operationRequestId,
    authenticated: true,
  });
}

export function cancelSaleRequest(requestCode, note = '', operationRequestId = null) {
  return apiRequest(`/api/sales/sale-requests/${encodeURIComponent(requestCode)}/cancel`, {
    method: 'POST',
    body: { note, operationRequestId },
    operationRequestId,
    authenticated: true,
  });
}

export function lookupSalesOperation(operationRequestId) {
  return apiRequest(`/api/sales/operations/${encodeURIComponent(operationRequestId)}`, { authenticated: true });
}

export function listSalesInvoices(params = {}) {
  return apiRequest(`/api/sales/invoices${queryString(params)}`, { authenticated: true });
}

export function getSalesInvoiceDetail(id) {
  return apiRequest(`/api/sales/invoices/${id}`, { authenticated: true });
}

export function listCustomers(params = {}) {
  return apiRequest(`/api/sales/customers${queryString(params)}`, { authenticated: true });
}

export function saveCustomer(id, body, operationRequestId = null) {
  return apiRequest(`/api/sales/customers${id ? `/${id}` : ''}`, {
    method: id ? 'PUT' : 'POST',
    body: operationRequestId ? { ...body, operationRequestId } : body,
    operationRequestId,
    authenticated: true,
  });
}

export function getCustomerPurchaseHistory(id, params = {}) {
  return apiRequest(`/api/sales/customers/${id}/purchase-history${queryString(params)}`, { authenticated: true });
}

// ── Warehouse Staff API (UC-KHO01..07) ──
export function getWarehouseDashboard() {
  return apiRequest('/api/warehouse/dashboard', { authenticated: true });
}

export function listWarehouseProducts(params = {}) {
  return apiRequest(`/api/warehouse/products${queryString(params)}`, { authenticated: true });
}

export function listWarehouseCategories() {
  return apiRequest('/api/warehouse/categories', { authenticated: true });
}

export function listWarehouseSuppliers(params = {}) {
  return apiRequest(`/api/warehouse/suppliers${queryString(params)}`, { authenticated: true });
}

export function listPurchaseReceipts(params = {}) {
  return apiRequest(`/api/warehouse/receipts${queryString(params)}`, { authenticated: true });
}

export function getPurchaseReceiptDetail(id) {
  return apiRequest(`/api/warehouse/receipts/${id}`, { authenticated: true });
}

export function createPurchaseReceipt(body, operationRequestId = null) {
  return apiRequest('/api/warehouse/receipts', {
    method: 'POST',
    body: operationRequestId ? { ...body, operationRequestId } : body,
    operationRequestId,
    authenticated: true,
  });
}

export function updatePurchaseReceipt(id, body, operationRequestId = null) {
  return apiRequest(`/api/warehouse/receipts/${id}`, {
    method: 'PUT',
    body: operationRequestId ? { ...body, operationRequestId } : body,
    operationRequestId,
    authenticated: true,
  });
}

export function confirmPurchaseReceipt(id, rowVersion, operationRequestId = null) {
  return apiRequest(`/api/warehouse/receipts/${id}/confirm`, {
    method: 'POST',
    body: { rowVersion, operationRequestId },
    operationRequestId,
    authenticated: true,
  });
}

export function createStockOutbound(body, operationRequestId = null) {
  return apiRequest('/api/warehouse/outbound', {
    method: 'POST',
    body: operationRequestId ? { ...body, operationRequestId } : body,
    operationRequestId,
    authenticated: true,
  });
}

export function getAuditCheckpoint(productId) {
  return apiRequest(`/api/warehouse/audit/checkpoint/${productId}`, { authenticated: true });
}

export function checkStockAudit(body) {
  return apiRequest('/api/warehouse/audit/check', {
    method: 'POST',
    body,
    authenticated: true,
  });
}

export function createStockAdjustment(body, operationRequestId = null) {
  return apiRequest('/api/warehouse/adjustments', {
    method: 'POST',
    body: operationRequestId ? { ...body, operationRequestId } : body,
    operationRequestId,
    authenticated: true,
  });
}

export function listStockMovements(params = {}) {
  return apiRequest(`/api/warehouse/movements${queryString(params)}`, { authenticated: true });
}

export function listWarehouseOperations(params = {}) {
  return apiRequest(`/api/warehouse/operations${queryString(params)}`, { authenticated: true });
}

export function lookupWarehouseOperation(operationRequestId) {
  return apiRequest(`/api/warehouse/operations/${encodeURIComponent(operationRequestId)}`, { authenticated: true });
}
