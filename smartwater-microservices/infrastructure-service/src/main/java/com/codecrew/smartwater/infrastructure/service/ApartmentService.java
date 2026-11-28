package com.codecrew.smartwater.infrastructure.service;

import com.codecrew.smartwater.common.exception.ApiException;
import com.codecrew.smartwater.common.exception.ResourceNotFoundException;
import com.codecrew.smartwater.infrastructure.dto.request.ApartmentRequest;
import com.codecrew.smartwater.infrastructure.dto.response.ApartmentResponse;
import com.codecrew.smartwater.infrastructure.model.Apartment;
import com.codecrew.smartwater.infrastructure.repository.ApartmentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class ApartmentService {

    private final ApartmentRepository apartmentRepository;

    public ApartmentService(ApartmentRepository apartmentRepository) {
        this.apartmentRepository = apartmentRepository;
    }

    @Transactional
    public ApartmentResponse createApartment(ApartmentRequest request) {
        if (apartmentRepository.existsByName(request.getName())) {
            throw new ApiException("Apartment with this name already exists", HttpStatus.BAD_REQUEST);
        }

        Apartment apartment = Apartment.builder()
                .name(request.getName())
                .address(request.getAddress())
                .totalFlats(request.getTotalFlats())
                .commonAreaSqFt(request.getCommonAreaSqFt())
                .build();

        return mapToResponse(apartmentRepository.save(apartment));
    }

    @Transactional(readOnly = true)
    public List<ApartmentResponse> getAllApartments() {
        return apartmentRepository.findAll().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ApartmentResponse getApartmentById(Long id) {
        Apartment apartment = apartmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Apartment", "id", id));
        return mapToResponse(apartment);
    }

    private ApartmentResponse mapToResponse(Apartment apartment) {
        return ApartmentResponse.builder()
                .id(apartment.getId())
                .name(apartment.getName())
                .address(apartment.getAddress())
                .totalFlats(apartment.getTotalFlats())
                .commonAreaSqFt(apartment.getCommonAreaSqFt())
                .build();
    }
}