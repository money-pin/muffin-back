package com.muffin.admin.auth.presentation.dto;

public record AdminTokenResponse(Long adminId, String name, String accessToken, String refreshToken) {}
