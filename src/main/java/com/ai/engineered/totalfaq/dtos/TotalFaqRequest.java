package com.ai.engineered.totalfaq.dtos;

import jakarta.validation.constraints.NotBlank;

public record TotalFaqRequest(@NotBlank String prompt) {
}
