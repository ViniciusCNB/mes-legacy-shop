package br.ufmg.mes.shop.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.Optional;

import br.ufmg.mes.shop.product.Product;
import br.ufmg.mes.shop.product.ProductRepository;
import br.ufmg.mes.shop.user.AppUser;
import br.ufmg.mes.shop.user.AppUserRepository;
import br.ufmg.mes.shop.user.UserRole;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.AdditionalAnswers;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyZeroInteractions;
import static org.mockito.Mockito.when;

@RunWith(MockitoJUnitRunner.class)
public class OrderServiceTest {

    private static final String ALICE = "alice@test.local";
    private static final String BOB = "bob@test.local";
    private static final String ADMIN = "admin@test.local";

    @Mock
    private OrderRepository orders;

    @Mock
    private ProductRepository products;

    @Mock
    private AppUserRepository users;

    @InjectMocks
    private OrderService service;

    @Test
    public void locksProductsByAscendingIdAndUsesTheStoredPrices() {
        Product mug = product(10, "19.90", 5, true);
        Product book = product(20, "0.05", 3, true);
        user(ALICE, 2, UserRole.CUSTOMER);
        when(orders.saveAndFlush(any(PurchaseOrder.class))).then(AdditionalAnswers.returnsFirstArg());

        OrderResponse order = service.create(ALICE, request(item(20, 3), item(10, 2)));

        InOrder locks = inOrder(products, orders);
        locks.verify(products).findByIdForUpdate(10L);
        locks.verify(products).findByIdForUpdate(20L);
        locks.verify(orders).saveAndFlush(any(PurchaseOrder.class));
        assertThat(order.getCustomerId()).isEqualTo(2L);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CREATED);
        assertThat(order.getTotal()).isEqualTo(new BigDecimal("39.95"));
        assertThat(order.getItems()).extracting(OrderResponse.Item::getProductId).containsExactly(10L, 20L);
        assertThat(order.getItems()).extracting(OrderResponse.Item::getSubtotal)
                .containsExactly(new BigDecimal("39.80"), new BigDecimal("0.15"));
        assertThat(mug.getStockQuantity()).isEqualTo(3);
        assertThat(book.getStockQuantity()).isZero();
    }

    @Test
    public void rejectsRepeatedProductsBeforeReadingAnyRow() {
        assertThatThrownBy(() -> service.create(ALICE, request(item(10, 1), item(10, 2))))
                .isInstanceOfSatisfying(InvalidOrderRequestException.class,
                        exception -> assertThat(exception.getField()).isEqualTo("items"));
        verifyZeroInteractions(orders, products, users);
    }

    @Test
    public void doesNotSaveAnOrderWithAnInactiveProduct() {
        Product inactive = product(10, "19.90", 5, false);
        user(ALICE, 2, UserRole.CUSTOMER);

        assertConflict("PRODUCT_INACTIVE", () -> service.create(ALICE, request(item(10, 1))));
        assertThat(inactive.getStockQuantity()).isEqualTo(5);
        verify(orders, never()).saveAndFlush(any(PurchaseOrder.class));
    }

    @Test
    public void doesNotSaveAnOrderAboveTheAvailableStock() {
        Product scarce = product(10, "19.90", 5, true);
        user(ALICE, 2, UserRole.CUSTOMER);

        assertConflict("INSUFFICIENT_STOCK", () -> service.create(ALICE, request(item(10, 6))));
        assertThat(scarce.getStockQuantity()).isEqualTo(5);
        verify(orders, never()).saveAndFlush(any(PurchaseOrder.class));
    }

    @Test
    public void restoresTheStockOnlyInTheFirstCancellation() {
        Product mug = product(10, "19.90", 5, true);
        AppUser alice = user(ALICE, 2, UserRole.CUSTOMER);
        when(orders.findByIdForUpdate(1L)).thenReturn(Optional.of(order(alice, mug, 2)));

        OrderResponse cancelled = service.cancel(1, ALICE);
        OrderResponse repeated = service.cancel(1, ALICE);

        assertThat(cancelled.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(cancelled.getCancelledAt()).isNotNull();
        assertThat(repeated.getCancelledAt()).isEqualTo(cancelled.getCancelledAt());
        assertThat(mug.getStockQuantity()).isEqualTo(7);
        verify(products).findByIdForUpdate(10L);
    }

    @Test
    public void refusesACancellationThatWouldOverflowTheStock() {
        Product full = product(10, "19.90", Integer.MAX_VALUE - 1, true);
        AppUser alice = user(ALICE, 2, UserRole.CUSTOMER);
        PurchaseOrder order = order(alice, full, 2);
        when(orders.findByIdForUpdate(1L)).thenReturn(Optional.of(order));

        assertConflict("STOCK_LIMIT_EXCEEDED", () -> service.cancel(1, ALICE));
        assertThat(full.getStockQuantity()).isEqualTo(Integer.MAX_VALUE - 1);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CREATED);
        assertThat(order.getCancelledAt()).isNull();
    }

    @Test
    public void hidesAnOrderFromOtherCustomersButNotFromTheAdministrator() {
        AppUser alice = user(ALICE, 2, UserRole.CUSTOMER);
        user(BOB, 3, UserRole.CUSTOMER);
        user(ADMIN, 1, UserRole.ADMIN);
        PurchaseOrder order = new PurchaseOrder(alice, Instant.parse("2026-10-15T12:00:00Z"));
        when(orders.findById(1L)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> service.find(1, BOB)).isInstanceOf(OrderNotFoundException.class);
        assertThat(service.find(1, ALICE).getCustomerId()).isEqualTo(2L);
        assertThat(service.find(1, ADMIN).getCustomerId()).isEqualTo(2L);
    }

    private static void assertConflict(String code, ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOfSatisfying(OrderConflictException.class,
                exception -> assertThat(exception.getCode()).isEqualTo(code));
    }

    private Product product(long id, String price, int stock, boolean active) {
        Product product = new Product("SKU-" + id, "Produto " + id, new BigDecimal(price), stock, active);
        ReflectionTestUtils.setField(product, "id", id);
        when(products.findByIdForUpdate(id)).thenReturn(Optional.of(product));
        return product;
    }

    private AppUser user(String email, long id, UserRole role) {
        AppUser user = BeanUtils.instantiateClass(AppUser.class);
        ReflectionTestUtils.setField(user, "id", id);
        ReflectionTestUtils.setField(user, "role", role);
        when(users.findByEmail(email)).thenReturn(Optional.of(user));
        return user;
    }

    private static PurchaseOrder order(AppUser customer, Product product, int quantity) {
        PurchaseOrder order = new PurchaseOrder(customer, Instant.parse("2026-10-15T12:00:00Z"));
        order.addItem(product, quantity);
        return order;
    }

    private static CreateOrderRequest request(CreateOrderRequest.Item... items) {
        CreateOrderRequest request = new CreateOrderRequest();
        request.setItems(Arrays.asList(items));
        return request;
    }

    private static CreateOrderRequest.Item item(long productId, int quantity) {
        CreateOrderRequest.Item item = new CreateOrderRequest.Item();
        item.setProductId(productId);
        item.setQuantity(quantity);
        return item;
    }
}
