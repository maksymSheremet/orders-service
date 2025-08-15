package my.code.ordersservice.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import my.code.ordersservice.dto.ClientResponse;
import my.code.ordersservice.dto.CreateClientRequest;
import my.code.ordersservice.entity.Client;
import my.code.ordersservice.exception.ClientNotFoundException;
import my.code.ordersservice.mapper.ClientMapper;
import my.code.ordersservice.repository.ClientRepository;
import my.code.ordersservice.repository.OrderRepository;
import my.code.ordersservice.service.ClientService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class ClientServiceImpl implements ClientService {

    private final ClientRepository clientRepository;
    private final OrderRepository orderRepository;
    private final ClientMapper clientMapper;

    @Override
    public ClientResponse createClient(CreateClientRequest request) {
        log.info("Creating client with email: {}", request.getEmail());

        if (clientRepository.findByEmail(request.getEmail()).isPresent()) {
            log.warn("Attempt to create client with existing email: {}", request.getEmail());
            throw new IllegalArgumentException("Client with email " + request.getEmail() + " already exists");
        }
        Client client = clientMapper.toEntity(request);
        Client savedClient = clientRepository.save(client);
        return clientMapper.toResponse(savedClient, BigDecimal.ZERO);
    }

    @Override
    @Transactional(readOnly = true)
    public ClientResponse getClient(Long id) {
        log.info("Fetching client with id: {}", id);
        Client client = findClientById(id);
        BigDecimal profit = orderRepository.calculateClientTotalProfit(id);
        return clientMapper.toResponse(client, profit);
    }

    @Override
    public ClientResponse updateClient(Long id, CreateClientRequest request) {
        log.info("Updating client with id: {}", id);
        Client client = findClientById(id);
        clientMapper.updateEntityFromRequest(request, client);
        Client savedClient = clientRepository.save(client);
        BigDecimal profit = orderRepository.calculateClientTotalProfit(id);
        return clientMapper.toResponse(savedClient, profit);
    }

    @Override
    public void deactivateClient(Long id) {
        log.info("Deactivating client with id: {}", id);
        Client client = findClientById(id);
        client.deactivate();
        clientRepository.save(client);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClientResponse> searchClients(String keyword) {
        validateKeyword(keyword);
        log.info("Searching clients with keyword: {}", keyword);
        return clientRepository.searchByKeywordWithProfit(keyword)
                .stream()
                .map(projection -> clientMapper.toResponse(projection.getClient(), projection.getProfit()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClientResponse> getClientsByProfitRange(BigDecimal minProfit, BigDecimal maxProfit) {
        log.info("Fetching clients with profit range: min={}, max={}", minProfit, maxProfit);
        return clientRepository.findClientsByProfitRangeWithProfit(minProfit, maxProfit)
                .stream()
                .map(projection -> clientMapper.toResponse(projection.getClient(), projection.getProfit()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal calculateClientProfit(Long id) {
        log.info("Calculating profit for client with id: {}", id);
        return orderRepository.calculateClientTotalProfit(id);
    }

    private Client findClientById(Long id) {
        return clientRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("Client not found: id={}", id);
                    return new ClientNotFoundException(id);
                });
    }

    private void validateKeyword(String keyword) {
        if (keyword == null || keyword.trim().length() <= 3) {
            log.warn("Invalid keyword: {}", keyword);
            throw new IllegalArgumentException("The keyword must be longer than 3 characters");
        }
    }
}
