import './styles/main.css';
import './styles/sales.css';
import { redirectAuthenticatedUser, requireAuth } from './auth/routeGuard.js';
import { routeForRole } from './auth/authStore.js';
import { renderAdminDashboardPage } from './pages/AdminDashboardPage.js';
import {
  renderCategoryPage, renderInventoryPage, renderInvoicePage, renderProductPage,
  renderSupplierPage,
} from './pages/AdminDataPages.js';
import { renderLoginPage } from './pages/LoginPage.js';
import { renderChangePasswordPage } from './pages/ChangePasswordPage.js';
import { renderForbiddenPage, renderRolePlaceholderPage } from './pages/RolePlaceholderPage.js';
import { renderAccountPage, renderReportPage } from './pages/AdminAccountReportPages.js';
import { currentPath, navigate } from './utils/router.js';
import { renderSalesDashboardPage } from './pages/SaleDashboardPage.js';
import { renderSalesOrderPage } from './pages/SaleOrderPage.js';
import { renderSalesReconciliationPage } from './pages/SalesReconciliationPage.js';
import { renderCustomerPage } from './pages/CustomerPage.js';
import { renderOrderHistoryPage } from './pages/OrderHistoryPage.js';
import { renderWarehouseDashboardPage } from './pages/WarehouseDashboardPage.js';
import { renderWarehouseInventoryPage } from './pages/WarehouseInventoryPage.js';
import { renderWarehouseReceiptPage } from './pages/WarehouseReceiptPage.js';
import { renderWarehouseAuditPage } from './pages/WarehouseAuditPage.js';
import { renderWarehouseTransactionPage } from './pages/WarehouseTransactionPage.js';
import { renderWarehouseSupplierPage } from './pages/WarehouseSupplierPage.js';

const root = document.querySelector('#app');

async function renderRoute() {
  const path = currentPath();

  if (path === '/' || path === '/login') {
    if (!redirectAuthenticatedUser()) renderLoginPage(root);
    return;
  }

  if (path === '/change-password') {
    const guard = requireAuth(null, { allowMustChangePassword: true });
    if (guard.allowed) renderChangePasswordPage(root, guard.auth);
    return;
  }

  const routeRoles = {
    '/admin/dashboard': 'MANAGER',
    '/admin/categories': 'MANAGER',
    '/admin/products': 'MANAGER',
    '/admin/suppliers': 'MANAGER',
    '/admin/inventory': 'MANAGER',
    '/admin/invoices': 'MANAGER',
    '/admin/accounts': 'MANAGER',
    '/admin/reports': 'MANAGER',
    '/sales/dashboard': 'SALES',
    '/sales/orders': 'SALES',
    '/sales/reconciliation': 'SALES',
    '/sales/order-history': 'SALES',
    '/sales/customers': 'SALES',
    '/warehouse': 'WAREHOUSE',
    '/warehouse/dashboard': 'WAREHOUSE',
    '/warehouse/inventory': 'WAREHOUSE',
    '/warehouse/receipts': 'WAREHOUSE',
    '/warehouse/audit': 'WAREHOUSE',
    '/warehouse/transactions': 'WAREHOUSE',
    '/warehouse/suppliers': 'WAREHOUSE',
  };
  const requiredRole = routeRoles[path];

  if (requiredRole) {
    const guard = requireAuth(requiredRole);
    if (guard.reason === 'forbidden') {
      renderForbiddenPage(root, guard.auth);
      return;
    }
    if (!guard.allowed) return;

    if (requiredRole === 'MANAGER') {
      const adminPages = {
        '/admin/dashboard': renderAdminDashboardPage,
        '/admin/categories': renderCategoryPage,
        '/admin/products': renderProductPage,
        '/admin/suppliers': renderSupplierPage,
        '/admin/inventory': renderInventoryPage,
        '/admin/invoices': renderInvoicePage,
        '/admin/accounts': renderAccountPage,
        '/admin/reports': renderReportPage,
      };
      await adminPages[path](root, guard.auth);
    } else if (requiredRole === 'SALES') {
      const salesPages = {
        '/sales/dashboard': renderSalesDashboardPage,
        '/sales/orders': renderSalesOrderPage,
        '/sales/reconciliation': renderSalesReconciliationPage,
        '/sales/order-history': renderOrderHistoryPage,
        '/sales/customers': renderCustomerPage,
      };
      const renderPage = salesPages[path];
      if (renderPage) await renderPage(root, guard.auth);
      else await renderRolePlaceholderPage(root, guard.auth);
    } else if (requiredRole === 'WAREHOUSE') {
      const warehousePages = {
        '/warehouse': renderWarehouseDashboardPage,
        '/warehouse/dashboard': renderWarehouseDashboardPage,
        '/warehouse/inventory': renderWarehouseInventoryPage,
        '/warehouse/receipts': renderWarehouseReceiptPage,
        '/warehouse/audit': renderWarehouseAuditPage,
        '/warehouse/transactions': renderWarehouseTransactionPage,
        '/warehouse/suppliers': renderWarehouseSupplierPage,
      };
      const renderPage = warehousePages[path];
      if (renderPage) await renderPage(root, guard.auth);
      else await renderRolePlaceholderPage(root, guard.auth);
    }
    return;
  }

  const guard = requireAuth();
  if (guard.allowed) navigate(routeForRole(guard.auth.role, guard.auth.mustChangePassword), { replace: true });
}

document.addEventListener('click', (event) => {
  const link = event.target.closest('a[data-link], a[data-home-link]');
  if (!link) return;
  event.preventDefault();
  if (link.hasAttribute('data-home-link')) {
    const guard = requireAuth();
    if (guard.allowed) navigate(routeForRole(guard.auth.role, guard.auth.mustChangePassword));
    return;
  }
  navigate(link.getAttribute('href'));
});

window.addEventListener('popstate', renderRoute);
window.addEventListener('auth:unauthorized', () => navigate('/login', { replace: true }));
window.addEventListener('auth:password-change-required', () => navigate('/change-password', { replace: true }));
renderRoute();
