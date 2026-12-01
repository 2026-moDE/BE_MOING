package com.moing.backend.domain.share.dto;

/**
 * 공유 페이지에 렌더링할 프로필.
 *
 * <p>이메일과 리뷰 목록은 담지 않는다. 이메일은 타인 프로필 정책과 같고, 리뷰 목록은
 * 이 페이지에 <b>조회자가 없기</b> 때문이다. 친구 공개 리뷰를 걸러낼 기준이 없어
 * 목록을 렌더하면 전체 공개로 새어나간다. 그래서 개수만 담는다.
 *
 * @param shareToken  og:url에 넣을 정규 공유 URL을 만드는 데 쓴다. 크롤러가 카드의 링크로
 *                    쓰는 값이라, 접속한 주소가 아니라 서버가 정한 링크여야 한다
 * @param reviewCount 전체 공개 리뷰 수. 비로그인 조회자에게 보이는 범위와 같다
 */
public record SharedProfile(
        Long userId,
        String nickname,
        String profileImageUrl,
        String shareToken,
        long reviewCount,
        long friendCount
) {}
