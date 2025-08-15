package my.code.ordersservice.service;

import my.code.ordersservice.dto.ClientResponse;
import my.code.ordersservice.dto.CreateClientRequest;

import java.math.BigDecimal;
import java.util.List;

public interface ClientService {

    ClientResponse createClient(CreateClientRequest request);

    ClientResponse getClient(Long id);

    ClientResponse updateClient(Long id, CreateClientRequest request);

    void deactivateClient(Long id);

    List<ClientResponse> searchClients(String keyword);

    List<ClientResponse> getClientsByProfitRange(BigDecimal minProfit, BigDecimal maxProfit);

    BigDecimal calculateClientProfit(Long id);
}