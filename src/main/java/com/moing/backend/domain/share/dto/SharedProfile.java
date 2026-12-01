package com.moing.backend.domain.share.dto;

/**
 * 공유 페이지에 렌더링할 프로필.
 *
 * <p>담는 것은 "누구의 프로필인지"까지다. 이메일은 타인 프로필 정책과 같게 뺐고,
 * 리뷰 목록과 활동량(리뷰·친구 수)도 담지 않는다. 이 페이지에는 <b>조회자가 없어</b>
 * 친구 공개 기록을 걸러낼 기준이 없고, 비로그인으로 열리는 페이지가 활동량까지
 * 알려줄 이유도 없다.
 *
 * @param shareToken og:url에 넣을 정규 공유 URL을 만드는 데 쓴다. 크롤러가 카드의 링크로
 *                   쓰는 값이라, 접속한 주소가 아니라 서버가 정한 링크여야 한다
 */
public record SharedProfile(
        Long userId,
        String nickname,
        String profileImageUrl,
        String shareToken
) {}
