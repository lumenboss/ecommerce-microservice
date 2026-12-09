package com.ecommerce.orderservice.service;

import com.ecommerce.orderservice.client.ProductClient;
import com.ecommerce.orderservice.dto.OrderRequest;
import com.ecommerce.orderservice.dto.OrderResponse;
import com.ecommerce.orderservice.dto.ProductResponse;
import com.ecommerce.orderservice.entity.Order;
import com.ecommerce.orderservice.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductClient productClient;

    @Transactional
    public OrderResponse placeOrder(OrderRequest request) {
        // 1. Call product-service via OpenFeign & Eureka
        ProductResponse product = productClient.getProductById(request.productId());

        if (product.stockQuantity() < request.quantity()) {
            throw new IllegalArgumentException("Insufficient stock for product: " + product.name());
        }

        // 2. Deduct stock in product-service
        productClient.reduceStock(request.productId(), request.quantity());

        // 3. Calculate total price & save order in order_db
        BigDecimal totalPrice = product.price().multiply(BigDecimal.valueOf(request.quantity()));

        Order order = Order.builder()
                .orderNumber(UUID.randomUUID().toString())
                .productId(product.id())
                .productName(product.name())
                .quantity(request.quantity())
                .totalPrice(totalPrice)
                .status("CONFIRMED")
                .build();

        Order savedOrder = orderRepository.save(order);
        return mapToResponse(savedOrder);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getAllOrders() {
        return orderRepository.findAll().stream().map(this::mapToResponse).toList();
    }

    private OrderResponse mapToResponse(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getProductId(),
                order.getProductName(),
                order.getQuantity(),
                order.getTotalPrice(),
                order.getStatus(),
                order.getCreatedAt()
        );
    }
}
