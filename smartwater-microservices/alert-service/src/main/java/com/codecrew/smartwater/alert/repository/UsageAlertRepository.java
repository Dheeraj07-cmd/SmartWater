package com.codecrew.smartwater.alert.repository;

import com.codecrew.smartwater.alert.model.UsageAlert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface UsageAlertRepository extends JpaRepository<UsageAlert, Long> {
    List<UsageAlert> findByHouseholdIdOrderByCreatedAtDesc(Long householdId);
    List<UsageAlert> findByHouseholdIdInOrderByCreatedAtDesc(Collection<Long> householdIds);
    long countByHouseholdIdInAndIsReadFalse(Collection<Long> householdIds);
    boolean existsByHouseholdIdAndAlertTypeAndMessage(Long householdId, String alertType, String message);
}