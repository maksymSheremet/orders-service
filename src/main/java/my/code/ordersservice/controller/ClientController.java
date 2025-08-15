package my.code.ordersservice.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import my.code.ordersservice.dto.ClientResponse;
import my.code.ordersservice.dto.CreateClientRequest;
import my.code.ordersservice.service.ClientService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/clients")
@RequiredArgsConstructor
public class ClientController {

    private final ClientService clientService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ClientResponse createClient(@RequestBody @Valid CreateClientRequest request) {
        log.info("Creating client with email: {}", request.getEmail());
        return clientService.createClient(request);
    }

    @GetMapping("/{id}")
    public ClientResponse getClient(@PathVariable Long id) {
        log.info("Fetching client with id: {}", id);
        return clientService.getClient(id);
    }

    @PutMapping("/{id}")
    public ClientResponse updateClient(@PathVariable Long id, @RequestBody @Valid CreateClientRequest request) {
        log.info("Updating client with id: {}", id);
        return clientService.updateClient(id, request);
    }

    @PatchMapping("/{id}/deactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivateClient(@PathVariable Long id) {
        log.info("Deactivating client with id: {}", id);
        clientService.deactivateClient(id);
    }

    @GetMapping("/search")
    public List<ClientResponse> searchClients(@RequestParam @NotBlank String keyword) {
        log.info("Searching clients with keyword: {}", keyword);
        return clientService.searchClients(keyword);
    }

    @GetMapping("/profit-range")
    public List<ClientResponse> getClientsByProfitRange(@RequestParam @NotNull @PositiveOrZero BigDecimal min,
                                                        @RequestParam @NotNull @PositiveOrZero BigDecimal max) {
        log.info("Fetching clients with profit range: min={}, max={}", min, max);
        return clientService.getClientsByProfitRange(min, max);
    }

    @GetMapping("/{id}/profit")
    public BigDecimal getClientProfit(@PathVariable Long id) {
        log.info("Calculating profit for client with id: {}", id);
        return clientService.calculateClientProfit(id);
    }
}
