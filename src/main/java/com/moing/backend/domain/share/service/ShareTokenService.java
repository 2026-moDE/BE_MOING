package com.moing.backend.domain.share.service;

import com.moing.backend.domain.user.entity.User;
import com.moing.backend.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;

/**
 * 공유 토큰 발급.
 *
 * <p>토큰은 추측 불가능해야 한다. 공유 페이지가 비로그인으로 열리므로, 값이 예측되면
 * 회원 전체의 닉네임·프로필 사진을 긁어갈 수 있다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShareTokenService {

    /** 8바이트 → base64url 11자. 컬럼(16자)에 들어가고 2^64 공간이라 대입으로 못 찾는다 */
    private static final int TOKEN_BYTES = 8;

    /** 충돌은 사실상 없지만, 한 번 겹친 것 때문에 가입이 실패해선 안 되므로 다시 뽑는다 */
    private static final int MAX_ATTEMPTS = 5;

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();

    private final UserRepository userRepository;

    /** 토큰이 없으면 발급하고, 있으면 그대로 돌려준다 */
    public String ensureIssued(User user) {
        if (user.getShareToken() == null) {
            user.assignShareToken(generateUnique());
        }
        return user.getShareToken();
    }

    /**
     * 토큰을 새로 뽑는다.
     *
     * <p>옛 토큰으로 공유된 링크는 이 시점부터 404가 된다. 탈퇴 후 재가입(계정 복구)이
     * 현재 유일한 호출처이고, 사용자가 직접 링크를 끊는 API도 이 메서드를 쓰면 된다.
     */
    public String rotate(User user) {
        user.assignShareToken(generateUnique());
        return user.getShareToken();
    }

    /**
     * 토큰이 없는 유저에게 한 묶음씩 발급한다 (기존 행 백필).
     *
     * @return 이번에 발급한 수. {@code limit}보다 적으면 남은 대상이 없다는 뜻이다
     */
    @Transactional
    public int issueMissingBatch(int limit) {
        List<User> targets = userRepository.findByShareTokenIsNull(PageRequest.of(0, limit));
        for (User user : targets) {
            user.assignShareToken(generateUnique());
        }
        return targets.size();
    }

    private String generateUnique() {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            String candidate = randomToken();
            if (userRepository.countByShareTokenIncludeDeleted(candidate) == 0) {
                return candidate;
            }
            log.warn("공유 토큰이 중복되어 다시 발급한다 (시도 {}회)", attempt + 1);
        }
        throw new IllegalStateException("공유 토큰 발급에 실패했습니다");
    }

    private static String randomToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return ENCODER.encodeToString(bytes);
    }
}
