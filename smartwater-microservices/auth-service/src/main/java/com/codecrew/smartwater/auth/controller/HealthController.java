package com.codecrew.smartwater.auth.controller;

import com.codecrew.smartwater.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/health")
@Tag(name = "Health", description = "Service and database health checks")
public class HealthController {

    private final DataSource dataSource;

    public HealthController(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @GetMapping
    @Operation(summary = "Auth Service & DB health check")
    public ResponseEntity<ApiResponse<Object>> getHealth() {
        Map<String, Object> health = new HashMap<>();
        health.put("service", "auth-service");
        health.put("team", "Code_Crew");
        health.put("timestamp", Instant.now());

        Map<String, Object> dbHealth = new HashMap<>();
        boolean dbConnected = false;
        try (Connection connection = dataSource.getConnection()) {
            if (connection.isValid(2)) {
                dbConnected = true;
                DatabaseMetaData metaData = connection.getMetaData();
                dbHealth.put("status", "CONNECTED");
                dbHealth.put("databaseProduct", metaData.getDatabaseProductName());
            } else {
                dbHealth.put("status", "DISCONNECTED");
            }
        } catch (Exception ex) {
            dbHealth.put("status", "DISCONNECTED");
        }

        health.put("status", dbConnected ? "UP" : "DEGRADED");
        health.put("database", dbHealth);
        return ResponseEntity.ok(ApiResponse.success("Health check completed", health));
    }
}