package com.codecrew.smartwater.billing.repository;

import com.codecrew.smartwater.billing.model.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
    List<Invoice> findByBillingCycleId(Long billingCycleId);
    List<Invoice> findByHouseholdIdOrderByIssueDateDesc(Long householdId);
    List<Invoice> findByBillingCycleApartmentId(Long apartmentId);
    boolean existsByBillingCycleId(Long billingCycleId);
}