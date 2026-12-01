package com.moing.backend.domain.share.service;

import com.moing.backend.domain.share.dto.DevicePlatform;
import com.moing.backend.domain.share.dto.SharedProfile;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 공유 페이지 HTML을 만든다.
 *
 * <p>템플릿 엔진을 두지 않는다. 페이지가 두 장(프로필/없는 링크)뿐이고, 의존성을 하나
 * 늘리는 것보다 문자열로 두는 편이 가볍다. 대신 두 가지를 지킨다 -
 * <b>값은 전부 이스케이프</b>하고, <b>메타 태그는 서버에서 채운다</b>.
 * JS로 나중에 채우면 카톡·X 크롤러가 읽지 못해 미리보기 카드가 안 뜬다.
 */
@Component
@RequiredArgsConstructor
public class SharePageRenderer {

    /** 한 번만 훑는다. 치환해 넣은 값 안에 ${...}가 있어도 다시 해석되지 않는다 */
    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{(\\w+)}");

    private final ShareProperties shareProperties;

    /** 프로필 공유 페이지 */
    public String renderProfile(SharedProfile profile, DevicePlatform platform) {
        String nickname = escape(profile.nickname());
        String title = nickname + "님의 모잉 프로필";
        String description = "리뷰 " + count(profile.reviewCount()) + "개 · 친구 "
                + count(profile.friendCount()) + "명";

        String body = """
                <p class="brand">moing</p>
                ${avatar}
                <h1 class="headline">${nickname}</h1>
                <ul class="stats">
                  <li><b>${reviewCount}</b><span>리뷰</span></li>
                  <li><b>${friendCount}</b><span>친구</span></li>
                </ul>
                <a class="btn btn-primary" href="moing://users/${userId}">앱에서 보기</a>
                ${storeButtons}
                <p class="note">앱이 설치돼 있지 않으면 설치 후 링크를 다시 열어주세요.</p>
                """;

        return page(Map.of(
                "ogType", "profile",
                "title", title,
                "description", description,
                // 접속한 주소가 아니라 서버가 정한 정규 링크를 넣는다. 크롤러가 카드를
                // 눌렀을 때 가는 곳이고, 같은 프로필이 여러 주소로 흩어지지 않게 한다
                "ogUrl", escape(shareProperties.shareUrl(profile.shareToken())),
                "imageMeta", imageMeta(profile.profileImageUrl()),
                "body", fill(body, Map.of(
                        "avatar", avatar(profile.profileImageUrl(), profile.nickname()),
                        "nickname", nickname,
                        "reviewCount", count(profile.reviewCount()),
                        "friendCount", count(profile.friendCount()),
                        "userId", String.valueOf(profile.userId()),
                        "storeButtons", storeButtons(platform)
                ))
        ));
    }

    /**
     * 없는 링크 페이지.
     *
     * <p>없는 토큰인지 탈퇴한 유저인지 쓰지 않는다. 문구가 갈리면 토큰이 존재하는지
     * 알아내는 수단이 된다.
     */
    public String renderNotFound(DevicePlatform platform) {
        String body = """
                <p class="brand">moing</p>
                <div class="avatar initial">?</div>
                <h1 class="headline">링크를 찾을 수 없어요</h1>
                <p class="note">주소가 잘못됐거나 더 이상 공유되지 않는 프로필입니다.</p>
                ${storeButtons}
                """;

        return page(Map.of(
                "ogType", "website",
                "title", "모잉",
                "description", "링크를 찾을 수 없어요",
                "ogUrl", escape(shareProperties.baseUrl()),
                "imageMeta", imageMeta(null),
                "body", fill(body, Map.of("storeButtons", storeButtons(platform)))
        ));
    }

    /** 페이지를 만들지 못했을 때. 전역 핸들러가 날 JSON을 내려보내는 것만 막는다 */
    public String renderError() {
        String body = """
                <p class="brand">moing</p>
                <h1 class="headline">잠시 후 다시 시도해주세요</h1>
                <p class="note">프로필을 불러오지 못했습니다.</p>
                """;

        return page(Map.of(
                "ogType", "website",
                "title", "모잉",
                "description", "프로필을 불러오지 못했습니다",
                "ogUrl", escape(shareProperties.baseUrl()),
                "imageMeta", "",
                "body", body
        ));
    }

    // ------------------------------------------------------------------ 조각

    /**
     * og:image 메타.
     *
     * <p>절대 URL이어야 하고 https여야 한다. 프로필 이미지가 없거나 http면 기본 이미지로
     * 폴백하고, 기본 이미지도 설정돼 있지 않으면 태그를 넣지 않는다.
     * 카카오 크롤러는 리다이렉트를 잘 따라가지 못하므로 최종 URL을 그대로 넣는다.
     */
    private String imageMeta(String profileImageUrl) {
        String image = httpsOrNull(profileImageUrl);
        if (image == null) {
            image = httpsOrNull(shareProperties.defaultOgImageUrl());
        }
        if (image == null) {
            return "";
        }
        return "<meta property=\"og:image\" content=\"" + escape(image) + "\">";
    }

    private String avatar(String profileImageUrl, String nickname) {
        String image = httpsOrNull(profileImageUrl);
        if (image != null) {
            return "<img class=\"avatar\" src=\"" + escape(image) + "\" alt=\"\">";
        }
        return "<div class=\"avatar initial\">" + escape(initial(nickname)) + "</div>";
    }

    /**
     * 설치 버튼. 판별된 기기의 스토어만 보여주고, 모르면 둘 다 보여준다.
     */
    private String storeButtons(DevicePlatform platform) {
        return switch (platform) {
            case IOS -> storeButton(shareProperties.iosStoreUrl(), "모잉 설치하기");
            case ANDROID -> storeButton(shareProperties.androidStoreUrl(), "모잉 설치하기");
            case UNKNOWN -> storeButton(shareProperties.iosStoreUrl(), "App Store에서 받기")
                    + storeButton(shareProperties.androidStoreUrl(), "Google Play에서 받기");
        };
    }

    private String storeButton(String url, String label) {
        return "<a class=\"btn btn-secondary\" href=\"" + escape(url) + "\">" + label + "</a>\n";
    }

    /** 닉네임 첫 글자. 이모지·한글 모두 코드포인트 단위로 떼어 글자가 깨지지 않게 한다 */
    private static String initial(String nickname) {
        if (nickname == null || nickname.isBlank()) {
            return "?";
        }
        return new String(Character.toChars(nickname.codePointAt(0)));
    }

    private static String count(long value) {
        return String.format("%,d", value);
    }

    // og:image와 <img>에 http나 상대 경로를 넣으면 카드가 안 뜨거나 혼합 콘텐츠가 된다
    private static String httpsOrNull(String url) {
        return (url != null && url.startsWith("https://")) ? url : null;
    }

    /**
     * HTML 이스케이프.
     *
     * <p>닉네임은 사용자 입력이라 {@code "}나 {@code <}가 들어올 수 있다. 메타 태그의
     * content 속성 안에서 따옴표가 닫히면 태그가 깨지고, 본문에서는 주입이 된다.
     */
    private static String escape(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String page(Map<String, String> values) {
        return fill(PAGE_TEMPLATE, values);
    }

    private static String fill(String template, Map<String, String> values) {
        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            String value = values.get(matcher.group(1));
            if (value == null) {
                throw new IllegalStateException("템플릿 값이 없습니다: " + matcher.group(1));
            }
            matcher.appendReplacement(out, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    /**
     * 공유 페이지 껍데기.
     *
     * <p>{@code noindex}를 둔다. 공유받은 사람에게 보여주려고 여는 페이지지 검색에
     * 노출할 페이지가 아니다. 카톡·X 크롤러는 이 지시를 보지 않으므로 미리보기 카드는 뜬다.
     */
    private static final String PAGE_TEMPLATE = """
            <!DOCTYPE html>
            <html lang="ko">
            <head>
            <meta charset="UTF-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <meta name="robots" content="noindex">
            <title>${title}</title>
            <meta property="og:type" content="${ogType}">
            <meta property="og:site_name" content="모잉">
            <meta property="og:title" content="${title}">
            <meta property="og:description" content="${description}">
            <meta property="og:url" content="${ogUrl}">
            ${imageMeta}
            <meta name="twitter:card" content="summary_large_image">
            <style>
            *,*::before,*::after{box-sizing:border-box}
            body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;
              padding:24px;background:#f4f4f6;color:#17171c;-webkit-font-smoothing:antialiased;
              font-family:-apple-system,BlinkMacSystemFont,"Apple SD Gothic Neo","Noto Sans KR",Roboto,sans-serif}
            .card{width:100%;max-width:380px;padding:36px 28px 28px;background:#fff;border-radius:24px;
              text-align:center;box-shadow:0 1px 2px rgba(0,0,0,.04),0 12px 32px rgba(0,0,0,.08)}
            .brand{margin:0 0 24px;font-size:13px;font-weight:700;letter-spacing:.08em;color:#8b8b96}
            .avatar{display:block;width:96px;height:96px;margin:0 auto 16px;border-radius:50%;
              background:#e7e7ec;object-fit:cover}
            .initial{display:flex;align-items:center;justify-content:center;background:#17171c;
              color:#fff;font-size:40px;font-weight:700;line-height:1}
            .headline{margin:0;font-size:22px;font-weight:700;line-height:1.35;word-break:break-all}
            .stats{display:flex;margin:20px 0 28px;padding:0;list-style:none}
            .stats li{flex:1;border-left:1px solid #ededf1}
            .stats li:first-child{border-left:0}
            .stats b{display:block;font-size:20px;font-weight:700}
            .stats span{font-size:13px;color:#8b8b96}
            .btn{display:block;margin-top:10px;padding:15px;border-radius:14px;font-size:16px;
              font-weight:600;text-decoration:none}
            .btn-primary{background:#17171c;color:#fff}
            .btn-secondary{background:#f4f4f6;color:#17171c}
            .note{margin:20px 0 0;font-size:12px;line-height:1.6;color:#a6a6b0}
            @media (prefers-color-scheme:dark){
              body{background:#0e0e11;color:#f4f4f6}
              .card{background:#1a1a1f;box-shadow:none}
              .initial{background:#f4f4f6;color:#17171c}
              .stats li{border-color:#2a2a31}
              .btn-primary{background:#f4f4f6;color:#17171c}
              .btn-secondary{background:#26262d;color:#f4f4f6}
            }
            </style>
            </head>
            <body>
            <main class="card">
            ${body}
            </main>
            </body>
            </html>
            """;
}
