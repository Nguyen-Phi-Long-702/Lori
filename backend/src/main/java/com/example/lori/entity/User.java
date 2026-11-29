package com.example.lori.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * Anh xa bang users (V1__init_schema.sql).
 * Field "premium" <-> cot is_premium; getter do Lombok sinh ra la isPremium().
 */
@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "email", nullable = false, length = 255)
    private String email;

    @Column(name = "password_hash", length = 255)
    private String passwordHash;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @Column(name = "google_id", length = 255)
    private String googleId;

    @Column(name = "is_premium", nullable = false)
    private boolean premium;

    @Column(name = "premium_expires_at")
    private Instant premiumExpiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    /**
     * Premium con hieu luc tai thoi diem now: is_premium = true VA (premium_expires_at rong = vinh vien, hoac sau now).
     * Dinh nghia duy nhat cho PremiumAspect, SubscriptionService va GET /api/users/me.
     */
    public boolean isPremiumActive(Instant now) {
        return premium && (premiumExpiresAt == null || premiumExpiresAt.isAfter(now));
    }
}