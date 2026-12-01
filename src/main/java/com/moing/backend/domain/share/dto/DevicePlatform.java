package com.moing.backend.domain.share.dto;

/**
 * 공유 페이지에 접속한 기기.
 *
 * <p>설치 버튼을 어느 스토어로 보낼지 가른다. 판별이 안 되면({@link #UNKNOWN})
 * 두 스토어 버튼을 모두 노출한다 - 데스크톱에서 열어 QR처럼 쓰는 경우가 있고,
 * 잘못 추측해 한쪽만 주면 그 사용자는 설치 경로가 막힌다.
 */
public enum DevicePlatform {

    IOS,
    ANDROID,
    UNKNOWN;

    public static DevicePlatform from(String userAgent) {
        if (userAgent == null) {
            return UNKNOWN;
        }
        String ua = userAgent.toLowerCase();
        // 아이패드 사파리는 데스크톱 UA로 위장하지만(Macintosh), 아이폰은 그대로 남는다.
        // 위장된 아이패드는 UNKNOWN으로 떨어져 두 버튼이 보이므로 막히지 않는다
        if (ua.contains("iphone") || ua.contains("ipad") || ua.contains("ipod")) {
            return IOS;
        }
        if (ua.contains("android")) {
            return ANDROID;
        }
        return UNKNOWN;
    }
}
