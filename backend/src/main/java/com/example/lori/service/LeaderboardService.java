package com.example.lori.service;

import com.example.lori.dto.LeaderboardEntryResponse;
import com.example.lori.dto.LeaderboardMeResponse;
import com.example.lori.entity.User;
import com.example.lori.exception.ApiException;
import com.example.lori.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.core.DefaultTypedTuple;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.HashSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Bang xep hang (Redis Sorted Set tren Upstash): ghi diem, doc top N, doc vi tri cua 1 user.
 * Chi nhan/tra du lieu, khong biet gi ve HTTP. Du lieu EXP goc nam o PostgreSQL (users.total_exp);
 * Redis chi giu ban sap xep san de xep hang nhanh.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LeaderboardService {

    /** So dong toi da moi lan lay (chong keo ca bang ve trong 1 request). */
    static final int MAX_PAGE_SIZE = 50;

    private final StringRedisTemplate redisTemplate;
    private final UserRepository userRepository;

    // ===== Ghi diem =====

    /**
     * Cong amount EXP vao ca 3 bang (global, weekly, monthly) cho user. ExpService goi ham nay SAU khi transaction DB commit.
     * Redis loi thi chi ghi log, khong nem loi: EXP da luu o DB roi, khong de su co Redis lam hong request cua user.
     */
    public void updateScore(UUID userId, int amount) {
        if (amount <= 0) {
            return;
        }
        String member = userId.toString();
        try {
            for (LeaderboardPeriod period : LeaderboardPeriod.values()) {
                redisTemplate.opsForZSet().incrementScore(period.getRedisKey(), member, amount);
            }
        } catch (RuntimeException e) {
            log.warn("Khong cap nhat duoc bang xep hang cho userId={}: {}", userId, e.toString());
        }
    }

    // ===== Doc bang =====

    /**
     * Lay mot trang cua bang xep hang, diem cao nhat truoc. page bat dau tu 0; moi trang size dong (1..50).
     * Hang cua dong dau trang = page * size + 1. User khong con trong DB bi bo qua.
     */
    public List<LeaderboardEntryResponse> getTopN(LeaderboardPeriod period, int page, int size) {
        if (page < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "page must be 0 or greater");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "size must be between 1 and " + MAX_PAGE_SIZE);
        }

        long start = (long) page * size;
        List<LeaderboardEntryResponse> entries = new ArrayList<>();
        long position = start;
        long rank = 0;
        long previousScore = 0;
        while (entries.size() < size) {
            Set<ZSetOperations.TypedTuple<String>> tuples =
                    redisTemplate.opsForZSet().reverseRangeWithScores(period.getRedisKey(), position, start + size - 1);
            if (tuples == null || tuples.isEmpty()) {
                break;
            }

            List<UUID> userIds = tuples.stream().map(tuple -> UUID.fromString(tuple.getValue())).toList();
            Map<UUID, User> users = userRepository.findAllById(userIds).stream()
                    .collect(Collectors.toMap(User::getId, Function.identity()));

            int requested = size - entries.size();
            List<String> missing = new ArrayList<>();
            for (ZSetOperations.TypedTuple<String> tuple : tuples) {
                User user = users.get(UUID.fromString(tuple.getValue()));
                if (user == null) {
                    missing.add(tuple.getValue());
                    continue;
                }
                position++;
                long score = tuple.getScore() == null ? 0L : Math.round(tuple.getScore());
                // Chỉ đầu trang có thể tiếp tục nhóm đồng điểm của trang trước.
                if (position == start + 1 && start > 0) {
                    rank = rankForScore(period, score);
                } else if (position == 1 || score != previousScore) {
                    rank = position;
                }
                previousScore = score;
                entries.add(new LeaderboardEntryResponse(user.getId(), (int) rank, user.getDisplayName(), user.getAvatarUrl(), score));
            }
            if (missing.isEmpty()) {
                break;
            }
            redisTemplate.opsForZSet().remove(period.getRedisKey(), missing.toArray());
            if (tuples.size() < requested) {
                break;
            }
        }
        return entries;
    }

    /** Hang (bat dau tu 1) va diem cua user trong bang; chua co diem thi rank = null, score = 0. */
    public LeaderboardMeResponse getUserRank(LeaderboardPeriod period, UUID userId) {
        String member = userId.toString();
        Long rank = redisTemplate.opsForZSet().reverseRank(period.getRedisKey(), member);
        if (rank == null) {
            return new LeaderboardMeResponse(null, 0L, null);
        }
        Double score = redisTemplate.opsForZSet().score(period.getRedisKey(), member);
        int position = rank.intValue() + 1;
        int sharedRank = score == null ? position : rankForScore(period, Math.round(score));
        return new LeaderboardMeResponse(sharedRank, score == null ? 0L : Math.round(score), position);
    }

    // EXP hiển thị làm tròn. Hạng bằng 1 cộng số người có EXP hiển thị cao hơn.
    private int rankForScore(LeaderboardPeriod period, long score) {
        Long higher = redisTemplate.opsForZSet().count(period.getRedisKey(), score + 0.5, Double.POSITIVE_INFINITY);
        return Math.toIntExact(higher + 1);
    }

    // ===== Nap lai bang toan thoi gian tu DB =====

    /**
     * Moi lan Backend khoi dong: nap lai leaderboard:global tu users.total_exp (ZADD dat diem tuyet doi, chay lai bao nhieu
     * lan cung ra cung ket qua). Can vi user co EXP tu truoc khi co bang xep hang, hoac Redis mat du lieu, se khong co mat
     * trong bang. Bang tuan/thang khong nap lai duoc vi DB khong luu lich su EXP theo ngay.
     * Loi (vd Redis tam thoi khong toi duoc) chi ghi log, khong lam Backend khoi dong that bai.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void seedGlobalFromDatabase() {
        try {
            Set<ZSetOperations.TypedTuple<String>> tuples = new HashSet<>();
            for (Object[] row : userRepository.findAllWithExp()) {
                tuples.add(new DefaultTypedTuple<>(String.valueOf(row[0]), ((Number) row[1]).doubleValue()));
            }
            String key = LeaderboardPeriod.GLOBAL.getRedisKey();
            if (tuples.isEmpty()) {
                redisTemplate.delete(key);
            } else {
                String staging = key + ":seed:" + UUID.randomUUID();
                redisTemplate.opsForZSet().add(staging, tuples);
                redisTemplate.rename(staging, key);
            }
            log.info("Nap leaderboard:global tu DB: {} user", tuples.size());
        } catch (RuntimeException e) {
            log.warn("Khong nap duoc leaderboard:global tu DB luc khoi dong: {}", e.toString());
        }
    }

    // ===== Reset bang tuan/thang =====

    /** Xoa bang tuan (LeaderboardResetScheduler goi vao 00:00 thu Hai). */
    public void resetWeekly() {
        reset(LeaderboardPeriod.WEEKLY);
    }

    /** Xoa bang thang (LeaderboardResetScheduler goi vao 00:00 ngay 1). */
    public void resetMonthly() {
        reset(LeaderboardPeriod.MONTHLY);
    }

    private void reset(LeaderboardPeriod period) {
        redisTemplate.delete(period.getRedisKey());
        log.info("Da reset {}", period.getRedisKey());
    }
}