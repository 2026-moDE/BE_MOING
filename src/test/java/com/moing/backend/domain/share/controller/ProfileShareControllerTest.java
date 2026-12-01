package com.moing.backend.domain.share.controller;

import com.moing.backend.domain.share.dto.SharedProfile;
import com.moing.backend.domain.share.service.ProfileShareService;
import com.moing.backend.domain.share.service.ShareProperties;
import com.moing.backend.domain.share.service.SharePageRenderer;
import com.moing.backend.global.config.JwtTokenProvider;
import com.moing.backend.global.config.SecurityConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 공유 랜딩 페이지 응답 테스트.
 *
 * <p>검증의 핵심은 <b>이 경로만 다른 규칙으로 동작한다</b>는 점이다. 나머지 API는
 * {@code anyRequest().authenticated()} + JSON 응답인데, 이 경로는 인증 없이 열리고
 * HTML을 그대로 내려야 한다. 로그인 벽이 있으면 카톡 미리보기도 뜨지 않고, 실패 응답이
 * JSON이면 링크를 받은 사람의 브라우저에 날 JSON이 보인다.
 *
 * <p>렌더러와 설정은 실물을 쓴다. 보는 것이 "컨트롤러가 뭘 호출했나"가 아니라
 * 크롤러가 실제로 받게 되는 응답이기 때문이다.
 */
@WebMvcTest(ProfileShareController.class)
@Import({SecurityConfig.class, JwtTokenProvider.class, SharePageRenderer.class, ShareProperties.class})
@TestPropertySource(properties = {
        "jwt.secret=test-secret-key-for-profile-share-controller-test-0123456789",
        "jwt.access-token-expiration=3600000",
        "jwt.refresh-token-expiration=1209600000",
        "moing.share.base-url=https://moing.co.kr",
        "moing.share.ios-store-url=https://apps.apple.com/kr/app/id6790777832",
        "moing.share.android-store-url=https://play.google.com/store/apps/details?id=com.moing.app",
        "moing.share.default-og-image-url=https://cdn.moing.co.kr/og/default.png"
})
class ProfileShareControllerTest {

    private static final String TOKEN = "aB3xK9pQ2z0";

    private static final String IPHONE_UA =
            "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15";
    private static final String ANDROID_UA =
            "Mozilla/5.0 (Linux; Android 14; SM-S911N) AppleWebKit/537.36";
    /** 카카오톡 링크 미리보기 크롤러 */
    private static final String KAKAO_UA = "facebookexternalhit/1.1; kakaotalk-scrap/1.0";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProfileShareService profileShareService;

    /** {@code @EnableJpaAuditing}이 찾는 매핑 컨텍스트. 웹 계층만 띄우므로 대역으로 채운다 */
    @MockitoBean
    private JpaMetamodelMappingContext jpaMetamodelMappingContext;

    @Test
    @DisplayName("로그인하지 않아도 HTML 페이지가 열린다")
    void 비로그인_200() throws Exception {
        given(profileShareService.findByShareToken(TOKEN))
                .willReturn(Optional.of(new SharedProfile(12L, "리니", null, TOKEN)));

        MvcResult result = mockMvc.perform(get("/u/" + TOKEN).header(HttpHeaders.USER_AGENT, KAKAO_UA))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "text/html;charset=UTF-8"))
                // 링크가 뿌려지면 크롤러가 몰려 같은 페이지를 반복해서 받는다
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=300, public"))
                .andReturn();

        String html = result.getResponse().getContentAsString();
        assertThat(html)
                .startsWith("<!DOCTYPE html>")
                // 크롤러는 JS를 돌리지 않는다. 메타 태그가 응답 본문에 들어 있어야 한다
                .contains("<meta property=\"og:title\" content=\"리니님의 모잉 프로필\">")
                .contains("<meta property=\"og:description\" content=\"모잉에서 프로필을 확인해보세요\">")
                .contains("<meta name=\"twitter:card\" content=\"summary_large_image\">");
    }

    @Test
    @DisplayName("없는 토큰은 404 + HTML이다 (JSON이 아니다)")
    void 없는_토큰_404_HTML() throws Exception {
        given(profileShareService.findByShareToken(any())).willReturn(Optional.empty());

        MvcResult result = mockMvc.perform(get("/u/doesnotexist"))
                .andExpect(status().isNotFound())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "text/html;charset=UTF-8"))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body)
                .startsWith("<!DOCTYPE html>")
                .contains("링크를 찾을 수 없어요")
                // 전역 예외 처리기의 ApiResponse 래퍼가 끼어들면 안 된다
                .doesNotContain("\"success\"");
    }

    @Test
    @DisplayName("한글 닉네임이 깨지지 않는다")
    void 한글_인코딩() throws Exception {
        given(profileShareService.findByShareToken(TOKEN))
                .willReturn(Optional.of(new SharedProfile(12L, "성수동고래", null, TOKEN)));

        MvcResult result = mockMvc.perform(get("/u/" + TOKEN)).andReturn();

        // 바이트를 UTF-8로 다시 읽어 응답 자체가 UTF-8인지 본다
        String html = new String(result.getResponse().getContentAsByteArray(),
                java.nio.charset.StandardCharsets.UTF_8);
        assertThat(html).contains("성수동고래");
    }

    @Test
    @DisplayName("아이폰에서 열면 앱스토어로, 안드로이드에서 열면 플레이스토어로 보낸다")
    void 기기별_스토어() throws Exception {
        given(profileShareService.findByShareToken(TOKEN))
                .willReturn(Optional.of(new SharedProfile(12L, "리니", null, TOKEN)));

        String ios = mockMvc.perform(get("/u/" + TOKEN).header(HttpHeaders.USER_AGENT, IPHONE_UA))
                .andReturn().getResponse().getContentAsString();
        assertThat(ios).contains("apps.apple.com").doesNotContain("play.google.com");

        String android = mockMvc.perform(get("/u/" + TOKEN).header(HttpHeaders.USER_AGENT, ANDROID_UA))
                .andReturn().getResponse().getContentAsString();
        assertThat(android).contains("play.google.com").doesNotContain("apps.apple.com");

        // User-Agent 없이 오는 요청(크롤러 일부)도 깨지지 않고 둘 다 노출한다
        String unknown = mockMvc.perform(get("/u/" + TOKEN))
                .andReturn().getResponse().getContentAsString();
        assertThat(unknown).contains("apps.apple.com").contains("play.google.com");
    }

    @Test
    @DisplayName("토큰 뒤에 뭐가 더 붙은 링크도 JSON이 아니라 404 페이지다")
    void 이상한_경로도_HTML() throws Exception {
        for (String path : new String[]{"/u/abc/xyz", "/u/"}) {
            MvcResult result = mockMvc.perform(get(path))
                    .andExpect(status().isNotFound())
                    .andReturn();

            assertThat(result.getResponse().getContentAsString())
                    .as(path)
                    .startsWith("<!DOCTYPE html>")
                    .contains("링크를 찾을 수 없어요")
                    .doesNotContain("\"success\"");
        }
    }

    @Test
    @DisplayName("없는 정적 리소스는 500이 아니라 404다 - 파일이 없는 건 서버 고장이 아니다")
    void 없는_리소스는_404() throws Exception {
        mockMvc.perform(get("/og/nope.png")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("기본 og:image는 인증 없이 받을 수 있다 - 막히면 카드에 이미지가 안 뜬다")
    void 기본_이미지가_열려있다() throws Exception {
        // 파일이 클래스패스에 실제로 있는지와 /og/** permitAll이 걸렸는지를 함께 본다.
        // 둘 중 하나만 틀려도 크롤러는 401이나 404를 받고 이미지 없는 카드를 그린다
        mockMvc.perform(get("/og/default.png"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "image/png"));
    }

    @Test
    @DisplayName("조회가 터져도 HTML로 답한다")
    void 실패도_HTML() throws Exception {
        given(profileShareService.findByShareToken(any()))
                .willThrow(new RuntimeException("DB 연결 실패"));

        MvcResult result = mockMvc.perform(get("/u/" + TOKEN))
                .andExpect(status().isInternalServerError())
                .andReturn();

        assertThat(result.getResponse().getContentAsString())
                .startsWith("<!DOCTYPE html>")
                .doesNotContain("\"success\"")
                // 실패 원인을 페이지에 쓰지 않는다
                .doesNotContain("DB 연결 실패");
    }
}
