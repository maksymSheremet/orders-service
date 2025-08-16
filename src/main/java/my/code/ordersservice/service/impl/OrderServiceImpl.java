package my.code.ordersservice.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import my.code.ordersservice.dto.CreateOrderRequest;
import my.code.ordersservice.dto.OrderResponse;
import my.code.ordersservice.entity.Client;
import my.code.ordersservice.entity.Order;
import my.code.ordersservice.entity.OrderStatus;
import my.code.ordersservice.exception.BusinessException;
import my.code.ordersservice.exception.ClientNotFoundException;
import my.code.ordersservice.exception.OrderConflictException;
import my.code.ordersservice.mapper.OrderMapper;
import my.code.ordersservice.repository.ClientRepository;
import my.code.ordersservice.repository.OrderRepository;
import my.code.ordersservice.service.OrderService;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final ClientRepository clientRepository;
    private final OrderMapper orderMapper;
    private final Random random = new Random();

    @Override
    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request) {
        log.info("Starting order creation for title: {}", request.getTitle());

        Client supplier = clientRepository.findById(request.getSupplierId())
                .orElseThrow(() -> new ClientNotFoundException(request.getSupplierId()));
        Client consumer = clientRepository.findById(request.getConsumerId())
                .orElseThrow(() -> new ClientNotFoundException(request.getConsumerId()));

        if (!supplier.isActive() || !consumer.isActive()) {
            log.warn("Attempt to create order with inactive client: supplier={}, consumer={}",
                    supplier.getId(), consumer.getId());
            throw new BusinessException("You cannot create an order for an inactive customer");
        }

        if (request.getPrice() == null || request.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            log.warn("Invalid price for order: title={}, price={}", request.getTitle(), request.getPrice());
            throw new BusinessException("The price must be greater than 0");
        }

        if (orderRepository.findByTitleAndSupplierIdAndConsumerId(
                request.getTitle(),
                request.getSupplierId(),
                request.getConsumerId()).isPresent()) {
            throw new OrderConflictException("An order with this business key already exists");
        }

        Order order = orderMapper.toEntity(request);
        order.setSupplier(supplier);
        order.setConsumer(consumer);
        order.setStatus(OrderStatus.PROCESSING);
        order.setStartProcessingTime(LocalDateTime.now());
        order.setCreatedAt(LocalDateTime.now());

        Order savedOrder = orderRepository.save(order);
        log.info("Order saved with PROCESSING status: id={}", savedOrder.getId());

        return orderMapper.toResponse(savedOrder);
    }


    @Override
    @Async("orderProcessingExecutor")
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void processOrderAsync(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new BusinessException("Order not found"));

        Client supplier = clientRepository.findById(order.getSupplier().getId()).orElseThrow();
        Client consumer = clientRepository.findById(order.getConsumer().getId()).orElseThrow();

        if (!supplier.isActive() || !consumer.isActive()) {
            log.warn("Order processing failed due to inactive client: supplier={}, consumer={}",
                    supplier.getId(), consumer.getId());
            order.setStatus(OrderStatus.FAILED);
            order.setEndProcessingTime(LocalDateTime.now());
            orderRepository.save(order);
            return;
        }

        try {
            log.info("Order processing started: id={}", orderId);

            BigDecimal supplierCurrentProfit = orderRepository.calculateClientTotalProfit(order.getSupplier().getId());
            BigDecimal consumerCurrentProfit = orderRepository.calculateClientTotalProfit(order.getConsumer().getId());

            BigDecimal supplierNewProfit = supplierCurrentProfit.add(order.getPrice());
            BigDecimal consumerNewProfit = consumerCurrentProfit.subtract(order.getPrice());

            if (supplierNewProfit.compareTo(BigDecimal.valueOf(-1000)) < 0 ||
                consumerNewProfit.compareTo(BigDecimal.valueOf(-1000)) < 0) {

                log.warn("Blocking order {} because client's profit will fall below -1000. " +
                         "Supplier: {} -> {}, Consumer: {} -> {}",
                        orderId, supplierCurrentProfit, supplierNewProfit,
                        consumerCurrentProfit, consumerNewProfit);

                order.setStatus(OrderStatus.FAILED);
                order.setEndProcessingTime(LocalDateTime.now());
                orderRepository.save(order);
                return;
            }

            simulateProcessingDelay();

            order.setStatus(OrderStatus.COMPLETED);
            order.setEndProcessingTime(LocalDateTime.now());
            orderRepository.save(order);
            log.info("Order completed successfully: id={}, supplier profit: {} -> {}, consumer profit: {} -> {}",
                    orderId, supplierCurrentProfit, supplierNewProfit,
                    consumerCurrentProfit, consumerNewProfit);
        } catch (Exception e) {
            order.setStatus(OrderStatus.FAILED);
            order.setEndProcessingTime(LocalDateTime.now());
            orderRepository.save(order);
            log.error("Order processing failed: id={}", orderId, e);
        }
    }

    @Override
    public OrderResponse getOrder(Long id) {
        log.info("Fetching order with id: {}", id);
        return orderRepository.findById(id)
                .map(orderMapper::toResponse)
                .orElseThrow(() -> {
                    log.warn("Order not found: id={}", id);
                    return new BusinessException("Order not found");
                });
    }

    @Override
    public List<OrderResponse> getOrdersByClient(Long clientId) {
        log.info("Fetching orders for client: id={}", clientId);
        return orderRepository.findBySupplierIdOrConsumerId(clientId, clientId)
                .stream()
                .map(orderMapper::toResponse)
                .toList();
    }

    private void simulateProcessingDelay() {
        try {
            int delaySeconds = random.nextInt(10) + 1;
            log.debug("Simulating processing delay: {} seconds", delaySeconds);
            Thread.sleep(delaySeconds * 1000L);
        } catch (InterruptedException e) {
            log.warn("Processing delay interrupted for thread: {}", Thread.currentThread().getName());
            Thread.currentThread().interrupt();
            throw new BusinessException("Order processing was interrupted");
        }
    }
}
