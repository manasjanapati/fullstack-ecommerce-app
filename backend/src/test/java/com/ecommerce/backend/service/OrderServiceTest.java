package com.ecommerce.backend.service;

import com.ecommerce.backend.dto.order.CheckoutRequest;
import com.ecommerce.backend.dto.order.OrderResponse;
import com.ecommerce.backend.entity.*;
import com.ecommerce.backend.exception.BadRequestException;
import com.ecommerce.backend.repository.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock UserRepository userRepository;
    @Mock CartRepository cartRepository;
    @Mock OrderRepository orderRepository;
    @Mock OrderItemRepository orderItemRepository;
    @Mock ProductRepository productRepository;

    @InjectMocks OrderService orderService;

    private User user;
    private Cart cart;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken("alice@example.com", null));

        user = User.builder().id(1L).name("Alice").email("alice@example.com").role(Role.CUSTOMER).build();
        cart = Cart.builder().id(10L).user(user).items(new ArrayList<>()).build();

        // lenient: not every test reaches the cart lookup
        lenient().when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        lenient().when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private CheckoutRequest checkoutRequest() {
        CheckoutRequest request = new CheckoutRequest();
        request.setShippingAddress("1 Main Street");
        request.setPhoneNumber("9999999999");
        return request;
    }

    private Product product(long id, String name, double price, int stock) {
        return Product.builder().id(id).name(name).price(price).stock(stock).build();
    }

    @Test
    void checkoutWithEmptyCartIsRejected() {
        assertThatThrownBy(() -> orderService.checkout(checkoutRequest()))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Cart is empty");

        verify(orderRepository, never()).save(any());
    }

    @Test
    void checkoutComputesTotalReducesStockAndClearsCart() {
        Product phone = product(1L, "Phone", 500.0, 10);
        Product cable = product(2L, "Cable", 20.0, 5);
        cart.getItems().add(CartItem.builder().cart(cart).product(phone).quantity(2).build());
        cart.getItems().add(CartItem.builder().cart(cart).product(cable).quantity(3).build());
        when(orderRepository.save(any(Order.class))).thenAnswer(call -> {
            Order order = call.getArgument(0);
            order.setId(100L);
            return order;
        });

        OrderResponse response = orderService.checkout(checkoutRequest());

        assertThat(response.getTotalAmount()).isEqualTo(2 * 500.0 + 3 * 20.0);
        assertThat(response.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(response.getItems()).hasSize(2);
        assertThat(phone.getStock()).isEqualTo(8);
        assertThat(cable.getStock()).isEqualTo(2);
        assertThat(cart.getItems()).isEmpty();
        verify(orderItemRepository, times(2)).save(any(OrderItem.class));
    }

    @Test
    void checkoutWithTooLittleStockIsRejectedAndNoOrderIsSaved() {
        Product phone = product(1L, "Phone", 500.0, 1);
        cart.getItems().add(CartItem.builder().cart(cart).product(phone).quantity(2).build());

        assertThatThrownBy(() -> orderService.checkout(checkoutRequest()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Phone is out of stock");

        verify(orderRepository, never()).save(any());
        assertThat(cart.getItems()).hasSize(1);
    }

    @Test
    void myOrdersAreLoadedForTheLoggedInUser() {
        when(orderRepository.findByUserId(1L)).thenReturn(List.of());

        assertThat(orderService.getMyOrders()).isEmpty();
        verify(orderRepository).findByUserId(1L);
    }
}
