package com.moing.backend.domain.share.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 컬럼이 생기기 전에 가입한 유저에게 공유 토큰을 채운다.
 *
 * <p>이 프로젝트는 스키마를 {@code ddl-auto: update}로 맞추므로 컬럼은 자동으로 생기지만
 * 기존 행은 전부 null로 남는다. 마이그레이션 도구가 없어 기동 시 한 번 채운다.
 *
 * <p>두 번째 기동부터는 대상이 없어 쿼리 한 번으로 끝난다. 백필이 실패하거나 중간에 끊겨도
 * 마이페이지 첫 조회에서 발급되므로({@code UserService.getMyProfile}) 공유 버튼이 비지는 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ShareTokenBackfill {

    /** 한 트랜잭션에 처리할 수. 유저 수가 많아도 긴 트랜잭션을 만들지 않는다 */
    private static final int BATCH_SIZE = 500;

    /** 발급이 계속 실패해도 기동이 묶이지 않도록 둔 상한 (BATCH_SIZE * 이 값 = 처리 상한) */
    private static final int MAX_BATCHES = 200;

    private final ShareTokenService shareTokenService;

    @EventListener(ApplicationReadyEvent.class)
    public void backfillOnStartup() {
        try {
            int total = 0;
            for (int batch = 0; batch < MAX_BATCHES; batch++) {
                int issued = shareTokenService.issueMissingBatch(BATCH_SIZE);
                total += issued;
                if (issued < BATCH_SIZE) {
                    break;
                }
            }
            if (total > 0) {
                log.info("[ShareTokenBackfill] 공유 토큰 {}건 발급", total);
            }
        } catch (RuntimeException e) {
            // 조회 시점 발급이 뒤를 받치므로 기동을 막지 않는다
            log.warn("[ShareTokenBackfill] 백필 실패: {}", e.getMessage());
        }
    }
}
