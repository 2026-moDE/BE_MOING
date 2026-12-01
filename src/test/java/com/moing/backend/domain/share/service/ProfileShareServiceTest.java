package com.moing.backend.domain.share.service;

import com.moing.backend.domain.share.dto.SharedProfile;
import com.moing.backend.domain.user.entity.SocialProvider;
import com.moing.backend.domain.user.entity.User;
import com.moing.backend.domain.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.TestPropertySource;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 공유 토큰 발급과 공개 프로필 조회 테스트.
 *
 * <p>공유 페이지는 비로그인으로 열린다. <b>토큰은 추측할 수 없어야</b> 하고(그래야
 * /u/1, /u/2로 회원 전체를 긁지 못한다), <b>탈퇴한 계정의 링크는 열리지 않아야</b> 한다.
 *
 * <p>리뷰·친구 수는 페이지에 쓰지 않으므로 조회하지도 않는다.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:profileshare;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class ProfileShareServiceTest {

    @Autowired private UserRepository userRepository;
    @Autowired private EntityManager em;

    private ShareTokenService shareTokenService;
    private ProfileShareService profileShareService;

    @BeforeEach
    void setUp() {
        shareTokenService = new ShareTokenService(userRepository);
        profileShareService = new ProfileShareService(userRepository);
    }

    @Test
    @DisplayName("발급된 토큰으로 공개 프로필을 찾는다")
    void 토큰으로_찾는다() {
        User user = saveUser("리니");
        String token = shareTokenService.ensureIssued(user);
        flushAndClear();

        SharedProfile profile = profileShareService.findByShareToken(token).orElseThrow();
        assertThat(profile.userId()).isEqualTo(user.getId());
        assertThat(profile.nickname()).isEqualTo("리니");
        assertThat(profile.shareToken()).isEqualTo(token);
    }

    @Test
    @DisplayName("탈퇴한 유저의 링크는 빈 결과다")
    void 탈퇴_유저() {
        User user = saveUser("리니");
        String token = shareTokenService.ensureIssued(user);
        flushAndClear();

        userRepository.delete(userRepository.findById(user.getId()).orElseThrow());
        flushAndClear();

        assertThat(profileShareService.findByShareToken(token)).isEmpty();
    }

    @Test
    @DisplayName("없는 토큰도 빈 결과다 - 탈퇴와 구분되지 않아야 한다")
    void 없는_토큰() {
        assertThat(profileShareService.findByShareToken("doesnotexist")).isEmpty();
        assertThat(profileShareService.findByShareToken("")).isEmpty();
        assertThat(profileShareService.findByShareToken(null)).isEmpty();
    }

    @Test
    @DisplayName("토큰은 URL-safe한 11자이고 매번 다르다")
    void 토큰_형태() {
        Set<String> tokens = new HashSet<>();
        for (int i = 0; i < 50; i++) {
            String token = shareTokenService.ensureIssued(saveUser("user" + i));
            assertThat(token).hasSize(11).matches("[A-Za-z0-9_-]+");
            tokens.add(token);
        }
        assertThat(tokens).hasSize(50);
    }

    @Test
    @DisplayName("이미 토큰이 있으면 그대로 두고, 재발급하면 옛 링크가 끊긴다")
    void 발급과_재발급() {
        User user = saveUser("리니");

        String first = shareTokenService.ensureIssued(user);
        assertThat(shareTokenService.ensureIssued(user)).isEqualTo(first);

        String rotated = shareTokenService.rotate(user);
        flushAndClear();

        assertThat(rotated).isNotEqualTo(first);
        assertThat(profileShareService.findByShareToken(first)).isEmpty();
        assertThat(profileShareService.findByShareToken(rotated)).isPresent();
    }

    @Test
    @DisplayName("백필은 토큰이 없는 유저만 채운다")
    void 백필() {
        User withToken = saveUser("리니");
        shareTokenService.ensureIssued(withToken);
        String kept = withToken.getShareToken();
        saveUser("모잉");
        saveUser("고래");
        flushAndClear();

        assertThat(shareTokenService.issueMissingBatch(100)).isEqualTo(2);
        flushAndClear();

        assertThat(userRepository.findByShareTokenIsNull(
                org.springframework.data.domain.PageRequest.of(0, 10))).isEmpty();
        assertThat(userRepository.findById(withToken.getId()).orElseThrow().getShareToken())
                .isEqualTo(kept);
    }

    @Test
    @DisplayName("중복 검사는 탈퇴 유저까지 본다 - unique 제약이 탈퇴 여부를 가리지 않는다")
    void 중복_검사_범위() {
        User user = saveUser("리니");
        String token = shareTokenService.ensureIssued(user);
        flushAndClear();

        userRepository.delete(userRepository.findById(user.getId()).orElseThrow());
        flushAndClear();

        // 파생 쿼리(@SQLRestriction 적용)로는 안 보이지만 중복 검사에는 걸려야 한다
        assertThat(userRepository.findByShareToken(token)).isEmpty();
        assertThat(userRepository.countByShareTokenIncludeDeleted(token)).isEqualTo(1);
    }

    private User saveUser(String nickname) {
        return userRepository.save(User.builder()
                .socialProvider(SocialProvider.KAKAO)
                .socialId("social-" + nickname)
                .nickname(nickname)
                .email(nickname + "@moing.co.kr")
                .build());
    }

    private void flushAndClear() {
        em.flush();
        em.clear();
    }

    @Test
    @DisplayName("빈 결과는 Optional.empty다 (NPE로 500이 나가지 않는다)")
    void 빈_결과_타입() {
        Optional<SharedProfile> result = profileShareService.findByShareToken("nope");
        assertThat(result).isNotNull().isEmpty();
    }
}
