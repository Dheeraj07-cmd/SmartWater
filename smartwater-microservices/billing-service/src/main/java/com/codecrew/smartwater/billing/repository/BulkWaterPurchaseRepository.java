package com.codecrew.smartwater.billing.repository;

import com.codecrew.smartwater.billing.model.BulkWaterPurchase;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BulkWaterPurchaseRepository extends JpaRepository<BulkWaterPurchase, Long> {
    List<BulkWaterPurchase> findByBillingCycleId(Long billingCycleId);
    List<BulkWaterPurchase> findByApartmentId(Long apartmentId);
}