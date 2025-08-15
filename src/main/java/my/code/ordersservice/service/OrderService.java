package my.code.ordersservice.service;

import my.code.ordersservice.dto.CreateOrderRequest;
import my.code.ordersservice.dto.OrderResponse;

import java.util.List;

public interface OrderService {

    OrderResponse createOrder(CreateOrderRequest request);

    void processOrderAsync(Long orderId);

    OrderResponse getOrder(Long id);

    List<OrderResponse> getOrdersByClient(Long clientId);
}
