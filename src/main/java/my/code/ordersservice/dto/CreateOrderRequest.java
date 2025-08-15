package my.code.ordersservice.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateOrderRequest {

    @NotBlank(message = "Order name is required")
    private String title;

    @NotNull(message = "Supplier is mandatory")
    private Long supplierId;

    @NotNull(message = "Consumer is mandatory")
    private Long consumerId;

    @DecimalMin(value = "0.01", message = "The price must be greater than 0")
    private BigDecimal price;
}
