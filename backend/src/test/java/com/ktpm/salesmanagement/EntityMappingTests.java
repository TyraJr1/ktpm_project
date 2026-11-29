package com.ktpm.salesmanagement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ktpm.salesmanagement.entity.AuditLog;
import com.ktpm.salesmanagement.entity.Category;
import com.ktpm.salesmanagement.entity.Customer;
import com.ktpm.salesmanagement.entity.Invoice;
import com.ktpm.salesmanagement.entity.OperationRequest;
import com.ktpm.salesmanagement.entity.Order;
import com.ktpm.salesmanagement.entity.OrderItem;
import com.ktpm.salesmanagement.entity.PaymentEvent;
import com.ktpm.salesmanagement.entity.Product;
import com.ktpm.salesmanagement.entity.PurchaseReceipt;
import com.ktpm.salesmanagement.entity.PurchaseReceiptItem;
import com.ktpm.salesmanagement.entity.SaleRequest;
import com.ktpm.salesmanagement.entity.SaleRequestItem;
import com.ktpm.salesmanagement.entity.StockMovement;
import com.ktpm.salesmanagement.entity.Supplier;
import com.ktpm.salesmanagement.entity.User;
import com.ktpm.salesmanagement.entity.UserSession;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EntityMappingTests {

    private static final Map<Class<?>, String> ENTITY_TABLES = Map.ofEntries(
            Map.entry(User.class, "users"),
            Map.entry(UserSession.class, "user_sessions"),
            Map.entry(Category.class, "categories"),
            Map.entry(Product.class, "products"),
            Map.entry(Supplier.class, "suppliers"),
            Map.entry(Customer.class, "customers"),
            Map.entry(SaleRequest.class, "sale_requests"),
            Map.entry(SaleRequestItem.class, "sale_request_items"),
            Map.entry(PaymentEvent.class, "payment_events"),
            Map.entry(Order.class, "orders"),
            Map.entry(OrderItem.class, "order_items"),
            Map.entry(Invoice.class, "invoices"),
            Map.entry(PurchaseReceipt.class, "purchase_receipts"),
            Map.entry(PurchaseReceiptItem.class, "purchase_receipt_items"),
            Map.entry(StockMovement.class, "stock_movements"),
            Map.entry(OperationRequest.class, "operation_requests"),
            Map.entry(AuditLog.class, "audit_logs")
    );

    @Test
    void mapsExactlySeventeenSpecEntitiesWithExpectedIdTypes() {
        assertEquals(17, ENTITY_TABLES.size());

        ENTITY_TABLES.forEach((entityType, tableName) -> {
            assertNotNull(entityType.getAnnotation(Entity.class));
            assertEquals(tableName, entityType.getAnnotation(Table.class).name());
            Field idField = findAnnotatedField(entityType, Id.class);
            if (entityType == UserSession.class || entityType == OperationRequest.class) {
                assertEquals(String.class, idField.getType());
            } else {
                assertEquals(Long.class, idField.getType());
            }
        });
    }

    @Test
    void countsExactlyThirtyOneForeignKeysAcrossSeventeenTables() {
        long fkCount = ENTITY_TABLES.keySet().stream()
                .flatMap(cls -> Arrays.stream(cls.getDeclaredFields()))
                .filter(f -> f.isAnnotationPresent(JoinColumn.class))
                .count();
        assertEquals(31L, fkCount);
    }

    @Test
    void mapsKeyForeignKeyNullability() throws NoSuchFieldException {
        assertJoinColumn(UserSession.class, "user", "user_id", false);
        assertJoinColumn(Product.class, "category", "category_id", false);
        assertJoinColumn(SaleRequest.class, "createdBy", "created_by", false);
        assertJoinColumn(SaleRequest.class, "customer", "customer_id", true);
        assertJoinColumn(SaleRequestItem.class, "saleRequest", "sale_request_id", false);
        assertJoinColumn(SaleRequestItem.class, "product", "product_id", false);
        assertJoinColumn(PaymentEvent.class, "saleRequest", "sale_request_id", false);
        assertJoinColumn(PaymentEvent.class, "operationRequest", "operation_request_id", false);
        assertJoinColumn(PaymentEvent.class, "verifiedBy", "verified_by", true);
        assertJoinColumn(Order.class, "saleRequest", "sale_request_id", false);
        assertJoinColumn(Order.class, "customer", "customer_id", true);
        assertJoinColumn(Order.class, "seller", "seller_id", false);
        assertJoinColumn(OrderItem.class, "order", "order_id", false);
        assertJoinColumn(OrderItem.class, "product", "product_id", false);
        assertJoinColumn(Invoice.class, "order", "order_id", false);
        assertJoinColumn(PurchaseReceipt.class, "supplier", "supplier_id", false);
        assertJoinColumn(PurchaseReceipt.class, "confirmedBy", "confirmed_by", true);
        assertJoinColumn(StockMovement.class, "receiptItem", "receipt_item_id", true);
        assertJoinColumn(StockMovement.class, "orderItem", "order_item_id", true);
        assertJoinColumn(OperationRequest.class, "saleRequest", "sale_request_id", true);
        assertJoinColumn(OperationRequest.class, "receipt", "receipt_id", true);
        assertJoinColumn(AuditLog.class, "operationRequest", "operation_request_id", false);
        assertJoinColumn(AuditLog.class, "actor", "actor_id", false);
    }

    @Test
    void mapsMoneyAsIntegerVndBigDecimalAndVersioningFields() throws NoSuchFieldException {
        assertMoneyField(Product.class, "salePrice");
        assertMoneyField(SaleRequest.class, "totalAmount");
        assertMoneyField(SaleRequestItem.class, "unitPrice");
        assertMoneyField(PaymentEvent.class, "amount");
        assertMoneyField(Order.class, "totalAmount");
        assertMoneyField(OrderItem.class, "unitPrice");
        assertMoneyField(Invoice.class, "totalAmount");
        assertMoneyField(PurchaseReceipt.class, "totalAmount");
        assertMoneyField(PurchaseReceiptItem.class, "unitCost");

        assertEquals(Long.class, User.class.getDeclaredField("authVersion").getType());
        assertEquals(boolean.class, User.class.getDeclaredField("mustChangePassword").getType());
        assertEquals(Long.class, Product.class.getDeclaredField("rowVersion").getType());
        assertEquals(Long.class, Product.class.getDeclaredField("stockVersion").getType());
    }

    @Test
    void mapsRequiredUniqueConstraints() {
        Table receiptItemTable = PurchaseReceiptItem.class.getAnnotation(Table.class);
        assertTrue(Arrays.stream(receiptItemTable.uniqueConstraints())
                .anyMatch(c -> List.of(c.columnNames()).equals(List.of("receipt_id", "product_id"))));

        Table invoiceTable = Invoice.class.getAnnotation(Table.class);
        assertTrue(Arrays.stream(invoiceTable.uniqueConstraints())
                .anyMatch(c -> List.of(c.columnNames()).equals(List.of("order_id"))));

        Table orderTable = Order.class.getAnnotation(Table.class);
        assertTrue(Arrays.stream(orderTable.uniqueConstraints())
                .anyMatch(c -> List.of(c.columnNames()).equals(List.of("sale_request_id"))));
    }

    private static Field findAnnotatedField(
            Class<?> type,
            Class<? extends java.lang.annotation.Annotation> annotationType
    ) {
        return Arrays.stream(type.getDeclaredFields())
                .filter(field -> field.isAnnotationPresent(annotationType))
                .findFirst()
                .orElseThrow();
    }

    private static void assertJoinColumn(
            Class<?> entityType,
            String fieldName,
            String columnName,
            boolean nullable
    ) throws NoSuchFieldException {
        JoinColumn joinColumn = entityType.getDeclaredField(fieldName).getAnnotation(JoinColumn.class);
        assertNotNull(joinColumn);
        assertEquals(columnName, joinColumn.name());
        assertEquals(nullable, joinColumn.nullable());
    }

    private static void assertMoneyField(Class<?> entityType, String fieldName) throws NoSuchFieldException {
        Field field = entityType.getDeclaredField(fieldName);
        assertEquals(BigDecimal.class, field.getType());
        Column col = field.getAnnotation(Column.class);
        assertNotNull(col);
        assertEquals(18, col.precision());
        assertEquals(0, col.scale());
    }
}
