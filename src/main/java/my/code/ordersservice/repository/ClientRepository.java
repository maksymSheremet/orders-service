package my.code.ordersservice.repository;

import my.code.ordersservice.dto.projection.ClientWithProfit;
import my.code.ordersservice.entity.Client;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface ClientRepository extends JpaRepository<Client, Long> {

    Optional<Client> findByEmail(String email);

    @Query("""
            SELECT c as client, COALESCE(SUM(
                CASE WHEN o.supplier.id = c.id THEN o.price ELSE -o.price END
            ), 0) as profit
            FROM Client c
            LEFT JOIN Order o ON c.id = o.supplier.id OR c.id = o.consumer.id
            WHERE LOWER(c.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(c.email) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(c.address) LIKE LOWER(CONCAT('%', :keyword, '%'))
            GROUP BY c
            """)
    List<ClientWithProfit> searchByKeywordWithProfit(String keyword);

    @Query("""
            SELECT c as client, COALESCE(SUM(
                CASE WHEN o.supplier.id = c.id THEN o.price ELSE -o.price END
            ), 0) as profit
            FROM Client c
            LEFT JOIN Order o ON c.id = o.supplier.id OR c.id = o.consumer.id
            GROUP BY c
            HAVING COALESCE(SUM(
                CASE WHEN o.supplier.id = c.id THEN o.price ELSE -o.price END
            ), 0) BETWEEN :minProfit AND :maxProfit
            """)
    List<ClientWithProfit> findClientsByProfitRangeWithProfit(BigDecimal minProfit, BigDecimal maxProfit);
}
