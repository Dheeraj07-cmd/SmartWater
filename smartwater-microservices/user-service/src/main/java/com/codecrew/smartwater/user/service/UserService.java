package com.codecrew.smartwater.user.service;

import com.codecrew.smartwater.common.ApiResponse;
import com.codecrew.smartwater.common.dto.UserDto;
import com.codecrew.smartwater.common.enums.Role;
import com.codecrew.smartwater.common.exception.ApiException;
import com.codecrew.smartwater.common.exception.ResourceNotFoundException;
import com.codecrew.smartwater.user.dto.request.ChangePasswordRequest;
import com.codecrew.smartwater.user.dto.response.HouseholdSummaryDto;
import com.codecrew.smartwater.user.dto.response.UserProfileResponse;
import com.codecrew.smartwater.user.model.User;
import com.codecrew.smartwater.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class UserService {

    private static final Logger logger = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final CloudinaryService cloudinaryService;
    private final PasswordEncoder passwordEncoder;
    private final RestClient restClient;

    public UserService(UserRepository userRepository,
                       CloudinaryService cloudinaryService,
                       PasswordEncoder passwordEncoder,
                       RestClient.Builder loadBalancedRestClientBuilder) {
        this.userRepository = userRepository;
        this.cloudinaryService = cloudinaryService;
        this.passwordEncoder = passwordEncoder;
        this.restClient = loadBalancedRestClientBuilder.build();
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getUserProfile(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));

        HouseholdSummaryDto household = fetchHouseholdSummaryGracefully(user.getId());

        return UserProfileResponse.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .role(user.getRole().name())
                .phoneNumber(user.getPhoneNumber())
                .profilePhotoUrl(user.getProfilePhotoUrl())
                .apartmentName(household != null ? household.getApartmentName() : null)
                .flatNumber(household != null ? household.getFlatNumber() : null)
                .areaSqFt(household != null ? household.getAreaSqFt() : null)
                .meterNumber(household != null ? household.getMeterNumber() : null)
                .meterStatus(household != null ? household.getMeterStatus() : null)
                .build();
    }

    @Transactional
    public UserProfileResponse updateUserProfile(String email, String phoneNumber, MultipartFile profilePhoto) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));

        if (phoneNumber != null && !phoneNumber.trim().isEmpty()) {
            user.setPhoneNumber(phoneNumber.trim());
        }

        if (profilePhoto != null && !profilePhoto.isEmpty()) {
            String photoUrl = cloudinaryService.uploadProfilePhoto(profilePhoto);
            user.setProfilePhotoUrl(photoUrl);
        }

        userRepository.save(user);
        return getUserProfile(email);
    }

    @Transactional
    public void changePassword(String email, ChangePasswordRequest request) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));

        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new ApiException("Incorrect old password", HttpStatus.BAD_REQUEST);
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
    }

    @Transactional
    public void deleteAccount(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));

        // Soft-deactivate so billing/usage audit history remains intact and login is blocked
        user.setActive(false);
        userRepository.save(user);
    }

    // ==================== Internal Service-to-Service Methods ====================

    @Transactional(readOnly = true)
    public UserDto getUserDtoById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));
        return toUserDto(user);
    }

    @Transactional(readOnly = true)
    public UserDto getUserDtoByEmail(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
        return toUserDto(user);
    }

    @Transactional(readOnly = true)
    public List<UserDto> getAllActiveResidents() {
        return userRepository.findByRoleAndActiveTrue(Role.ROLE_RESIDENT).stream()
                .map(this::toUserDto)
                .collect(Collectors.toList());
    }

    private UserDto toUserDto(User user) {
        return UserDto.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .role(user.getRole())
                .phoneNumber(user.getPhoneNumber())
                .profilePhotoUrl(user.getProfilePhotoUrl())
                .active(user.isActive())
                .build();
    }


    private HouseholdSummaryDto fetchHouseholdSummaryGracefully(Long residentId) {
        try {
            ApiResponse<HouseholdSummaryDto> response = restClient.get()
                    .uri("http://infrastructure-service/api/v1/internal/households/by-resident/{residentId}", residentId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return response != null ? response.getData() : null;
        } catch (Exception ex) {
            logger.debug("Could not fetch household summary for residentId={}: {}", residentId, ex.getMessage());
            return null;
        }
    }
}