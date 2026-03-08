package com.ai.engineered.totalfaq.dtos;

import jakarta.validation.constraints.NotBlank;

public record GroundingRequest(@NotBlank String prompt) {
}
