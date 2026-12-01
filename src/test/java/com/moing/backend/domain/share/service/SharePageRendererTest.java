package com.moing.backend.domain.share.service;

import com.moing.backend.domain.share.dto.DevicePlatform;
import com.moing.backend.domain.share.dto.SharedProfile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 공유 페이지 렌더링 테스트.
 *
 * <p>이 페이지의 값어치는 대부분 {@code <head>}에 있다. 카톡·X에 링크를 붙였을 때
 * 미리보기 카드를 띄우는 것이 목적이고, 크롤러는 JS를 돌리지 않으므로 메타 태그가
 * <b>서버가 만든 HTML 안에</b> 들어 있어야 한다.
 *
 * <p>닉네임은 사용자 입력이라 이스케이프도 함께 본다. {@code "}가 그대로 들어가면
 * content 속성이 닫혀 메타 태그가 깨지고, 본문에서는 스크립트 주입이 된다.
 */
class SharePageRendererTest {

    private static final String BASE_URL = "https://moing.co.kr";
    private static final String IOS_STORE = "https://apps.apple.com/kr/app/id6790777832";
    private static final String ANDROID_STORE = "https://play.google.com/store/apps/details?id=com.moing.app";
    private static final String DEFAULT_OG_IMAGE = "https://cdn.moing.co.kr/og/default.png";

    private static final String TOKEN = "aB3xK9pQ2z0";

    private static final String PROFILE_IMAGE = "https://moing-reviews.s3.ap-northeast-2.amazonaws.com/profile/1.jpg";

    private SharePageRenderer renderer(String defaultOgImageUrl) {
        return new SharePageRenderer(
                new ShareProperties(BASE_URL, IOS_STORE, ANDROID_STORE, defaultOgImageUrl));
    }

    private SharePageRenderer renderer() {
        return renderer(DEFAULT_OG_IMAGE);
    }

    private static SharedProfile profile(String nickname, String profileImageUrl) {
        return new SharedProfile(12L, nickname, profileImageUrl, TOKEN);
    }

    @Test
    @DisplayName("OG 메타 태그가 서버 렌더링된 HTML에 들어 있다")
    void OG_태그가_들어간다() {
        String html = renderer().renderProfile(profile("리니", PROFILE_IMAGE), DevicePlatform.IOS);

        assertThat(html)
                .contains("<meta property=\"og:type\" content=\"profile\">")
                .contains("<meta property=\"og:title\" content=\"리니님의 모잉 프로필\">")
                .contains("<meta property=\"og:description\" content=\"모잉에서 프로필을 확인해보세요\">")
                .contains("<meta property=\"og:url\" content=\"https://moing.co.kr/u/" + TOKEN + "\">")
                .contains("<meta property=\"og:image\" content=\"" + PROFILE_IMAGE + "\">")
                .contains("<meta name=\"twitter:card\" content=\"summary_large_image\">");
    }

    @Test
    @DisplayName("활동량은 어디에도 드러나지 않는다 - 메타 태그에도, 본문에도")
    void 활동량을_노출하지_않는다() {
        String html = renderer().renderProfile(profile("리니", PROFILE_IMAGE), DevicePlatform.IOS);

        assertThat(html)
                .doesNotContain("리뷰")
                .doesNotContain("친구")
                .doesNotContain("class=\"stats\"");

        // 설명을 비우면 카톡 카드가 제목만 남으므로 고정 문구는 남아 있어야 한다
        assertThat(html).contains("content=\"모잉에서 프로필을 확인해보세요\"");
    }

    @Test
    @DisplayName("닉네임과 앱 링크가 본문에 뜬다")
    void 본문에_프로필이_뜬다() {
        String html = renderer().renderProfile(profile("리니", PROFILE_IMAGE), DevicePlatform.IOS);

        assertThat(html)
                .contains("<h1 class=\"headline\">리니</h1>")
                .contains("href=\"moing://users/12\"");
    }

    @Nested
    @DisplayName("닉네임 이스케이프")
    class 닉네임_이스케이프 {

        /** 메타 태그의 content를 닫고 스크립트를 넣으려는 닉네임 */
        private static final String INJECTION = "\"><script>alert(1)</script>";

        @Test
        @DisplayName("태그를 닫는 문자가 그대로 나가지 않는다")
        void 주입이_막힌다() {
            String html = renderer().renderProfile(profile(INJECTION, PROFILE_IMAGE), DevicePlatform.IOS);

            assertThat(html)
                    .doesNotContain("<script>")
                    .doesNotContain("</script>")
                    .contains("&quot;&gt;&lt;script&gt;");
        }

        @Test
        @DisplayName("앰퍼샌드가 들어간 닉네임도 깨지지 않는다")
        void 앰퍼샌드() {
            String html = renderer().renderProfile(profile("리니&모잉", PROFILE_IMAGE), DevicePlatform.IOS);

            assertThat(html).contains("리니&amp;모잉");
        }
    }

    @Nested
    @DisplayName("og:image 폴백")
    class 이미지_폴백 {

        @Test
        @DisplayName("프로필 이미지가 없으면 기본 이미지를 쓴다")
        void 기본_이미지() {
            String html = renderer().renderProfile(profile("리니", null), DevicePlatform.IOS);

            assertThat(html).contains("<meta property=\"og:image\" content=\"" + DEFAULT_OG_IMAGE + "\">");
        }

        @Test
        @DisplayName("http 이미지는 쓰지 않고 기본 이미지로 넘긴다")
        void http는_거른다() {
            String html = renderer().renderProfile(
                    profile("리니", "http://img.example.com/p.jpg"), DevicePlatform.IOS);

            assertThat(html)
                    .doesNotContain("http://img.example.com/p.jpg")
                    .contains(DEFAULT_OG_IMAGE);
        }

        @Test
        @DisplayName("기본 이미지도 설정되지 않았으면 og:image를 아예 넣지 않는다")
        void 태그를_생략한다() {
            String html = renderer("").renderProfile(profile("리니", null), DevicePlatform.IOS);

            assertThat(html).doesNotContain("og:image");
        }

        @Test
        @DisplayName("이미지가 없으면 본문에는 닉네임 첫 글자를 띄운다")
        void 첫_글자_아바타() {
            String html = renderer().renderProfile(profile("리니", null), DevicePlatform.IOS);

            assertThat(html).contains("<div class=\"avatar initial\">리</div>");
        }

        @Test
        @DisplayName("이모지 닉네임도 글자가 쪼개지지 않는다")
        void 이모지_아바타() {
            String html = renderer().renderProfile(profile("🐳고래", null), DevicePlatform.IOS);

            assertThat(html).contains("<div class=\"avatar initial\">🐳</div>");
        }
    }

    @Nested
    @DisplayName("설치 버튼")
    class 설치_버튼 {

        @Test
        @DisplayName("iOS는 앱스토어만")
        void ios() {
            String html = renderer().renderProfile(profile("리니", PROFILE_IMAGE), DevicePlatform.IOS);

            assertThat(html).contains(IOS_STORE).doesNotContain(ANDROID_STORE);
        }

        @Test
        @DisplayName("안드로이드는 플레이스토어만")
        void android() {
            String html = renderer().renderProfile(profile("리니", PROFILE_IMAGE), DevicePlatform.ANDROID);

            assertThat(html).contains(ANDROID_STORE).doesNotContain(IOS_STORE);
        }

        @Test
        @DisplayName("기기를 모르면 둘 다 띄운다 - 한쪽만 주면 그 사용자는 설치 경로가 막힌다")
        void 데스크톱() {
            String html = renderer().renderProfile(profile("리니", PROFILE_IMAGE), DevicePlatform.UNKNOWN);

            assertThat(html).contains(IOS_STORE).contains(ANDROID_STORE);
        }
    }

    @Test
    @DisplayName("없는 링크 페이지는 왜 못 찾는지 알려주지 않는다")
    void 없는_링크_페이지() {
        String html = renderer().renderNotFound(DevicePlatform.ANDROID);

        assertThat(html)
                .contains("링크를 찾을 수 없어요")
                // "탈퇴한 유저"인지 "없는 토큰"인지 구분해 주면 토큰 탐색의 단서가 된다
                .doesNotContain("탈퇴")
                .doesNotContain("삭제")
                // 설치 경로는 남겨둔다. 링크가 끊겼어도 앱을 받을 수는 있어야 한다
                .contains(ANDROID_STORE);
    }

    @Test
    @DisplayName("HTML 문서로 완성돼 나온다")
    void 문서_형태() {
        String html = renderer().renderProfile(profile("리니", PROFILE_IMAGE), DevicePlatform.IOS);

        assertThat(html)
                .startsWith("<!DOCTYPE html>")
                .contains("<html lang=\"ko\">")
                .contains("<meta charset=\"UTF-8\">")
                .contains("</html>");
        // 치환되지 않은 자리표시자가 남아 있으면 안 된다
        assertThat(html).doesNotContain("${");
    }
}
