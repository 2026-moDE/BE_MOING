package com.moing.backend.domain.share.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 프로필 공유 설정.
 *
 * <p>공유 링크의 호스트와 스토어 URL은 코드에 박지 않는다. 앱은 서버가 내려준
 * {@code share_url}을 그대로 쓰므로, 호스트가 바뀌어도 설정값만 고치면 앱 수정이 필요 없다.
 */
@Component
public class ShareProperties {

    private final String baseUrl;
    private final String iosStoreUrl;
    private final String androidStoreUrl;
    private final String defaultOgImageUrl;

    public ShareProperties(
            @Value("${moing.share.base-url}") String baseUrl,
            @Value("${moing.share.ios-store-url}") String iosStoreUrl,
            @Value("${moing.share.android-store-url}") String androidStoreUrl,
            @Value("${moing.share.default-og-image-url:}") String defaultOgImageUrl
    ) {
        this.baseUrl = stripTrailingSlash(baseUrl);
        this.iosStoreUrl = iosStoreUrl;
        this.androidStoreUrl = androidStoreUrl;
        this.defaultOgImageUrl = blankToNull(defaultOgImageUrl);
    }

    /** 공유 링크. 앱이 카톡·X·스레드로 그대로 넘기고 og:url에도 같은 값이 들어간다 */
    public String shareUrl(String shareToken) {
        return baseUrl + "/u/" + shareToken;
    }

    public String baseUrl() {
        return baseUrl;
    }

    public String iosStoreUrl() {
        return iosStoreUrl;
    }

    public String androidStoreUrl() {
        return androidStoreUrl;
    }

    /**
     * 프로필 이미지가 없는 유저의 og:image 폴백.
     *
     * <p>비어 있으면 null이고, 그때는 og:image 태그를 넣지 않는다. 깨진 이미지 URL을 주면
     * 카톡이 미리보기 카드를 아예 안 띄우는 경우가 있어 없는 것보다 나쁘다.
     */
    public String defaultOgImageUrl() {
        return defaultOgImageUrl;
    }

    // 설정값에 슬래시가 붙어 들어와도 ".../u//token"이 되지 않게 정리한다
    private static String stripTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }
}
