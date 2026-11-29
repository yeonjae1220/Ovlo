package me.yeonjae.ovlo.domain.university.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class VideoReviewTest {

    @Test
    @DisplayName("getTags 가 돌려준 배열을 고쳐도 VideoReview 의 태그는 바뀌지 않는다")
    void returnedTagsAreDefensiveCopy() {
        VideoReview review = VideoReview.builder().tags(new String[]{"housing", "visa"}).build();

        review.getTags()[0] = "tampered";

        assertThat(review.getTags()).containsExactly("housing", "visa");
    }

    @Test
    @DisplayName("빌더에 넘긴 배열을 나중에 고쳐도 VideoReview 의 태그는 바뀌지 않는다")
    void builderInputIsCopied() {
        String[] input = {"housing", "visa"};
        VideoReview review = VideoReview.builder().tags(input).build();

        input[0] = "tampered";

        assertThat(review.getTags()).containsExactly("housing", "visa");
    }

    @Test
    @DisplayName("태그가 없으면 null 을 그대로 돌려준다")
    void nullTagsStayNull() {
        VideoReview review = VideoReview.builder().build();

        assertThat(review.getTags()).isNull();
    }
}
