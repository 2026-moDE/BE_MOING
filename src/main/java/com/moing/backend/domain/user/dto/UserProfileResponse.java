package com.moing.backend.domain.user.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

@JsonPropertyOrder({"id", "nickname", "email", "profile_image_url", "profile_url", "share_url", "review_count", "place_count", "piece_count", "subscription_count", "friend_count"})
public record UserProfileResponse(
        Long id,
        String nickname,
        String email,
        @JsonProperty("profile_image_url") String profileImageUrl,
        @JsonProperty("profile_url") String profileUrl,
        // 프로필 공유 링크. 앱은 이 값을 그대로 카톡·X·스레드로 넘긴다.
        // 호스트가 설정값이라 서버에서 바꿀 수 있고, 앱은 수정이 필요 없다
        @JsonProperty("share_url") String shareUrl,
        @JsonProperty("review_count") long reviewCount,
        @JsonProperty("place_count") long placeCount,
        @JsonProperty("piece_count") long pieceCount,
        @JsonProperty("subscription_count") long subscriptionCount,
        @JsonProperty("friend_count") long friendCount
) {}
