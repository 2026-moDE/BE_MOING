package com.moing.backend.domain.share.service;

import com.moing.backend.domain.follow.repository.FollowRepository;
import com.moing.backend.domain.review.entity.Visibility;
import com.moing.backend.domain.review.repository.ReviewRepository;
import com.moing.backend.domain.share.dto.SharedProfile;
import com.moing.backend.domain.user.entity.User;
import com.moing.backend.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * 공유 토큰으로 공개 프로필을 찾는다.
 *
 * <p>없는 토큰과 탈퇴한 유저를 구분해 알려주지 않는다. 둘 다 빈 결과로 돌려주고 컨트롤러가
 * 같은 404 페이지를 띄운다. 구분해 주면 "이 토큰은 있지만 탈퇴함"이라는 신호가 되어
 * 토큰 대입 탐색의 단서가 된다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProfileShareService {

    /**
     * 비로그인 조회자에게 보이는 리뷰 범위.
     *
     * <p>친구 공개(FRIENDS)는 제외한다. 조회자가 없으니 친구인지 판정할 수 없고,
     * 개수에 섞으면 "친구에게만 보이는 기록이 몇 개인지"가 전체에 드러난다.
     */
    private static final List<Visibility> PUBLIC_ONLY = List.of(Visibility.PUBLIC);

    private final UserRepository userRepository;
    private final ReviewRepository reviewRepository;
    private final FollowRepository followRepository;

    public Optional<SharedProfile> findByShareToken(String shareToken) {
        if (shareToken == null || shareToken.isBlank()) {
            return Optional.empty();
        }
        // 탈퇴 유저는 @SQLRestriction("deleted_at IS NULL")에 걸려 여기서 이미 빠진다
        return userRepository.findByShareToken(shareToken).map(this::toSharedProfile);
    }

    private SharedProfile toSharedProfile(User user) {
        return new SharedProfile(
                user.getId(),
                user.getNickname(),
                // 리사이즈된 이미지. 원본은 커서 카카오 크롤러가 받지 못할 수 있다
                user.getProfileUrl(),
                user.getShareToken(),
                reviewRepository.countUserVisibleReviews(user.getId(), PUBLIC_ONLY),
                followRepository.countFriends(user.getId())
        );
    }
}
