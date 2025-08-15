package my.code.ordersservice.service;

import my.code.ordersservice.dto.CreateOrderRequest;
import my.code.ordersservice.dto.OrderResponse;
import my.code.ordersservice.entity.Client;
import my.code.ordersservice.entity.Order;
import my.code.ordersservice.entity.OrderStatus;
import my.code.ordersservice.repository.ClientRepository;
import my.code.ordersservice.repository.OrderRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class OrdersServiceIT {

    @Autowired
    private OrderService orderService;

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Test
    @DisplayName("Creates a new order with PROCESSING status and completes after delay")
    void createOrder_ShouldCreateProcessingAndComplete() {
        Client supplier = clientRepository.save(Client.builder()
                .name("Supplier")
                .email("sup@example.com")
                .address("Address")
                .active(true)
                .build());

        Client consumer = clientRepository.save(Client.builder()
                .name("Consumer")
                .email("con@example.com")
                .address("Address")
                .active(true)
                .build());

        CreateOrderRequest request = new CreateOrderRequest();
        request.setTitle("Test Order");
        request.setSupplierId(supplier.getId());
        request.setConsumerId(consumer.getId());
        request.setPrice(BigDecimal.valueOf(100));

        OrderResponse response = orderService.createOrder(request);

        TestTransaction.flagForCommit();
        TestTransaction.end();

        orderService.processOrderAsync(response.getId());

        assertThat(response).isNotNull();
        assertThat(response.getStatus().name()).isEqualTo(OrderStatus.PROCESSING.name());

        Order orderBeforeProcessing = orderRepository.findById(response.getId()).orElseThrow();
        assertThat(orderBeforeProcessing.getStatus()).isEqualTo(OrderStatus.PROCESSING);

        await().atMost(Duration.ofSeconds(25)).untilAsserted(() -> {
            Order order = orderRepository.findById(response.getId()).orElseThrow();
            assertThat(order.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        });

        Order completedOrder = orderRepository.findById(response.getId()).orElseThrow();
        assertThat(completedOrder.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(completedOrder.getEndProcessingTime()).isNotNull();

        TestTransaction.start();
    }
}
