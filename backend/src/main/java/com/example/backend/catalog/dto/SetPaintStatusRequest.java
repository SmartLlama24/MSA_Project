package com.example.backend.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record SetPaintStatusRequest(
        @NotBlank @Pattern(regexp = "(?i)^(OWNED|WANTED)$") String status) {
}
