package com.example.backend.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.backend.catalog.dto.SetPaintStatusRequest;
import com.example.backend.catalog.dto.UserPaintResponse;
import com.example.backend.service.UserPaintService;

@RestController
@RequestMapping("/api/user/paints")
public class UserPaintController {

    private final UserPaintService userPaintService;

    public UserPaintController(UserPaintService userPaintService) {
        this.userPaintService = userPaintService;
    }

    @GetMapping
    public List<UserPaintResponse> getCollection(
            JwtAuthenticationToken authentication,
            @RequestParam(required = false) String status) {
        return userPaintService.getCollection(currentUserId(authentication), status);
    }

    @PutMapping("/{paintId}")
    public UserPaintResponse setStatus(
            JwtAuthenticationToken authentication,
            @PathVariable UUID paintId,
            @Valid @RequestBody SetPaintStatusRequest request) {
        return userPaintService.setStatus(currentUserId(authentication), paintId, request.status());
    }

    @DeleteMapping("/{paintId}")
    public ResponseEntity<Void> remove(
            JwtAuthenticationToken authentication,
            @PathVariable UUID paintId) {
        userPaintService.remove(currentUserId(authentication), paintId);
        return ResponseEntity.noContent().build();
    }

    private UUID currentUserId(JwtAuthenticationToken authentication) {
        return UUID.fromString(authentication.getToken().getSubject());
    }
}
