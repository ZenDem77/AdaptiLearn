package com.csit321g4.zenzone.adaptilearn.dto;

import jakarta.validation.constraints.NotNull;

public record RememberedLoginRequest(@NotNull Long userId) {
}
