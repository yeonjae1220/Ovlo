package me.yeonjae.ovlo.domain.member.model;

public record Password(String hashedValue) {
    // null 허용 — LOCAL 회원은 Member.create()에서 null 검증, GOOGLE·APPLE 회원은 null.
    // 빈 문자열은 어떤 해시 함수의 출력도 아니므로 거부한다.
    public Password {
        if (hashedValue != null && hashedValue.isBlank()) {
            throw new IllegalArgumentException("비밀번호 해시값은 빈 값일 수 없습니다");
        }
    }
}
