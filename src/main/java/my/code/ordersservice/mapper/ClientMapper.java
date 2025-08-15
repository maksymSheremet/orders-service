package my.code.ordersservice.mapper;

import my.code.ordersservice.dto.ClientResponse;
import my.code.ordersservice.dto.CreateClientRequest;
import my.code.ordersservice.entity.Client;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import java.math.BigDecimal;

@Mapper(componentModel = "spring")
public interface ClientMapper {

    Client toEntity(CreateClientRequest request);

    ClientResponse toResponse(Client entity, BigDecimal profit);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "active", ignore = true)
    @Mapping(target = "inactiveSince", ignore = true)
    void updateEntityFromRequest(CreateClientRequest request, @MappingTarget Client client);
}