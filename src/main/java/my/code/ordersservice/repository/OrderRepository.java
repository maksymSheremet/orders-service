package my.code.ordersservice.repository;

import my.code.ordersservice.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

    Optional<Order> findByTitleAndSupplierIdAndConsumerId(String title, Long supplierId, Long consumerId);

    List<Order> findBySupplierIdOrConsumerId(Long supplierId, Long consumerId);

    @Query("""
            SELECT COALESCE(SUM(
                CASE WHEN o.supplier.id = :clientId THEN o.price ELSE -o.price END
            ), 0)
            FROM Order o
            WHERE (o.supplier.id = :clientId OR o.consumer.id = :clientId)
            AND o.status = 'COMPLETED'
            """)
    BigDecimal calculateClientTotalProfit(@Param("clientId") Long clientId);
}
