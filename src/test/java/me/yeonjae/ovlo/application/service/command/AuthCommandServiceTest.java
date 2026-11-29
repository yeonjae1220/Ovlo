package me.yeonjae.ovlo.application.service.command;

import me.yeonjae.ovlo.application.dto.command.LoginCommand;
import me.yeonjae.ovlo.application.dto.command.LogoutCommand;
import me.yeonjae.ovlo.application.dto.command.RefreshTokenCommand;
import me.yeonjae.ovlo.application.dto.result.MemberCredentials;
import me.yeonjae.ovlo.application.dto.result.TokenPairResult;
import me.yeonjae.ovlo.application.port.out.auth.LoadMemberCredentialsPort;
import me.yeonjae.ovlo.application.port.out.auth.PasswordHasherPort;
import me.yeonjae.ovlo.application.port.out.auth.TokenStorePort;
import me.yeonjae.ovlo.application.port.out.member.LoadMemberPort;
import me.yeonjae.ovlo.application.port.out.office.LoadOfficeMembershipPort;
import me.yeonjae.ovlo.domain.auth.exception.AuthException;
import me.yeonjae.ovlo.domain.auth.model.AuthSession;
import me.yeonjae.ovlo.domain.auth.model.AuthSessionId;
import me.yeonjae.ovlo.domain.auth.model.RefreshRotationOutcome;
import me.yeonjae.ovlo.domain.member.model.MemberId;
import me.yeonjae.ovlo.shared.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import me.yeonjae.ovlo.domain.member.model.MemberRole;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class AuthCommandServiceTest {

    @Mock
    private LoadMemberCredentialsPort loadMemberCredentialsPort;
    @Mock
    private PasswordHasherPort passwordHasherPort;
    @Mock
    private TokenStorePort tokenStorePort;
    @Mock
    private JwtTokenProvider jwtTokenProvider;
    @Mock
    private LoadMemberPort loadMemberPort;
    @Mock
    private LoadOfficeMembershipPort loadOfficeMembershipPort;

    private static final Duration REFRESH_TTL = Duration.ofDays(45);

    private AuthCommandService sut;

    @BeforeEach
    void setUp() {
        lenient().when(jwtTokenProvider.refreshTokenTtl()).thenReturn(REFRESH_TTL);
        sut = newService(false);
        var member = org.mockito.Mockito.mock(me.yeonjae.ovlo.domain.member.model.Member.class);
        lenient().when(member.getStatus()).thenReturn(me.yeonjae.ovlo.domain.member.model.MemberStatus.ACTIVE);
        lenient().when(member.getRole()).thenReturn(MemberRole.MEMBER);
        lenient().when(loadMemberPort.findById(any())).thenReturn(Optional.of(member));
    }

    private AuthCommandService newService(boolean revokeSessionOnReuse) {
        return new AuthCommandService(
                loadMemberCredentialsPort,
                passwordHasherPort,
                tokenStorePort,
                jwtTokenProvider,
                loadMemberPort,
                loadOfficeMembershipPort,
                revokeSessionOnReuse
        );
    }

    @Test void suspendedAccountCannotLoginOrRefreshAndAllSessionsAreRevoked() {
        MemberId id = new MemberId(1L);
        var member = org.mockito.Mockito.mock(me.yeonjae.ovlo.domain.member.model.Member.class);
        given(member.getStatus()).willReturn(me.yeonjae.ovlo.domain.member.model.MemberStatus.SUSPENDED);
        given(loadMemberPort.findById(id)).willReturn(Optional.of(member));
        given(loadMemberCredentialsPort.findByEmail("disabled@example.invalid"))
            .willReturn(Optional.of(new MemberCredentials(id, "hash", MemberRole.MEMBER)));
        given(passwordHasherPort.matches("old-password", "hash")).willReturn(true);
        assertThatThrownBy(() -> sut.login(new LoginCommand("disabled@example.invalid", "old-password")))
            .isInstanceOf(AuthException.class);
        given(tokenStorePort.findByRefreshToken("old-refresh"))
            .willReturn(Optional.of(AuthSession.create(id, "old-refresh", Instant.now().plusSeconds(1000))));
        assertThatThrownBy(() -> sut.refresh(new RefreshTokenCommand("old-refresh"))).isInstanceOf(AuthException.class);
        then(tokenStorePort).should(org.mockito.Mockito.times(2)).delete(id);
        then(tokenStorePort).should(never()).rotate(any(), any());
        then(jwtTokenProvider).should(never()).generateAccessToken(any(), any(), any());
    }

    /** 세션 만료가 "지금 + 설정된 refresh TTL"인지 본다(쿠키 maxAge 와 같은 소스, GLOBAL-PIT-070). */
    private static void assertExpiresAfterConfiguredTtl(AuthSession session, Instant before) {
        assertThat(session.getExpiresAt())
                .isBetween(before.plus(REFRESH_TTL), Instant.now().plus(REFRESH_TTL));
    }

    @Nested
    @DisplayName("로그인")
    class Login {

        @Test
        @DisplayName("올바른 이메일/비밀번호로 로그인하면 토큰 쌍을 반환한다")
        void shouldReturnTokenPair_whenValidCredentials() {
            MemberId memberId = new MemberId(1L);
            String email = "test@example.com";
            String rawPassword = "password123";
            String hashedPassword = "$2a$10$hashed";

            given(loadMemberCredentialsPort.findByEmail(email))
                    .willReturn(Optional.of(new MemberCredentials(memberId, hashedPassword, MemberRole.MEMBER)));
            given(passwordHasherPort.matches(rawPassword, hashedPassword)).willReturn(true);
            given(jwtTokenProvider.generateAccessToken(eq(memberId), any(MemberRole.class), isNull())).willReturn("access-token");
            given(jwtTokenProvider.generateRefreshToken()).willReturn("refresh-token");

            Instant before = Instant.now();
            TokenPairResult result = sut.login(new LoginCommand(email, rawPassword));

            assertThat(result.accessToken()).isEqualTo("access-token");
            assertThat(result.refreshToken()).isEqualTo("refresh-token");
            ArgumentCaptor<AuthSession> saved = ArgumentCaptor.forClass(AuthSession.class);
            then(tokenStorePort).should().save(saved.capture());
            assertExpiresAfterConfiguredTtl(saved.getValue(), before);
        }

        @Test
        @DisplayName("존재하지 않는 이메일로 로그인하면 예외가 발생한다")
        void shouldThrow_whenEmailNotFound() {
            given(loadMemberCredentialsPort.findByEmail(anyString())).willReturn(Optional.empty());

            assertThatThrownBy(() -> sut.login(new LoginCommand("notfound@example.com", "pw")))
                    .isInstanceOf(AuthException.class)
                    .hasMessageContaining("이메일 또는 비밀번호가 올바르지 않습니다");
        }

        @Test
        @DisplayName("비밀번호가 틀리면 예외가 발생한다")
        void shouldThrow_whenWrongPassword() {
            MemberId memberId = new MemberId(1L);
            given(loadMemberCredentialsPort.findByEmail(anyString()))
                    .willReturn(Optional.of(new MemberCredentials(memberId, "$2a$10$hashed", MemberRole.MEMBER)));
            given(passwordHasherPort.matches(anyString(), anyString())).willReturn(false);

            assertThatThrownBy(() -> sut.login(new LoginCommand("test@example.com", "wrongpw")))
                    .isInstanceOf(AuthException.class)
                    .hasMessageContaining("이메일 또는 비밀번호가 올바르지 않습니다");
        }

        @Test
        @DisplayName("없는 이메일·소셜 전용 계정·틀린 비밀번호는 모두 같은 예외 타입과 메시지로 실패한다")
        void shouldFailIdentically_forUnknownEmailSocialAccountAndWrongPassword() {
            given(loadMemberCredentialsPort.findByEmail("none@example.com")).willReturn(Optional.empty());
            given(loadMemberCredentialsPort.findByEmail("social@example.com"))
                    .willReturn(Optional.of(new MemberCredentials(new MemberId(2L), null, MemberRole.MEMBER)));
            given(loadMemberCredentialsPort.findByEmail("local@example.com"))
                    .willReturn(Optional.of(new MemberCredentials(new MemberId(3L), "$2a$10$hashed", MemberRole.MEMBER)));
            given(passwordHasherPort.matches(anyString(), anyString())).willReturn(false);

            AuthException unknown = catchAuthException("none@example.com");
            AuthException social = catchAuthException("social@example.com");
            AuthException wrong = catchAuthException("local@example.com");

            assertThat(social.getMessage()).isEqualTo(unknown.getMessage()).isEqualTo(wrong.getMessage())
                    .isEqualTo("이메일 또는 비밀번호가 올바르지 않습니다");
            assertThat(social.getErrorType()).isEqualTo(unknown.getErrorType()).isEqualTo(wrong.getErrorType());
            then(jwtTokenProvider).should(never()).generateAccessToken(any(), any(), any());
            then(tokenStorePort).should(never()).save(any());
        }

        @Test
        @DisplayName("없는 이메일이어도 더미 해시로 비밀번호 비교를 한 번 수행한다(응답 시간 평준화)")
        void shouldRunDummyHashComparison_whenEmailNotFound() {
            given(loadMemberCredentialsPort.findByEmail(anyString())).willReturn(Optional.empty());

            catchAuthException("none@example.com");

            then(passwordHasherPort).should().matches("pw", AuthCommandService.DUMMY_PASSWORD_HASH);
        }

        @Test
        @DisplayName("소셜 전용 계정(비밀번호 없음)이어도 더미 해시로 비밀번호 비교를 한 번 수행한다")
        void shouldRunDummyHashComparison_whenSocialOnlyAccount() {
            given(loadMemberCredentialsPort.findByEmail(anyString()))
                    .willReturn(Optional.of(new MemberCredentials(new MemberId(2L), null, MemberRole.MEMBER)));

            catchAuthException("social@example.com");

            then(passwordHasherPort).should().matches("pw", AuthCommandService.DUMMY_PASSWORD_HASH);
        }

        @Test
        @DisplayName("소셜 전용 계정은 더미 해시가 우연히 일치해도 로그인되지 않는다")
        void shouldRejectSocialOnlyAccount_evenIfDummyHashMatches() {
            given(loadMemberCredentialsPort.findByEmail(anyString()))
                    .willReturn(Optional.of(new MemberCredentials(new MemberId(2L), null, MemberRole.MEMBER)));
            given(passwordHasherPort.matches(anyString(), anyString())).willReturn(true);

            assertThat(catchAuthException("social@example.com").getMessage())
                    .isEqualTo("이메일 또는 비밀번호가 올바르지 않습니다");
            then(tokenStorePort).should(never()).save(any());
        }

        @Test
        @DisplayName("더미 해시는 실제 인코더와 같은 cost(10)의 유효한 BCrypt 형식이다")
        void dummyHashIsValidBcryptWithEncoderCost() {
            assertThat(AuthCommandService.DUMMY_PASSWORD_HASH)
                    .hasSize(60)
                    .matches("^\\$2[ab]\\$10\\$[./A-Za-z0-9]{53}$");
            var encoder = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder();
            assertThat(encoder.upgradeEncoding(AuthCommandService.DUMMY_PASSWORD_HASH)).isFalse();
            assertThat(encoder.matches("pw", AuthCommandService.DUMMY_PASSWORD_HASH)).isFalse();
        }

        private AuthException catchAuthException(String email) {
            return org.assertj.core.api.Assertions.catchThrowableOfType(AuthException.class,
                    () -> sut.login(new LoginCommand(email, "pw")));
        }
    }

    @Nested
    @DisplayName("로그아웃")
    class Logout {

        @Test
        @DisplayName("유효한 refresh token으로 로그아웃하면 세션이 삭제된다")
        void shouldDeleteSession_whenValidToken() {
            String refreshToken = "valid-refresh-token";

            sut.logout(new LogoutCommand(refreshToken));

            then(tokenStorePort).should().deleteByRefreshToken(refreshToken);
        }

        @Test
        @DisplayName("존재하지 않는 토큰으로 로그아웃해도 예외 없이 완료된다")
        void shouldCompleteGracefully_whenTokenNotFound() {
            String unknownToken = "unknown-token";

            // deleteByRefreshToken은 없는 토큰을 조용히 무시한다 (이미 로그아웃된 상태)
            assertThatCode(() -> sut.logout(new LogoutCommand(unknownToken)))
                    .doesNotThrowAnyException();
            then(tokenStorePort).should().deleteByRefreshToken(unknownToken);
        }
    }

    @Nested
    @DisplayName("토큰 재발급")
    class Refresh {

        private AuthSession stubSession(String presentedToken) {
            AuthSession session = AuthSession.create(new MemberId(1L), presentedToken,
                    Instant.now().plus(7, ChronoUnit.DAYS));
            given(tokenStorePort.findByRefreshToken(presentedToken)).willReturn(Optional.of(session));
            given(jwtTokenProvider.generateRefreshToken()).willReturn("new-refresh-token");
            return session;
        }

        @Test
        @DisplayName("유효한 refresh token으로 재발급하면 제출 토큰 기준으로 rotate 하고 새 토큰 쌍을 반환한다")
        void shouldReturnNewTokenPair_whenValidToken() {
            MemberId memberId = new MemberId(1L);
            stubSession("old-refresh-token");
            given(tokenStorePort.rotate(any(AuthSession.class), eq("old-refresh-token")))
                    .willReturn(RefreshRotationOutcome.ROTATED);
            given(jwtTokenProvider.generateAccessToken(eq(memberId), any(MemberRole.class), isNull())).willReturn("new-access-token");

            Instant before = Instant.now();
            TokenPairResult result = sut.refresh(new RefreshTokenCommand("old-refresh-token"));

            assertThat(result.accessToken()).isEqualTo("new-access-token");
            assertThat(result.refreshToken()).isEqualTo("new-refresh-token");
            ArgumentCaptor<AuthSession> rotated = ArgumentCaptor.forClass(AuthSession.class);
            then(tokenStorePort).should().rotate(rotated.capture(), eq("old-refresh-token"));
            assertThat(rotated.getValue().getRefreshToken()).isEqualTo("new-refresh-token");
            assertExpiresAfterConfiguredTtl(rotated.getValue(), before);
            then(tokenStorePort).should(never()).save(any(AuthSession.class));
        }

        @Test
        @DisplayName("동시 재발급 경합에서 진 요청은 409(AUTH_CONFLICT)로 종료되고 access token을 발급하지 않는다")
        void shouldThrowConflict_whenConcurrentRotation() {
            stubSession("old-refresh-token");
            given(tokenStorePort.rotate(any(AuthSession.class), eq("old-refresh-token")))
                    .willReturn(RefreshRotationOutcome.CONCURRENT);

            assertThatThrownBy(() -> sut.refresh(new RefreshTokenCommand("old-refresh-token")))
                    .isInstanceOf(AuthException.class)
                    .extracting(e -> ((AuthException) e).getErrorType())
                    .isEqualTo(AuthException.ErrorType.CONFLICT);
            then(jwtTokenProvider).should(never()).generateAccessToken(any(), any(), any());
        }

        @Test
        @DisplayName("유예 시간 이후 직전 토큰 재사용은 401 — 세션은 폐기하지 않는다(감지·로그 단계)")
        void shouldThrowUnauthorized_whenReuseDetected() {
            stubSession("old-refresh-token");
            given(tokenStorePort.rotate(any(AuthSession.class), eq("old-refresh-token")))
                    .willReturn(RefreshRotationOutcome.REUSED);

            assertThatThrownBy(() -> sut.refresh(new RefreshTokenCommand("old-refresh-token")))
                    .isInstanceOf(AuthException.class)
                    .extracting(e -> ((AuthException) e).getErrorType())
                    .isEqualTo(AuthException.ErrorType.UNAUTHORIZED);
            then(tokenStorePort).should(never()).delete(any());
            then(tokenStorePort).should(never()).deleteByRefreshToken(anyString());
        }

        @Test
        @DisplayName("재사용 시 세션 폐기를 켜면 401 과 함께 그 세션을 지운다(B안)")
        void shouldRevokeSession_whenReuseDetectedAndRevokeEnabled() {
            sut = newService(true);
            stubSession("old-refresh-token");
            given(tokenStorePort.rotate(any(AuthSession.class), eq("old-refresh-token")))
                    .willReturn(RefreshRotationOutcome.REUSED);

            assertThatThrownBy(() -> sut.refresh(new RefreshTokenCommand("old-refresh-token")))
                    .isInstanceOf(AuthException.class)
                    .extracting(e -> ((AuthException) e).getErrorType())
                    .isEqualTo(AuthException.ErrorType.UNAUTHORIZED);
            then(tokenStorePort).should().deleteByRefreshToken("old-refresh-token");
            then(tokenStorePort).should(never()).delete(any());
        }

        @Test
        @DisplayName("재사용 시 세션 폐기를 켜도 동시 경합(409)에서는 세션을 지우지 않는다")
        void shouldNotRevokeSession_whenConcurrentEvenIfRevokeEnabled() {
            sut = newService(true);
            stubSession("old-refresh-token");
            given(tokenStorePort.rotate(any(AuthSession.class), eq("old-refresh-token")))
                    .willReturn(RefreshRotationOutcome.CONCURRENT);

            assertThatThrownBy(() -> sut.refresh(new RefreshTokenCommand("old-refresh-token")))
                    .extracting(e -> ((AuthException) e).getErrorType())
                    .isEqualTo(AuthException.ErrorType.CONFLICT);
            then(tokenStorePort).should(never()).deleteByRefreshToken(anyString());
        }

        @Test
        @DisplayName("원자 구간에서 INVALID(로그아웃 경합·구세대 토큰)이면 401")
        void shouldThrowUnauthorized_whenRotationInvalid() {
            stubSession("old-refresh-token");
            given(tokenStorePort.rotate(any(AuthSession.class), eq("old-refresh-token")))
                    .willReturn(RefreshRotationOutcome.INVALID);

            assertThatThrownBy(() -> sut.refresh(new RefreshTokenCommand("old-refresh-token")))
                    .isInstanceOf(AuthException.class)
                    .hasMessageContaining("유효하지 않은 리프레시 토큰입니다");
            then(jwtTokenProvider).should(never()).generateAccessToken(any(), any(), any());
        }

        @Test
        @DisplayName("만료된 세션으로 재발급하면 예외가 발생한다")
        void shouldThrow_whenSessionExpired() {
            MemberId memberId = new MemberId(1L);
            String refreshToken = "old-token";
            AuthSession session = AuthSession.restore(AuthSessionId.generate(), memberId, refreshToken,
                    Instant.now().plus(7, ChronoUnit.DAYS), true); // revoked 상태로 복원

            given(tokenStorePort.findByRefreshToken(refreshToken)).willReturn(Optional.of(session));

            assertThatThrownBy(() -> sut.refresh(new RefreshTokenCommand(refreshToken)))
                    .isInstanceOf(AuthException.class)
                    .hasMessageContaining("만료되었거나 유효하지 않은 세션입니다");
        }

        @Test
        @DisplayName("존재하지 않는 토큰으로 재발급하면 예외가 발생한다")
        void shouldThrow_whenTokenNotFound() {
            given(tokenStorePort.findByRefreshToken(anyString())).willReturn(Optional.empty());

            assertThatThrownBy(() -> sut.refresh(new RefreshTokenCommand("unknown-token")))
                    .isInstanceOf(AuthException.class)
                    .hasMessageContaining("유효하지 않은 리프레시 토큰입니다");
        }
    }
}
