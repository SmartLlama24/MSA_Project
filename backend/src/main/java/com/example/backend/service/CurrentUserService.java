package com.example.backend.service;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.example.backend.auth.dto.AuthUserResponse;
import com.example.backend.entity.AppUser;
import com.example.backend.repository.AppUserRepository;

@Service
public class CurrentUserService {

    private final AppUserRepository appUserRepository;

    public CurrentUserService(AppUserRepository appUserRepository) {
        this.appUserRepository = appUserRepository;
    }

    public AuthUserResponse getCurrentUser(UUID userId) {
        AppUser appUser = appUserRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        return new AuthUserResponse(appUser.getId(), appUser.getEmail(), appUser.getCreatedAt());
    }
}
