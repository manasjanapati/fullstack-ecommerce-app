package com.ecommerce.backend;

import com.ecommerce.backend.dto.order.CheckoutRequest;
import com.ecommerce.backend.entity.*;
import com.ecommerce.backend.exception.BadRequestException;
import com.ecommerce.backend.repository.CartRepository;
import com.ecommerce.backend.repository.OrderRepository;
import com.ecommerce.backend.repository.ProductRepository;
import com.ecommerce.backend.repository.UserRepository;
import com.ecommerce.backend.service.OrderService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Regression test for a real bug: checkout used to take stock for the first items
 * and then fail on a later out-of-stock item, leaving the stock wrong.
 * Runs against the H2 database so the transaction rollback is real.
 */
@SpringBootTest
class CheckoutRollbackIntegrationTest {

    @Autowired OrderService orderService;
    @Autowired UserRepository userRepository;
    @Autowired ProductRepository productRepository;
    @Autowired CartRepository cartRepository;
    @Autowired OrderRepository orderRepository;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void failedCheckoutLeavesAllStockUnchanged() {
        User user = userRepository.save(User.builder()
                .name("Frank").email("frank@example.com").password("x").role(Role.CUSTOMER).build());
        Product inStock = productRepository.save(Product.builder()
                .name("In stock").price(10.0).stock(5).build());
        Product scarce = productRepository.save(Product.builder()
                .name("Scarce").price(10.0).stock(1).build());

        Cart cart = Cart.builder().user(user).items(new ArrayList<>()).build();
        cart.getItems().add(CartItem.builder().cart(cart).product(inStock).quantity(2).build());
        cart.getItems().add(CartItem.builder().cart(cart).product(scarce).quantity(2).build());
        cartRepository.save(cart);

        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken("frank@example.com", null));
        CheckoutRequest request = new CheckoutRequest();
        request.setShippingAddress("1 Main Street");
        request.setPhoneNumber("9999999999");
        long ordersBefore = orderRepository.count();

        assertThatThrownBy(() -> orderService.checkout(request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Scarce is out of stock");

        assertThat(productRepository.findById(inStock.getId()).orElseThrow().getStock()).isEqualTo(5);
        assertThat(productRepository.findById(scarce.getId()).orElseThrow().getStock()).isEqualTo(1);
        assertThat(orderRepository.count()).isEqualTo(ordersBefore);
    }
}
