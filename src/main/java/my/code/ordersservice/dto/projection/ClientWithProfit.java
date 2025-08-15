package my.code.ordersservice.dto.projection;

import my.code.ordersservice.entity.Client;

import java.math.BigDecimal;

public interface ClientWithProfit {

    Client getClient();

    BigDecimal getProfit();
}
