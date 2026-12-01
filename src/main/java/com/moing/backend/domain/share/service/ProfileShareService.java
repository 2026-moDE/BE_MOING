package com.moing.backend.domain.share.service;

import com.moing.backend.domain.share.dto.SharedProfile;
import com.moing.backend.domain.user.entity.User;
import com.moing.backend.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * 공유 토큰으로 공개 프로필을 찾는다.
 *
 * <p>없는 토큰과 탈퇴한 유저를 구분해 알려주지 않는다. 둘 다 빈 결과로 돌려주고 컨트롤러가
 * 같은 404 페이지를 띄운다. 구분해 주면 "이 토큰은 있지만 탈퇴함"이라는 신호가 되어
 * 토큰 대입 탐색의 단서가 된다.
 *
 * <p>리뷰·친구 수는 세지 않는다. 페이지에 그 값을 쓰지 않으므로, 크롤러가 몰리는 공개
 * 경로에서 집계 쿼리를 돌릴 이유가 없다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProfileShareService {

    private final UserRepository userRepository;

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
                user.getShareToken()
        );
    }
}
