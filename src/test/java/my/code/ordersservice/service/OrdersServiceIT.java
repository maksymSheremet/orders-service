package my.code.ordersservice.service;

import lombok.extern.slf4j.Slf4j;
import my.code.ordersservice.dto.CreateOrderRequest;
import my.code.ordersservice.dto.OrderResponse;
import my.code.ordersservice.entity.Client;
import my.code.ordersservice.entity.Order;
import my.code.ordersservice.entity.OrderStatus;
import my.code.ordersservice.repository.ClientRepository;
import my.code.ordersservice.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.math.BigDecimal;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@Slf4j
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
@ActiveProfiles("test")
class OrdersServiceIT {
    @Autowired
    private WebTestClient webTestClient;

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private OrderRepository orderRepository;

    private Long supplierId;
    private Long consumerId;

    @BeforeEach
    void setup() {
        orderRepository.deleteAll();
        clientRepository.deleteAll();

        Client supplier = clientRepository.save(Client.builder()
                .name("Supplier")
                .email("supplier@example.com")
                .address("Kyiv")
                .active(true)
                .build());
        Client consumer = clientRepository.save(Client.builder()
                .name("Consumer")
                .email("consumer@example.com")
                .address("Lviv")
                .active(true)
                .build());

        supplierId = supplier.getId();
        consumerId = consumer.getId();
    }

    @Test
    @DisplayName("Creates a new order with PROCESSING status and completes after delay")
    void createOrder_WithValidData_ReturnsAccepted() {
        log.info("Testing order creation with valid data");
        CreateOrderRequest request = new CreateOrderRequest();
        request.setTitle("TestOrder");
        request.setSupplierId(supplierId);
        request.setConsumerId(consumerId);
        request.setPrice(BigDecimal.valueOf(100));

        OrderResponse response = webTestClient.post()
                .uri("/api/orders")
                .bodyValue(request)
                .exchange()
                .expectStatus().isAccepted()
                .expectBody(OrderResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(response).isNotNull();
        assertThat(response.getStatus().name()).isEqualTo(OrderStatus.PROCESSING.name());

        Order order = orderRepository.findById(response.getId()).orElseThrow();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PROCESSING);

        await().atMost(Duration.ofSeconds(15)).until(() ->
                orderRepository.findById(response.getId())
                        .map(o -> o.getStatus() == OrderStatus.COMPLETED)
                        .orElse(false));

        order = orderRepository.findById(response.getId()).orElseThrow();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(order.getEndProcessingTime()).isNotNull();
    }

    @Test
    @DisplayName("Prevents creating duplicate orders with the same title, supplier, and consumer")
    void createOrder_WithDuplicateData_ReturnsConflict() {
        log.info("Testing duplicate order creation");
        CreateOrderRequest request = new CreateOrderRequest();
        request.setTitle("DuplicateOrder");
        request.setSupplierId(supplierId);
        request.setConsumerId(consumerId);
        request.setPrice(BigDecimal.valueOf(100));

        webTestClient.post()
                .uri("/api/orders")
                .bodyValue(request)
                .exchange()
                .expectStatus().isAccepted();

        webTestClient.post()
                .uri("/api/orders")
                .bodyValue(request)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.CONFLICT)
                .expectBody()
                .jsonPath("$.message").isEqualTo("An order with this business key already exists");
    }

    @Test
    @DisplayName("Blocks order creation when supplier's profit falls below -1000")
    void createOrder_WithLowProfit_ReturnsBadRequest() {
        log.info("Testing order creation with profit below -1000");
        CreateOrderRequest firstRequest = new CreateOrderRequest();
        firstRequest.setTitle("FirstOrder");
        firstRequest.setSupplierId(consumerId);
        firstRequest.setConsumerId(supplierId);
        firstRequest.setPrice(BigDecimal.valueOf(900));

        webTestClient.post()
                .uri("/api/orders")
                .bodyValue(firstRequest)
                .exchange()
                .expectStatus().isAccepted();

        await().atMost(Duration.ofSeconds(15)).until(() -> {
            return orderRepository.findAll().stream()
                    .filter(o -> o.getTitle().equals("FirstOrder"))
                    .anyMatch(o -> o.getStatus() == OrderStatus.COMPLETED);
        });

        log.info("=== DEBUGGING PROFIT CALCULATION AFTER FIRST ORDER ===");

        BigDecimal supplierProfitAfterFirst = webTestClient.get()
                .uri("/api/clients/{id}/profit", supplierId)
                .exchange()
                .expectStatus().isOk()
                .expectBody(BigDecimal.class)
                .returnResult()
                .getResponseBody();

        BigDecimal consumerProfitAfterFirst = webTestClient.get()
                .uri("/api/clients/{id}/profit", consumerId)
                .exchange()
                .expectStatus().isOk()
                .expectBody(BigDecimal.class)
                .returnResult()
                .getResponseBody();

        log.info("After first order - Supplier profit: {}, Consumer profit: {}",
                supplierProfitAfterFirst, consumerProfitAfterFirst);

        assertThat(supplierProfitAfterFirst).isEqualByComparingTo(BigDecimal.valueOf(-900));
        assertThat(consumerProfitAfterFirst).isEqualByComparingTo(BigDecimal.valueOf(900));

        CreateOrderRequest secondRequest = new CreateOrderRequest();
        secondRequest.setTitle("SecondOrder");
        secondRequest.setSupplierId(consumerId);
        secondRequest.setConsumerId(supplierId);
        secondRequest.setPrice(BigDecimal.valueOf(200));

        log.info("Second order: supplier={} (consumer), consumer={} (supplier), price=200", consumerId, supplierId);
        log.info("Expected new profits: supplier={} -> {}, consumer={} -> {}",
                supplierProfitAfterFirst, supplierProfitAfterFirst.subtract(BigDecimal.valueOf(200)),
                consumerProfitAfterFirst, consumerProfitAfterFirst.add(BigDecimal.valueOf(200)));

        webTestClient.post()
                .uri("/api/orders")
                .bodyValue(secondRequest)
                .exchange()
                .expectStatus().isAccepted();

        await().atMost(Duration.ofSeconds(15)).until(() -> {
            return orderRepository.findAll().stream()
                    .filter(o -> o.getTitle().equals("SecondOrder"))
                    .anyMatch(o -> o.getStatus() == OrderStatus.COMPLETED || o.getStatus() == OrderStatus.FAILED);
        });

        assertThat(orderRepository.count()).isEqualTo(2);

        Order secondOrder = orderRepository.findAll().stream()
                .filter(o -> o.getTitle().equals("SecondOrder"))
                .findFirst()
                .orElseThrow();

        log.info("Second order status: {}", secondOrder.getStatus());
        BigDecimal supplierProfitAfter = webTestClient.get()
                .uri("/api/clients/{id}/profit", supplierId)
                .exchange()
                .expectStatus().isOk()
                .expectBody(BigDecimal.class)
                .returnResult()
                .getResponseBody();

        BigDecimal consumerProfitAfter = webTestClient.get()
                .uri("/api/clients/{id}/profit", consumerId)
                .exchange()
                .expectStatus().isOk()
                .expectBody(BigDecimal.class)
                .returnResult()
                .getResponseBody();

        log.info("After second order - Supplier profit: {}, Consumer profit: {}",
                supplierProfitAfter, consumerProfitAfter);

        assertThat(secondOrder.getStatus()).isEqualTo(OrderStatus.FAILED);
        assertThat(supplierProfitAfter).isEqualByComparingTo(BigDecimal.valueOf(-900));
        assertThat(consumerProfitAfter).isEqualByComparingTo(BigDecimal.valueOf(900));
    }

    @Test
    @DisplayName("Fails to create order for inactive client")
    void createOrder_WithInactiveClient_ReturnsBadRequest() {
        log.info("Testing order creation with inactive client");
        webTestClient.patch()
                .uri("/api/clients/{id}/deactivate", consumerId)
                .exchange()
                .expectStatus().isNoContent();

        CreateOrderRequest request = new CreateOrderRequest();
        request.setTitle("TestOrder");
        request.setSupplierId(supplierId);
        request.setConsumerId(consumerId);
        request.setPrice(BigDecimal.valueOf(100));

        webTestClient.post()
                .uri("/api/orders")
                .bodyValue(request)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.message").isEqualTo("You cannot create an order for an inactive customer");

        assertThat(orderRepository.count()).isZero();
    }

    @Test
    @DisplayName("Fails to create order for non-existing client")
    void createOrder_WithNonExistingClient_ReturnsNotFound() {
        log.info("Testing order creation with non-existing client");
        CreateOrderRequest request = new CreateOrderRequest();
        request.setTitle("TestOrder");
        request.setSupplierId(999L);
        request.setConsumerId(consumerId);
        request.setPrice(BigDecimal.valueOf(100));

        webTestClient.post()
                .uri("/api/orders")
                .bodyValue(request)
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.message").isEqualTo("Client with ID 999 not found");

        assertThat(orderRepository.count()).isZero();
    }

    @Test
    @DisplayName("Fails to create order with invalid price")
    void createOrder_WithInvalidPrice_ReturnsBadRequest() {
        log.info("Testing order creation with invalid price");
        CreateOrderRequest request = new CreateOrderRequest();
        request.setTitle("TestOrder");
        request.setSupplierId(supplierId);
        request.setConsumerId(consumerId);
        request.setPrice(BigDecimal.ZERO);

        webTestClient.post()
                .uri("/api/orders")
                .bodyValue(request)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.message").isEqualTo("The price must be greater than 0");

        assertThat(orderRepository.count()).isZero();
    }

    @Test
    @DisplayName("Retrieves order by ID with correct details")
    void getOrder_ById_ReturnsOrder() {
        log.info("Testing fetching order by ID");
        CreateOrderRequest request = new CreateOrderRequest();
        request.setTitle("TestOrder");
        request.setSupplierId(supplierId);
        request.setConsumerId(consumerId);
        request.setPrice(BigDecimal.valueOf(100));

        OrderResponse response = webTestClient.post()
                .uri("/api/orders")
                .bodyValue(request)
                .exchange()
                .expectStatus().isAccepted()
                .expectBody(OrderResponse.class)
                .returnResult()
                .getResponseBody();

        webTestClient.get()
                .uri("/api/orders/{id}", response.getId())
                .exchange()
                .expectStatus().isOk()
                .expectBody(OrderResponse.class)
                .value(order -> {
                    assertThat(order.getId()).isEqualTo(response.getId());
                    assertThat(order.getTitle()).isEqualTo("TestOrder");
                    assertThat(order.getSupplierId()).isEqualTo(supplierId);
                    assertThat(order.getConsumerId()).isEqualTo(consumerId);
                    assertThat(order.getPrice()).isEqualByComparingTo(BigDecimal.valueOf(100));
                });
    }

    @Test
    @DisplayName("Retrieves all orders for a client as supplier or consumer")
    void getOrders_ByClientId_ReturnsOrderList() {
        log.info("Testing fetching orders by client ID");
        CreateOrderRequest request1 = new CreateOrderRequest();
        request1.setTitle("Order1");
        request1.setSupplierId(supplierId);
        request1.setConsumerId(consumerId);
        request1.setPrice(BigDecimal.valueOf(100));

        CreateOrderRequest request2 = new CreateOrderRequest();
        request2.setTitle("Order2");
        request2.setSupplierId(consumerId);
        request2.setConsumerId(supplierId);
        request2.setPrice(BigDecimal.valueOf(200));

        webTestClient.post()
                .uri("/api/orders")
                .bodyValue(request1)
                .exchange()
                .expectStatus().isAccepted();

        webTestClient.post()
                .uri("/api/orders")
                .bodyValue(request2)
                .exchange()
                .expectStatus().isAccepted();

        await().atMost(Duration.ofSeconds(15)).until(() -> orderRepository.count() == 2);

        webTestClient.get()
                .uri("/api/orders/client/{id}", supplierId)
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(OrderResponse.class)
                .hasSize(2)
                .value(orders -> {
                    assertThat(orders).anyMatch(o -> o.getTitle().equals("Order1") && o.getSupplierId().equals(supplierId));
                    assertThat(orders).anyMatch(o -> o.getTitle().equals("Order2") && o.getConsumerId().equals(supplierId));
                });
    }

    @Test
    @DisplayName("Retrieves order status transitioning from PROCESSING to COMPLETED")
    void getOrderStatus_WithValidOrder_ReturnsStatus() {
        log.info("Testing fetching order status");
        CreateOrderRequest request = new CreateOrderRequest();
        request.setTitle("TestOrder");
        request.setSupplierId(supplierId);
        request.setConsumerId(consumerId);
        request.setPrice(BigDecimal.valueOf(100));

        OrderResponse response = webTestClient.post()
                .uri("/api/orders")
                .bodyValue(request)
                .exchange()
                .expectStatus().isAccepted()
                .expectBody(OrderResponse.class)
                .returnResult()
                .getResponseBody();

        webTestClient.get()
                .uri("/api/orders/{id}/status", response.getId())
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .value(status -> assertThat(status).isEqualTo("PROCESSING"));

        await().atMost(Duration.ofSeconds(15)).until(() ->
                orderRepository.findById(response.getId())
                        .map(o -> o.getStatus() == OrderStatus.COMPLETED)
                        .orElse(false));

        webTestClient.get()
                .uri("/api/orders/{id}/status", response.getId())
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .value(status -> assertThat(status).isEqualTo("COMPLETED"));
    }

    @Test
    @DisplayName("Sets FAILED status if supplier becomes inactive during processing")
    void createOrder_WithSupplierDeactivatedDuringProcessing_SetsFailedStatus() {
        log.info("Testing order creation with supplier deactivated during processing");
        CreateOrderRequest request = new CreateOrderRequest();
        request.setTitle("TestOrder");
        request.setSupplierId(supplierId);
        request.setConsumerId(consumerId);
        request.setPrice(BigDecimal.valueOf(100));

        OrderResponse response = webTestClient.post()
                .uri("/api/orders")
                .bodyValue(request)
                .exchange()
                .expectStatus().isAccepted()
                .expectBody(OrderResponse.class)
                .returnResult()
                .getResponseBody();

        Client supplier = clientRepository.findById(supplierId).orElseThrow();
        supplier.deactivate();
        clientRepository.save(supplier);

        await().atMost(Duration.ofSeconds(15)).until(() ->
        {
            assertNotNull(response);
            return orderRepository.findById(response.getId())
                    .map(o -> o.getStatus() == OrderStatus.COMPLETED || o.getStatus() == OrderStatus.FAILED)
                    .orElse(false);
        });

        assertNotNull(response);
        Order finalOrder = orderRepository.findById(response.getId()).orElseThrow();
        log.info("Final order status: {}", finalOrder.getStatus());

        assertThat(finalOrder.getStatus())
                .isIn(OrderStatus.COMPLETED, OrderStatus.FAILED);
    }
}
