package com.ecommerce.backend.service;

import com.ecommerce.backend.dto.cart.AddToCartRequest;
import com.ecommerce.backend.dto.cart.CartResponse;
import com.ecommerce.backend.entity.*;
import com.ecommerce.backend.exception.BadRequestException;
import com.ecommerce.backend.exception.ResourceNotFoundException;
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
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock CartRepository cartRepository;
    @Mock CartItemRepository cartItemRepository;
    @Mock ProductRepository productRepository;
    @Mock UserRepository userRepository;

    @InjectMocks CartService cartService;

    private Cart cart;
    private Product phone;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken("alice@example.com", null));

        User user = User.builder().id(1L).email("alice@example.com").role(Role.CUSTOMER).build();
        cart = Cart.builder().id(10L).user(user).items(new ArrayList<>()).build();
        phone = Product.builder().id(5L).name("Phone").price(500.0).stock(3).build();

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private AddToCartRequest add(long productId, int quantity) {
        AddToCartRequest request = new AddToCartRequest();
        request.setProductId(productId);
        request.setQuantity(quantity);
        return request;
    }

    @Test
    void addingANewProductCreatesACartItem() {
        when(productRepository.findById(5L)).thenReturn(Optional.of(phone));
        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartIdAndProductId(10L, 5L)).thenReturn(Optional.empty());

        CartResponse response = cartService.addToCart(add(5L, 2));

        assertThat(response.getItems()).hasSize(1);
        assertThat(response.getGrandTotal()).isEqualTo(1000.0);
        verify(cartItemRepository).save(any(CartItem.class));
    }

    @Test
    void stockCheckCountsWhatIsAlreadyInTheCart() {
        // 2 already in the cart + 2 more = 4, but only 3 in stock
        CartItem existing = CartItem.builder().cart(cart).product(phone).quantity(2).build();
        cart.getItems().add(existing);
        when(productRepository.findById(5L)).thenReturn(Optional.of(phone));
        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartIdAndProductId(10L, 5L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> cartService.addToCart(add(5L, 2)))
                .isInstanceOf(BadRequestException.class);

        assertThat(existing.getQuantity()).isEqualTo(2);
        verify(cartItemRepository, never()).save(any());
    }

    @Test
    void addingAnUnknownProductIsNotFound() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.addToCart(add(99L, 1)))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
