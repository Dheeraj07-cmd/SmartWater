package com.codecrew.smartwater.billing.service;

import com.codecrew.smartwater.billing.client.BillingMeterClient;
import com.codecrew.smartwater.billing.dto.internal.ApartmentDto;
import com.codecrew.smartwater.billing.dto.internal.HouseholdSummaryDto;
import com.codecrew.smartwater.billing.dto.request.BillingCycleRequest;
import com.codecrew.smartwater.billing.dto.request.BulkPurchaseRequest;
import com.codecrew.smartwater.billing.dto.request.TariffPlanRequest;
import com.codecrew.smartwater.billing.dto.response.BillingCycleResponse;
import com.codecrew.smartwater.billing.dto.response.BulkPurchaseResponse;
import com.codecrew.smartwater.billing.dto.response.InvoiceResponse;
import com.codecrew.smartwater.billing.dto.response.TariffPlanResponse;
import com.codecrew.smartwater.billing.kafka.BillingEventProducer;
import com.codecrew.smartwater.billing.model.BillingCycle;
import com.codecrew.smartwater.billing.model.BulkWaterPurchase;
import com.codecrew.smartwater.billing.model.Invoice;
import com.codecrew.smartwater.billing.model.TariffPlan;
import com.codecrew.smartwater.billing.repository.BillingCycleRepository;
import com.codecrew.smartwater.billing.repository.BulkWaterPurchaseRepository;
import com.codecrew.smartwater.billing.repository.InvoiceRepository;
import com.codecrew.smartwater.billing.repository.TariffPlanRepository;
import com.codecrew.smartwater.common.ApiResponse;
import com.codecrew.smartwater.common.dto.UserDto;
import com.codecrew.smartwater.common.enums.CycleStatus;
import com.codecrew.smartwater.common.enums.InvoiceStatus;
import com.codecrew.smartwater.common.event.BillingCycleClosedEvent;
import com.codecrew.smartwater.common.event.InvoiceGeneratedEvent;
import com.codecrew.smartwater.common.exception.ApiException;
import com.codecrew.smartwater.common.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class BillingEngineService {

    private static final Logger logger = LoggerFactory.getLogger(BillingEngineService.class);

    private final BillingCycleRepository cycleRepo;
    private final TariffPlanRepository tariffRepo;
    private final BulkWaterPurchaseRepository purchaseRepo;
    private final InvoiceRepository invoiceRepo;
    private final PdfGeneratorService pdfGeneratorService;
    private final RestClient restClient;
    private final BillingEventProducer billingEventProducer;
    private final BillingMeterClient billingMeterClient;
    private final StringRedisTemplate stringRedisTemplate;

    public BillingEngineService(BillingCycleRepository cycleRepo,
                                TariffPlanRepository tariffRepo,
                                BulkWaterPurchaseRepository purchaseRepo,
                                InvoiceRepository invoiceRepo,
                                PdfGeneratorService pdfGeneratorService,
                                RestClient.Builder loadBalancedRestClientBuilder,
                                BillingEventProducer billingEventProducer,
                                BillingMeterClient billingMeterClient,
                                StringRedisTemplate stringRedisTemplate) {
        this.cycleRepo = cycleRepo;
        this.tariffRepo = tariffRepo;
        this.purchaseRepo = purchaseRepo;
        this.invoiceRepo = invoiceRepo;
        this.pdfGeneratorService = pdfGeneratorService;
        this.restClient = loadBalancedRestClientBuilder.build();
        this.billingEventProducer = billingEventProducer;
        this.billingMeterClient = billingMeterClient;
        this.stringRedisTemplate = stringRedisTemplate;
    }

    // ==================== Admin Management Operations ====================

    @CacheEvict(value = "activeTariff", key = "#request.apartmentId")
    @Transactional
    public TariffPlanResponse createTariffPlan(TariffPlanRequest request) {
        verifyApartmentExists(request.getApartmentId());

        TariffPlan plan = TariffPlan.builder()
                .apartmentId(request.getApartmentId())
                .planName(request.getPlanName().trim())
                .baseRatePerKl(request.getBaseRatePerKl())
                .tier1ThresholdKl(request.getTier1ThresholdKl())
                .tier2RatePerKl(request.getTier2RatePerKl())
                .tier2ThresholdKl(request.getTier2ThresholdKl())
                .tier3RatePerKl(request.getTier3RatePerKl())
                .effectiveFrom(request.getEffectiveFrom())
                .isActive(true)
                .build();

        return toTariffResponse(tariffRepo.save(plan));
    }

    @Transactional
    public BillingCycleResponse createBillingCycle(BillingCycleRequest request) {
        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new ApiException("Cycle end date cannot be before start date", HttpStatus.BAD_REQUEST);
        }
        verifyApartmentExists(request.getApartmentId());

        BillingCycle cycle = BillingCycle.builder()
                .apartmentId(request.getApartmentId())
                .cycleName(request.getCycleName().trim())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .status(CycleStatus.OPEN)
                .build();

        return toCycleResponse(cycleRepo.save(cycle));
    }

    @Transactional(readOnly = true)
    public List<BillingCycleResponse> getCyclesByApartment(Long apartmentId) {
        return cycleRepo.findByApartmentIdOrderByStartDateDesc(apartmentId).stream()
                .map(this::toCycleResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public BulkPurchaseResponse addBulkPurchase(BulkPurchaseRequest request) {
        verifyApartmentExists(request.getApartmentId());

        BillingCycle cycle = cycleRepo.findById(request.getBillingCycleId())
                .orElseThrow(() -> new ResourceNotFoundException("BillingCycle", "id", request.getBillingCycleId()));

        if (!cycle.getApartmentId().equals(request.getApartmentId())) {
            throw new ApiException("Billing cycle does not belong to the selected apartment", HttpStatus.BAD_REQUEST);
        }

        BulkWaterPurchase purchase = BulkWaterPurchase.builder()
                .apartmentId(request.getApartmentId())
                .billingCycle(cycle)
                .purchaseDate(request.getPurchaseDate())
                .volumeKl(request.getVolumeKl())
                .totalCost(request.getTotalCost())
                .vendorName(request.getVendorName())
                .build();

        BulkWaterPurchase saved = purchaseRepo.save(purchase);
        return BulkPurchaseResponse.builder()
                .id(saved.getId())
                .apartmentId(saved.getApartmentId())
                .billingCycleId(saved.getBillingCycle().getId())
                .purchaseDate(saved.getPurchaseDate())
                .volumeKl(saved.getVolumeKl())
                .totalCost(saved.getTotalCost())
                .vendorName(saved.getVendorName())
                .build();
    }

    // ==================== Core Tiered & Shared Billing Engine ====================

    @Transactional
    public List<InvoiceResponse> generateInvoicesForCycle(Long cycleId) {
        String idempotencyKey = "smartwater::idempotency:billing:cycle:" + cycleId;
        boolean lockAcquired = false;

        try {
            Boolean acquired = stringRedisTemplate.opsForValue()
                    .setIfAbsent(idempotencyKey, "IN_PROGRESS", Duration.ofMinutes(10));
            if (Boolean.FALSE.equals(acquired)) {
                throw new ApiException(
                        "Invoice generation is already in progress or recently completed for cycle #" + cycleId,
                        HttpStatus.CONFLICT
                );
            }
            lockAcquired = true;
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            logger.warn("Redis unavailable for idempotency check on cycleId={}; proceeding with DB guard: {}", cycleId, ex.getMessage());
        }

        try {
            BillingCycle cycle = cycleRepo.findById(cycleId)
                    .orElseThrow(() -> new ResourceNotFoundException("BillingCycle", "id", cycleId));

            if (cycle.getStatus() != CycleStatus.OPEN) {
                throw new ApiException("Invoices can only be generated for OPEN billing cycles.", HttpStatus.BAD_REQUEST);
            }
            if (invoiceRepo.existsByBillingCycleId(cycleId)) {
                throw new ApiException("Invoices already exist for this billing cycle.", HttpStatus.BAD_REQUEST);
            }

            Long apartmentId = cycle.getApartmentId();
            TariffPlan tariff = tariffRepo.findFirstByApartmentIdAndIsActiveTrueOrderByEffectiveFromDesc(apartmentId)
                    .orElseThrow(() -> new ApiException("No active tariff plan found for apartment. Create a Tariff Plan first.", HttpStatus.BAD_REQUEST));

            List<HouseholdSummaryDto> households = fetchHouseholdsByApartment(apartmentId);
            if (households.isEmpty()) {
                throw new ApiException("No households registered in this apartment complex.", HttpStatus.BAD_REQUEST);
            }

            // Protected by Resilience4j @CircuitBreaker + @Retry with CQRS ledger fallback
            Map<Long, BigDecimal> meterUsageMap = billingMeterClient.fetchMeterUsageTotals(
                    apartmentId, cycle.getStartDate(), cycle.getEndDate());

            Map<Long, UserDto> residentMap = fetchAllActiveResidents().stream()
                    .collect(Collectors.toMap(UserDto::getId, Function.identity(), (a, b) -> a));

            List<BulkWaterPurchase> bulkPurchases = purchaseRepo.findByBillingCycleId(cycleId);
            BigDecimal totalBulkCost = bulkPurchases.stream()
                    .map(BulkWaterPurchase::getTotalCost)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal totalApartmentArea = households.stream()
                    .map(HouseholdSummaryDto::getAreaSqFt)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            List<Invoice> invoices = new ArrayList<>();
            Map<Long, String> flatNumberByHousehold = new HashMap<>();
            BigDecimal allocatedSharedSoFar = BigDecimal.ZERO;

            for (int i = 0; i < households.size(); i++) {
                HouseholdSummaryDto household = households.get(i);
                boolean isLastHousehold = (i == households.size() - 1);
                flatNumberByHousehold.put(household.getHouseholdId(), household.getFlatNumber());

                BigDecimal householdConsumption = (household.getMeterId() != null)
                        ? meterUsageMap.getOrDefault(household.getMeterId(), BigDecimal.ZERO)
                        : BigDecimal.ZERO;

                BigDecimal meteredCharge = calculateTieredCharge(householdConsumption, tariff);

                BigDecimal sharedAreaCharge = BigDecimal.ZERO;
                if (totalBulkCost.compareTo(BigDecimal.ZERO) > 0
                        && totalApartmentArea.compareTo(BigDecimal.ZERO) > 0
                        && household.getAreaSqFt() != null) {
                    if (isLastHousehold) {
                        sharedAreaCharge = totalBulkCost.subtract(allocatedSharedSoFar).max(BigDecimal.ZERO);
                    } else {
                        BigDecimal sharedAreaRatio = household.getAreaSqFt().divide(totalApartmentArea, 6, RoundingMode.HALF_UP);
                        sharedAreaCharge = totalBulkCost.multiply(sharedAreaRatio).setScale(2, RoundingMode.HALF_UP);
                        allocatedSharedSoFar = allocatedSharedSoFar.add(sharedAreaCharge);
                    }
                }

                Invoice newInvoice = Invoice.builder()
                        .householdId(household.getHouseholdId())
                        .billingCycle(cycle)
                        .invoiceNumber("INV-" + cycle.getId() + "-" + household.getHouseholdId() + "-" + UUID.randomUUID().toString().substring(0, 5).toUpperCase())
                        .issueDate(LocalDate.now())
                        .dueDate(LocalDate.now().plusDays(15))
                        .consumptionKl(householdConsumption)
                        .meteredCharge(meteredCharge)
                        .sharedAreaCharge(sharedAreaCharge)
                        .totalAmount(meteredCharge.add(sharedAreaCharge))
                        .status(InvoiceStatus.UNPAID)
                        .build();

                String residentDisplay = buildResidentDisplay(household.getResidentId(), residentMap);
                String savedPdfPath = pdfGeneratorService.generateInvoicePdf(
                        newInvoice, household.getApartmentName(), household.getFlatNumber(), residentDisplay);
                newInvoice.setPdfPath(savedPdfPath);

                invoices.add(newInvoice);
            }

            List<Invoice> savedInvoices = invoiceRepo.saveAll(invoices);
            cycle.setStatus(CycleStatus.FINALIZED);
            cycleRepo.save(cycle);

            Map<Long, HouseholdSummaryDto> householdById = households.stream()
                    .collect(Collectors.toMap(HouseholdSummaryDto::getHouseholdId, Function.identity(), (a, b) -> a));

            for (Invoice savedInv : savedInvoices) {
                HouseholdSummaryDto h = householdById.get(savedInv.getHouseholdId());
                UserDto resident = (h != null && h.getResidentId() != null) ? residentMap.get(h.getResidentId()) : null;

                billingEventProducer.publishInvoiceGenerated(InvoiceGeneratedEvent.builder()
                        .invoiceId(savedInv.getId())
                        .invoiceNumber(savedInv.getInvoiceNumber())
                        .householdId(savedInv.getHouseholdId())
                        .flatNumber(h != null ? h.getFlatNumber() : "N/A")
                        .cycleName(cycle.getCycleName())
                        .residentName(resident != null ? (resident.getFirstName() + " " + resident.getLastName()).trim() : "Resident")
                        .residentEmail(resident != null ? resident.getEmail() : null)
                        .consumptionKl(savedInv.getConsumptionKl())
                        .meteredCharge(savedInv.getMeteredCharge())
                        .sharedAreaCharge(savedInv.getSharedAreaCharge())
                        .totalAmount(savedInv.getTotalAmount())
                        .dueDate(savedInv.getDueDate())
                        .build());
            }

            billingEventProducer.publishBillingCycleClosed(BillingCycleClosedEvent.builder()
                    .cycleId(cycle.getId())
                    .apartmentId(cycle.getApartmentId())
                    .cycleName(cycle.getCycleName())
                    .startDate(cycle.getStartDate())
                    .endDate(cycle.getEndDate())
                    .invoicesGeneratedCount(savedInvoices.size())
                    .build());

            if (lockAcquired) {
                try {
                    stringRedisTemplate.opsForValue().set(idempotencyKey, "COMPLETED", Duration.ofMinutes(10));
                } catch (Exception ex) {
                    logger.warn("Could not mark idempotency key COMPLETED for cycleId={}: {}", cycleId, ex.getMessage());
                }
            }
            return savedInvoices.stream()
                    .map(inv -> toInvoiceResponse(inv, flatNumberByHousehold.getOrDefault(inv.getHouseholdId(), "Flat #" + inv.getHouseholdId())))
                    .collect(Collectors.toList());
        } catch (RuntimeException ex) {
            if (lockAcquired) {
                try {
                    stringRedisTemplate.delete(idempotencyKey);
                } catch (Exception ignored) {}
            }
            throw ex;
        }
    }

    public BigDecimal calculateTieredCharge(BigDecimal consumption, TariffPlan tariff) {
        BigDecimal totalCharge = BigDecimal.ZERO;

        if (consumption == null || consumption.compareTo(BigDecimal.ZERO) <= 0
                || tariff.getBaseRatePerKl() == null || tariff.getTier1ThresholdKl() == null) {
            return totalCharge.setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal tier1Usage = consumption.min(tariff.getTier1ThresholdKl());
        totalCharge = totalCharge.add(tier1Usage.multiply(tariff.getBaseRatePerKl()));

        if (consumption.compareTo(tariff.getTier1ThresholdKl()) > 0 && tariff.getTier2RatePerKl() != null) {
            BigDecimal remaining = consumption.subtract(tariff.getTier1ThresholdKl());

            if (tariff.getTier2ThresholdKl() != null && tariff.getTier2ThresholdKl().compareTo(tariff.getTier1ThresholdKl()) > 0) {
                BigDecimal tier2Capacity = tariff.getTier2ThresholdKl().subtract(tariff.getTier1ThresholdKl());
                BigDecimal tier2Usage = remaining.min(tier2Capacity);
                totalCharge = totalCharge.add(tier2Usage.multiply(tariff.getTier2RatePerKl()));

                if (remaining.compareTo(tier2Capacity) > 0 && tariff.getTier3RatePerKl() != null) {
                    BigDecimal tier3Usage = remaining.subtract(tier2Capacity);
                    totalCharge = totalCharge.add(tier3Usage.multiply(tariff.getTier3RatePerKl()));
                }
            } else {
                totalCharge = totalCharge.add(remaining.multiply(tariff.getTier2RatePerKl()));
            }
        }

        return totalCharge.setScale(2, RoundingMode.HALF_UP);
    }

    // ==================== Resident Invoice Endpoints ====================

    @Transactional(readOnly = true)
    public List<InvoiceResponse> getResidentInvoices(String email) {
        UserDto user = fetchUserByEmail(email);
        if (user == null) {
            throw new ResourceNotFoundException("User", "email", email);
        }

        HouseholdSummaryDto household = fetchHouseholdByResidentId(user.getId());
        if (household == null) {
            return Collections.emptyList();
        }

        return invoiceRepo.findByHouseholdIdOrderByIssueDateDesc(household.getHouseholdId()).stream()
                .map(inv -> toInvoiceResponse(inv, household.getFlatNumber()))
                .collect(Collectors.toList());
    }

    @Transactional
    public PdfDownloadResult getInvoicePdfResource(Long invoiceId, String email, boolean isAdmin) {
        Invoice invoice = invoiceRepo.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", invoiceId));

        HouseholdSummaryDto household = fetchHouseholdById(invoice.getHouseholdId());

        if (!isAdmin) {
            UserDto user = fetchUserByEmail(email);
            if (user == null || household == null || !user.getId().equals(household.getResidentId())) {
                throw new ApiException("You do not have permission to download this invoice.", HttpStatus.FORBIDDEN);
            }
        }

        Path pdfPath = (invoice.getPdfPath() != null && !invoice.getPdfPath().isBlank())
                ? Paths.get(invoice.getPdfPath())
                : null;

        if (pdfPath == null || !Files.exists(pdfPath)) {
            UserDto resident = (household != null && household.getResidentId() != null)
                    ? fetchUserById(household.getResidentId())
                    : null;
            String residentDisplay = resident != null
                    ? (resident.getFirstName() + " " + resident.getLastName()).trim() + " (" + resident.getEmail() + ")"
                    : "Unassigned (Vacant Flat)";
            String apartmentName = household != null ? household.getApartmentName() : "Apartment Complex";
            String flatNumber = household != null ? household.getFlatNumber() : "N/A";

            String regenerated = pdfGeneratorService.generateInvoicePdf(invoice, apartmentName, flatNumber, residentDisplay);
            invoice.setPdfPath(regenerated);
            invoiceRepo.save(invoice);
            pdfPath = Paths.get(regenerated);
        }

        return new PdfDownloadResult(invoice.getInvoiceNumber() + ".pdf", new FileSystemResource(pdfPath));
    }

    public record PdfDownloadResult(String fileName, Resource resource) {}

    // ==================== Internal Analytics & Alert Bridge ====================

    @Transactional(readOnly = true)
    public Map<String, Object> getApartmentBillingSummary(Long apartmentId) {
        List<Invoice> invoices = invoiceRepo.findByBillingCycleApartmentId(apartmentId);
        List<BulkWaterPurchase> purchases = purchaseRepo.findByApartmentId(apartmentId);

        long pendingInvoices = invoices.stream()
                .filter(i -> i.getStatus() == InvoiceStatus.UNPAID)
                .count();

        BigDecimal totalSharedExpenses = purchases.stream()
                .map(BulkWaterPurchase::getTotalCost)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalAllocatedExpenses = invoices.stream()
                .map(Invoice::getSharedAreaCharge)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalMeteredRevenue = invoices.stream()
                .map(Invoice::getMeteredCharge)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Object> summary = new HashMap<>();
        summary.put("pendingInvoices", pendingInvoices);
        summary.put("totalSharedExpenses", totalSharedExpenses);
        summary.put("totalAllocatedExpenses", totalAllocatedExpenses);
        summary.put("totalMeteredRevenue", totalMeteredRevenue);
        return summary;
    }

    @Cacheable(value = "activeTariff", key = "#apartmentId", unless = "#result == null")
    @Transactional(readOnly = true)
    public TariffPlanResponse getActiveTariffForApartment(Long apartmentId) {
        logger.info("Cache MISS — loading active tariff from DB for apartmentId={}", apartmentId);
        return tariffRepo.findFirstByApartmentIdAndIsActiveTrueOrderByEffectiveFromDesc(apartmentId)
                .map(this::toTariffResponse)
                .orElse(null);
    }

    public String triggerRemoteAlertScan() {
        try {
            restClient.post()
                    .uri("http://alert-service/api/v1/internal/alerts/trigger")
                    .retrieve()
                    .toBodilessEntity();
            return "Anomaly detection scan completed successfully.";
        } catch (Exception ex) {
            logger.warn("Could not reach alert-service to trigger anomaly scan: {}", ex.getMessage());
            throw new ApiException("Alert service is currently unavailable. Start alert-service and try again.", HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    @Transactional(readOnly = true)
    public List<InvoiceResponse> getInvoicesByHouseholdId(Long householdId) {
        HouseholdSummaryDto household = fetchHouseholdById(householdId);
        String flatNumber = household != null ? household.getFlatNumber() : "N/A";
        return invoiceRepo.findByHouseholdIdOrderByIssueDateDesc(householdId).stream()
                .map(inv -> toInvoiceResponse(inv, flatNumber))
                .collect(Collectors.toList());
    }

    // ==================== Inter-Service REST Helpers ====================

    private void verifyApartmentExists(Long apartmentId) {
        try {
            ApiResponse<ApartmentDto> response = restClient.get()
                    .uri("http://infrastructure-service/api/v1/internal/apartments/{id}", apartmentId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            if (response == null || response.getData() == null) {
                throw new ResourceNotFoundException("Apartment", "id", apartmentId);
            }
        } catch (ResourceNotFoundException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ResourceNotFoundException("Apartment", "id", apartmentId);
        }
    }

    private List<HouseholdSummaryDto> fetchHouseholdsByApartment(Long apartmentId) {
        try {
            ApiResponse<List<HouseholdSummaryDto>> response = restClient.get()
                    .uri("http://infrastructure-service/api/v1/internal/households/by-apartment/{apartmentId}", apartmentId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return (response != null && response.getData() != null) ? response.getData() : Collections.emptyList();
        } catch (Exception ex) {
            logger.warn("Could not fetch households for apartment {}: {}", apartmentId, ex.getMessage());
            return Collections.emptyList();
        }
    }

    private HouseholdSummaryDto fetchHouseholdByResidentId(Long residentId) {
        try {
            ApiResponse<HouseholdSummaryDto> response = restClient.get()
                    .uri("http://infrastructure-service/api/v1/internal/households/by-resident/{residentId}", residentId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return response != null ? response.getData() : null;
        } catch (Exception ex) {
            logger.debug("No household found for residentId={}: {}", residentId, ex.getMessage());
            return null;
        }
    }

    private HouseholdSummaryDto fetchHouseholdById(Long householdId) {
        try {
            ApiResponse<HouseholdSummaryDto> response = restClient.get()
                    .uri("http://infrastructure-service/api/v1/internal/households/{householdId}", householdId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return response != null ? response.getData() : null;
        } catch (Exception ex) {
            logger.warn("Could not fetch household {}: {}", householdId, ex.getMessage());
            return null;
        }
    }

    private UserDto fetchUserByEmail(String email) {
        try {
            ApiResponse<UserDto> response = restClient.get()
                    .uri("http://user-service/api/v1/internal/users/by-email?email={email}", email)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return response != null ? response.getData() : null;
        } catch (Exception ex) {
            logger.warn("Could not fetch user {} from user-service: {}", email, ex.getMessage());
            return null;
        }
    }

    private UserDto fetchUserById(Long userId) {
        try {
            ApiResponse<UserDto> response = restClient.get()
                    .uri("http://user-service/api/v1/internal/users/{id}", userId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return response != null ? response.getData() : null;
        } catch (Exception ex) {
            logger.warn("Could not fetch user {} from user-service: {}", userId, ex.getMessage());
            return null;
        }
    }

    private List<UserDto> fetchAllActiveResidents() {
        try {
            ApiResponse<List<UserDto>> response = restClient.get()
                    .uri("http://user-service/api/v1/internal/users/residents")
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return (response != null && response.getData() != null) ? response.getData() : Collections.emptyList();
        } catch (Exception ex) {
            logger.warn("Could not fetch residents from user-service: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }

    private String buildResidentDisplay(Long residentId, Map<Long, UserDto> residentMap) {
        if (residentId == null) return "Unassigned (Vacant Flat)";
        UserDto user = residentMap.get(residentId);
        if (user == null) return "Resident #" + residentId;
        return (user.getFirstName() + " " + user.getLastName()).trim() + " (" + user.getEmail() + ")";
    }

    private TariffPlanResponse toTariffResponse(TariffPlan plan) {
        return TariffPlanResponse.builder()
                .id(plan.getId())
                .apartmentId(plan.getApartmentId())
                .planName(plan.getPlanName())
                .baseRatePerKl(plan.getBaseRatePerKl())
                .tier1ThresholdKl(plan.getTier1ThresholdKl())
                .tier2RatePerKl(plan.getTier2RatePerKl())
                .tier2ThresholdKl(plan.getTier2ThresholdKl())
                .tier3RatePerKl(plan.getTier3RatePerKl())
                .effectiveFrom(plan.getEffectiveFrom())
                .isActive(plan.getIsActive())
                .build();
    }

    private BillingCycleResponse toCycleResponse(BillingCycle cycle) {
        return BillingCycleResponse.builder()
                .id(cycle.getId())
                .apartmentId(cycle.getApartmentId())
                .cycleName(cycle.getCycleName())
                .startDate(cycle.getStartDate())
                .endDate(cycle.getEndDate())
                .status(cycle.getStatus())
                .build();
    }

    private InvoiceResponse toInvoiceResponse(Invoice inv, String flatNumber) {
        return InvoiceResponse.builder()
                .id(inv.getId())
                .invoiceNumber(inv.getInvoiceNumber())
                .flatNumber(flatNumber)
                .cycleName(inv.getBillingCycle().getCycleName())
                .issueDate(inv.getIssueDate())
                .dueDate(inv.getDueDate())
                .consumptionKl(inv.getConsumptionKl())
                .meteredCharge(inv.getMeteredCharge())
                .sharedAreaCharge(inv.getSharedAreaCharge())
                .totalAmount(inv.getTotalAmount())
                .status(inv.getStatus())
                .build();
    }
}