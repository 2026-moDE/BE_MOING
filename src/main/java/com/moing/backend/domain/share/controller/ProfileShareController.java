package com.moing.backend.domain.share.controller;

import com.moing.backend.domain.share.dto.DevicePlatform;
import com.moing.backend.domain.share.service.ProfileShareService;
import com.moing.backend.domain.share.service.SharePageRenderer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * 프로필 공유 공개 랜딩 페이지.
 *
 * <p>인증 없이 열린다({@code SecurityConfig}의 {@code /u/**} permitAll). 앱에서 공유한 링크가
 * 카톡·X·스레드를 거쳐 도착하는 곳이라, 로그인 벽이 있으면 미리보기 카드도 안 뜨고
 * 링크를 받은 사람이 아무것도 볼 수 없다.
 *
 * <p>이 경로는 JSON을 내려보내지 않는다. {@code ApiResponse}로 감싸지 않고 HTML을 그대로 쓰며,
 * 실패도 HTML로 답한다 - 전역 {@code GlobalExceptionHandler}가 잡으면 브라우저에 날 JSON이
 * 보이기 때문에 예외를 이 컨트롤러 안에서 끝낸다.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class ProfileShareController {

    /**
     * 링크가 카톡에 뿌려지면 크롤러와 사람이 몰려 같은 페이지를 반복해서 받는다.
     * 닉네임·개수가 5분 늦게 반영되는 것은 문제가 되지 않는다.
     */
    private static final CacheControl PAGE_CACHE = CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic();

    private final ProfileShareService profileShareService;
    private final SharePageRenderer sharePageRenderer;

    @GetMapping("/u/{shareToken}")
    public ResponseEntity<String> profilePage(
            @PathVariable String shareToken,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent
    ) {
        DevicePlatform platform = DevicePlatform.from(userAgent);

        return profileShareService.findByShareToken(shareToken)
                .map(profile -> html(HttpStatus.OK,
                        sharePageRenderer.renderProfile(profile, platform), PAGE_CACHE))
                // 없는 토큰과 탈퇴한 유저가 같은 404 페이지로 떨어진다.
                // 응답을 캐시하지 않아, 토큰을 다시 발급해도 옛 404가 남지 않는다
                .orElseGet(() -> html(HttpStatus.NOT_FOUND,
                        sharePageRenderer.renderNotFound(platform), CacheControl.noStore()));
    }

    /**
     * {@code /u/} 아래의 나머지 경로.
     *
     * <p>토큰 뒤에 뭔가 더 붙은 링크({@code /u/abc/xyz})나 {@code /u/} 자체가 여기로 온다.
     * 핸들러가 없으면 정적 리소스 핸들러까지 내려가 전역 핸들러가 JSON으로 답하는데,
     * 이 경로는 사람이 브라우저로 여는 곳이라 같은 404 페이지를 돌려준다.
     *
     * <p>{@code /u/{shareToken}}이 더 구체적이라 한 칸짜리 경로는 그쪽이 먼저 가져간다.
     */
    @GetMapping("/u/**")
    public ResponseEntity<String> notFoundPage(
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent
    ) {
        return html(HttpStatus.NOT_FOUND,
                sharePageRenderer.renderNotFound(DevicePlatform.from(userAgent)), CacheControl.noStore());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<String> handleFailure(Exception e) {
        log.error("[ProfileShare] 공유 페이지 렌더링 실패", e);
        return html(HttpStatus.INTERNAL_SERVER_ERROR, sharePageRenderer.renderError(), CacheControl.noStore());
    }

    // Content-Type에 charset을 명시한다. 빠지면 한글 닉네임이 깨져 보인다
    private static ResponseEntity<String> html(HttpStatus status, String body, CacheControl cacheControl) {
        return ResponseEntity.status(status)
                .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
                .cacheControl(cacheControl)
                .body(body);
    }
}
