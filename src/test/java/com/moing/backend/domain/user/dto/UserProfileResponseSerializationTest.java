package com.moing.backend.domain.user.dto;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 마이페이지 응답 직렬화 테스트.
 *
 * <p>공유 링크를 위해 별도 엔드포인트를 만들지 않고 이 응답에 {@code share_url}을 더했다.
 * 앱은 마이페이지 진입에서 이 API를 이미 호출하므로 공유 버튼이 네트워크 대기 없이 뜬다.
 *
 * <p>대신 <b>기존 필드가 하나도 빠지거나 이름이 바뀌지 않아야</b> 한다. 앱이 그대로 쓰고 있어
 * 키 하나만 달라져도 마이페이지가 빈다. 키 목록을 그대로 박아 둔다.
 */
class UserProfileResponseSerializationTest {

    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    @Test
    @DisplayName("응답 키는 snake_case이고 기존 필드가 그대로 남아 있다")
    void 응답_키가_유지된다() throws Exception {
        String json = objectMapper.writeValueAsString(response());

        assertThat(objectMapper.readTree(json).fieldNames())
                .toIterable()
                .containsExactlyElementsOf(List.of(
                        "id", "nickname", "email", "profile_image_url", "profile_url",
                        "share_url", "review_count", "place_count", "piece_count",
                        "subscription_count", "friend_count"));
    }

    @Test
    @DisplayName("share_url은 설정된 호스트의 /u/{토큰} 링크를 그대로 담는다")
    void 공유_링크() throws Exception {
        String json = objectMapper.writeValueAsString(response());

        assertThat(json).contains("\"share_url\":\"https://moing.co.kr/u/aB3xK9pQ2z0\"");
    }

    private static UserProfileResponse response() {
        return new UserProfileResponse(
                12L, "리니", "riny@moing.co.kr",
                "https://img.moing.co.kr/profile_original/12.jpg",
                "https://img.moing.co.kr/profile/12.jpg",
                "https://moing.co.kr/u/aB3xK9pQ2z0",
                31L, 12L, 5L, 3L, 7L);
    }
}
