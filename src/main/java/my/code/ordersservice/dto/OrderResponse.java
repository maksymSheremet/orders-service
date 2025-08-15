package my.code.ordersservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import my.code.ordersservice.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderResponse {
    private Long id;
    private String title;
    private Long supplierId;
    private String supplierName;
    private Long consumerId;
    private String consumerName;
    private BigDecimal price;
    private LocalDateTime startProcessingTime;
    private LocalDateTime endProcessingTime;
    private LocalDateTime createdAt;
    private OrderStatus status;
}
