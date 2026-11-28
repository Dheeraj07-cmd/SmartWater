package com.codecrew.smartwater.meterdata.service;

import com.codecrew.smartwater.common.enums.ReadingSource;
import com.codecrew.smartwater.common.exception.ApiException;
import com.codecrew.smartwater.common.exception.ResourceNotFoundException;
import com.codecrew.smartwater.meterdata.dto.internal.WaterMeterDto;
import com.codecrew.smartwater.meterdata.repository.WaterUsageLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class VirtualMeterSimulatorService {

    private static final Logger logger = LoggerFactory.getLogger(VirtualMeterSimulatorService.class);

    private final WaterUsageLogRepository logRepository;
    private final WaterUsageService waterUsageService;

    @Value("${application.simulator.min-daily-liters:150.0}")
    private double minDailyLiters;

    @Value("${application.simulator.max-daily-liters:950.0}")
    private double maxDailyLiters;

    public VirtualMeterSimulatorService(WaterUsageLogRepository logRepository,
                                        WaterUsageService waterUsageService) {
        this.logRepository = logRepository;
        this.waterUsageService = waterUsageService;
    }

    /**
     * Runs daily at 1:00 AM server time or when triggered manually from the Admin UI.
     */
    @Scheduled(cron = "0 0 1 * * ?")
    @Transactional
    public void triggerDailySimulation() {
        LocalDate yesterday = LocalDate.now().minusDays(1);
        LocalDate today = LocalDate.now();
        List<WaterMeterDto> virtualMeters = waterUsageService.fetchActiveVirtualMeters();

        int count = 0;
        for (WaterMeterDto meter : virtualMeters) {
            boolean meterUpdated = false;

            if (!logRepository.existsByMeterIdAndReadingDate(meter.getId(), yesterday)) {
                waterUsageService.processAndSaveReading(
                        meter, yesterday, generateRandomConsumption(), ReadingSource.SIMULATED, true, false);
                count++;
                meterUpdated = true;
            }

            if (!logRepository.existsByMeterIdAndReadingDate(meter.getId(), today)) {
                waterUsageService.processAndSaveReading(
                        meter, today, generateRandomConsumption(), ReadingSource.SIMULATED, true, false);
                count++;
                meterUpdated = true;
            }

            if (meterUpdated && meter.getLastReadingDate() != null) {
                waterUsageService.syncMeterLastReading(
                        meter.getId(), meter.getLastReadingValue(), meter.getLastReadingDate());
            }
        }

        logger.info("Automated Simulation Complete. Generated {} new readings across {} active virtual meters.",
                count, virtualMeters.size());
    }

    @Transactional
    public String generateHistoricalData(Long meterId, LocalDate startDate, LocalDate endDate) {
        if (startDate.isAfter(endDate)) {
            throw new ApiException("Start date cannot be after end date.", HttpStatus.BAD_REQUEST);
        }

        WaterMeterDto meter = waterUsageService.fetchMeterById(meterId);
        if (meter == null) {
            throw new ResourceNotFoundException("WaterMeter", "id", meterId);
        }

        if (!Boolean.TRUE.equals(meter.getIsVirtual())) {
            return "Skipped. Meter is not a virtual meter.";
        }

        int generatedCount = 0;
        LocalDate currentDate = startDate;

        while (!currentDate.isAfter(endDate)) {
            if (!logRepository.existsByMeterIdAndReadingDate(meter.getId(), currentDate)) {
                BigDecimal consumption = generateRandomConsumption();
                waterUsageService.processAndSaveReading(
                        meter, currentDate, consumption, ReadingSource.SIMULATED, true, false);
                generatedCount++;
            }
            currentDate = currentDate.plusDays(1);
        }

        if (generatedCount > 0 && meter.getLastReadingDate() != null) {
            waterUsageService.syncMeterLastReading(
                    meter.getId(), meter.getLastReadingValue(), meter.getLastReadingDate());
        }

        return "Successfully generated " + generatedCount + " historical readings for meter " + meter.getMeterNumber();
    }

    private BigDecimal generateRandomConsumption() {
        double randomValue = ThreadLocalRandom.current().nextDouble(minDailyLiters, maxDailyLiters);
        double kiloliters = randomValue / 1000.0;
        return BigDecimal.valueOf(kiloliters).setScale(3, RoundingMode.HALF_UP);
    }
}