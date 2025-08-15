package my.code.ordersservice.mapper;

import my.code.ordersservice.dto.CreateOrderRequest;
import my.code.ordersservice.dto.OrderResponse;
import my.code.ordersservice.entity.Order;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface OrderMapper {

    Order toEntity(CreateOrderRequest request);

    @Mapping(source = "supplier.id", target = "supplierId")
    @Mapping(source = "supplier.name", target = "supplierName")
    @Mapping(source = "consumer.id", target = "consumerId")
    @Mapping(source = "consumer.name", target = "consumerName")
    OrderResponse toResponse(Order entity);
}
