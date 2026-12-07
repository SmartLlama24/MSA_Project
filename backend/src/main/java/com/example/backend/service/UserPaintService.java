package com.example.backend.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.backend.catalog.dto.PaintResponse;
import com.example.backend.catalog.dto.UserPaintResponse;
import com.example.backend.entity.Paint;
import com.example.backend.entity.UserPaint;
import com.example.backend.entity.UserPaintId;
import com.example.backend.repository.PaintRepository;
import com.example.backend.repository.UserPaintRepository;

@Service
public class UserPaintService {

    private final PaintRepository paintRepository;
    private final UserPaintRepository userPaintRepository;
    private final Clock clock;

    public UserPaintService(
            PaintRepository paintRepository,
            UserPaintRepository userPaintRepository,
            Clock clock) {
        this.paintRepository = paintRepository;
        this.userPaintRepository = userPaintRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<UserPaintResponse> getCollection(UUID userId, String statusFilter) {
        List<UserPaint> records;
        if (statusFilter == null) {
            records = userPaintRepository.findAllByUserIdOrderByUpdatedAtDesc(userId);
        } else {
            records = userPaintRepository.findAllByUserIdAndStatusOrderByUpdatedAtDesc(
                    userId,
                    databaseStatus(statusFilter));
        }
        return records.stream().map(this::toResponse).toList();
    }

    @Transactional
    public UserPaintResponse setStatus(UUID userId, UUID paintId, String requestedStatus) {
        String normalizedStatus = normalizeMutableStatus(requestedStatus);
        Paint paint = paintRepository.findById(paintId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paint not found"));

        Instant now = clock.instant();
        UserPaint userPaint = userPaintRepository
                .findById(new UserPaintId(userId, paintId))
                .orElseGet(() -> new UserPaint(userId, paint, normalizedStatus, now));
        if (userPaint.getCreatedAt() != null) {
            userPaint.updateStatus(normalizedStatus, now);
        }
        return toResponse(userPaintRepository.save(userPaint));
    }

    @Transactional
    public void remove(UUID userId, UUID paintId) {
        userPaintRepository.findById(new UserPaintId(userId, paintId))
                .ifPresent(userPaintRepository::delete);
    }

    private UserPaintResponse toResponse(UserPaint userPaint) {
        return new UserPaintResponse(
                userPaint.getPaintId(),
                responseStatus(userPaint.getStatus()),
                userPaint.getCreatedAt(),
                userPaint.getUpdatedAt(),
                PaintResponse.from(userPaint.getPaint()));
    }

    private String databaseStatus(String requestedStatus) {
        return switch (requestedStatus.trim().toUpperCase(Locale.ROOT)) {
            case "OWNED" -> "owned";
            case "WANTED" -> "wanted";
            case "UNOWNED", "MISSING" -> "missing";
            default -> throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Status must be OWNED, WANTED, or UNOWNED.");
        };
    }

    private String normalizeMutableStatus(String requestedStatus) {
        return switch (requestedStatus.trim().toLowerCase(Locale.ROOT)) {
            case "owned" -> "owned";
            case "wanted" -> "wanted";
            default -> throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Status must be OWNED or WANTED.");
        };
    }

    private String responseStatus(String databaseStatus) {
        return switch (databaseStatus.toLowerCase(Locale.ROOT)) {
            case "owned" -> "OWNED";
            case "wanted" -> "WANTED";
            default -> "UNOWNED";
        };
    }
}
