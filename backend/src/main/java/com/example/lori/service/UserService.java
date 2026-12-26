package com.example.lori.service;

import com.example.lori.dto.ChangePasswordRequest;
import com.example.lori.dto.UpdateProfileRequest;
import com.example.lori.dto.UserResponse;
import com.example.lori.dto.UserStatsResponse;
import com.example.lori.entity.User;
import com.example.lori.entity.UserProgress;
import com.example.lori.exception.ApiException;
import com.example.lori.repository.RefreshTokenRepository;
import com.example.lori.repository.UserProgressRepository;
import com.example.lori.repository.UserRepository;
import com.example.lori.repository.SubscriptionRepository;
import com.example.lori.util.InputSanitizerUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/** Nghiep vu ho so nguoi dung hien tai (/api/users/me). */
@Service
@RequiredArgsConstructor
public class UserService {

    // Gia tri item_type / status do app Android ghi vao user_progress_local (UserProgressLocal)
    private static final String STATUS_COMPLETED = "completed";
    private static final String TYPE_GRAMMAR_LESSON = "grammar_lesson";
    private static final String TYPE_VOCAB_QUIZ = "vocab_quiz_topic";
    private static final String TYPE_GRAMMAR_QUIZ = "grammar_quiz_lesson";

    private final SubscriptionRepository subscriptionRepository;
    private final UserRepository userRepository;
    private final UserProgressRepository userProgressRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final ExpService expService;
    private final StreakService streakService;

    @Transactional(readOnly = true)
    public UserResponse getMe(UUID userId) {
        return toResponse(findUser(userId));
    }

    @Transactional
    public UserResponse updateMe(UUID userId, UpdateProfileRequest request) {
        User user = findUser(userId);
        String displayName = InputSanitizerUtil.sanitize(request.displayName());
        if (displayName.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Display name is invalid");
        }
        user.setDisplayName(displayName);
        return toResponse(user);
    }

    /**
     * Thong ke tu user_progress: so muc "completed" theo loai + tong dung/sai cua moi dong (moi trang thai),
     * kem tong EXP, cap do va streak.
     */
    @Transactional(readOnly = true)
    public UserStatsResponse getStats(UUID userId) {
        long grammarLessons = 0;
        long vocabQuizTopics = 0;
        long grammarQuizLessons = 0;
        long totalCorrect = 0;
        long totalIncorrect = 0;

        for (UserProgress progress : userProgressRepository.findByUserId(userId)) {
            totalCorrect += progress.getCorrectCount();
            totalIncorrect += progress.getIncorrectCount();
            if (!STATUS_COMPLETED.equals(progress.getStatus())) {
                continue;
            }
            switch (progress.getItemType()) {
                case TYPE_GRAMMAR_LESSON -> grammarLessons++;
                case TYPE_VOCAB_QUIZ -> vocabQuizTopics++;
                case TYPE_GRAMMAR_QUIZ -> grammarQuizLessons++;
                default -> {
                }
            }
        }
        int totalExp = expService.getTotalExp(userId);
        StreakService.Streak streak = streakService.getStreak(userId);
        return new UserStatsResponse(grammarLessons, vocabQuizTopics, grammarQuizLessons, totalCorrect, totalIncorrect,
                totalExp, ExpService.levelOf(totalExp), streak.current(), streak.longest(), streak.recentStudyDates());
    }

    /**
     * Doi mat khau: can mat khau hien tai. Sai mat khau tra 400 (khong phai 401 de app khong nham la token het han).
     * Thanh cong thi thu hoi toan bo refresh token -> moi thiet bi phai dang nhap lai khi het Access Token.
     */
    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest request) {
        User user = findUser(userId);
        if (user.getPasswordHash() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "This account has no password yet, use forgot password to set one");
        }
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        refreshTokenRepository.revokeAllByUserId(userId);
    }

    // Token con han nhung user da bi xoa -> 401 de app di vao luong dang nhap lai
    private User findUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private UserResponse toResponse(User user) {
        Instant now = Instant.now();
        boolean premium = user.isPremiumActive(now);
        String plan = null;
        if (premium) {
            plan = user.getPremiumExpiresAt() == null ? "LIFETIME"
                    : subscriptionRepository.currentPlan(user.getId(), now).orElse(null);
        }
        // premium = con hieu luc ngay luc nay, khop PremiumAspect (cot is_premium chi duoc ha khi job het han chay)
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getAvatarUrl(),
                premium,
                user.getPremiumExpiresAt(),
                user.getCreatedAt(),
                plan);
    }
}