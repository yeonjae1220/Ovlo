package me.yeonjae.ovlo.application.dto.result;

import me.yeonjae.ovlo.domain.post.model.Post;

public record AdminPostResult(
        Long id,
        Long boardId,
        Long authorId,
        String title,
        long likeCount,
        long dislikeCount,
        boolean deleted
) {
    public static AdminPostResult of(Post post) {
        return new AdminPostResult(
                post.getId() != null ? post.getId().value() : null,
                post.getBoardId().value(),
                post.getAuthorId().value(),
                post.getTitle(),
                post.likeCount(),
                post.dislikeCount(),
                post.isDeleted()
        );
    }
}
