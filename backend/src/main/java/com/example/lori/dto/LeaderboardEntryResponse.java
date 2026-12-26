package com.example.lori.dto;

import java.util.UUID;

/**
 * Mot dong trong bang xep hang. rank bat dau tu 1; score la EXP (tong EXP voi bang global,
 * EXP kiem duoc trong tuan/thang voi bang weekly/monthly).
 */
public record LeaderboardEntryResponse(
        UUID userId,
        int rank,
        String displayName,
        String avatarUrl,
        long score) {
}