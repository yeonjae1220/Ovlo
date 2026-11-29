package me.yeonjae.ovlo.application.dto.result;

import me.yeonjae.ovlo.domain.member.model.Member;
import me.yeonjae.ovlo.domain.member.model.MemberRole;
import me.yeonjae.ovlo.domain.member.model.MemberStatus;

public record AdminMemberResult(
        Long id,
        String nickname,
        String email,
        MemberStatus status,
        MemberRole role,
        String provider
) {
    public static AdminMemberResult of(Member member) {
        return new AdminMemberResult(
                member.getId().value(),
                member.getNickname(),
                member.getEmail().value(),
                member.getStatus(),
                member.getRole(),
                member.getProvider() != null ? member.getProvider().name() : null
        );
    }
}
