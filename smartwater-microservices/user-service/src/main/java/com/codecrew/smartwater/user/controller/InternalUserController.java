package com.codecrew.smartwater.user.controller;

import com.codecrew.smartwater.common.ApiResponse;
import com.codecrew.smartwater.common.dto.UserDto;
import com.codecrew.smartwater.user.service.UserService;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Hidden
@RestController
@RequestMapping("/api/v1/internal/users")
public class InternalUserController {

    private final UserService userService;

    public InternalUserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<UserDto>> getUserById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(userService.getUserDtoById(id)));
    }

    @GetMapping("/by-email")
    public ResponseEntity<ApiResponse<UserDto>> getUserByEmail(@RequestParam String email) {
        return ResponseEntity.ok(ApiResponse.success(userService.getUserDtoByEmail(email)));
    }

    @GetMapping("/residents")
    public ResponseEntity<ApiResponse<List<UserDto>>> getAllActiveResidents() {
        return ResponseEntity.ok(ApiResponse.success(userService.getAllActiveResidents()));
    }
}