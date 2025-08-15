package my.code.ordersservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import my.code.ordersservice.dto.CreateOrderRequest;
import my.code.ordersservice.dto.OrderResponse;
import my.code.ordersservice.service.OrderService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public OrderResponse createOrder(@RequestBody @Valid CreateOrderRequest request) {
        log.info("Creating order with title: {}", request.getTitle());

        OrderResponse response = orderService.createOrder(request);
        orderService.processOrderAsync(response.getId());

        return response;
    }

    @GetMapping("/{id}")
    public OrderResponse getOrder(@PathVariable Long id) {
        log.info("Fetching order with id: {}", id);
        return orderService.getOrder(id);
    }

    @GetMapping("/client/{clientId}")
    public List<OrderResponse> getOrdersByClient(@PathVariable Long clientId) {
        log.info("Fetching orders for client with id: {}", clientId);
        return orderService.getOrdersByClient(clientId);
    }

    @GetMapping("/{id}/status")
    public String getOrderStatus(@PathVariable Long id) {
        return orderService.getOrder(id).getStatus().name();
    }
}
