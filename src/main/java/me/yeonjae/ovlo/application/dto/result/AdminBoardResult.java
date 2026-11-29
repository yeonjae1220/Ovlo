package me.yeonjae.ovlo.application.dto.result;

import me.yeonjae.ovlo.domain.board.model.Board;

public record AdminBoardResult(
        Long id,
        String name,
        String category,
        String scope,
        Long creatorId,
        Long universityId,
        boolean active
) {
    public static AdminBoardResult of(Board board) {
        return new AdminBoardResult(
                board.getId() != null ? board.getId().value() : null,
                board.getName(),
                board.getCategory().name(),
                board.getScope().name(),
                board.getCreatorId().value(),
                board.getUniversityId() != null ? board.getUniversityId().value() : null,
                board.isActive()
        );
    }
}
