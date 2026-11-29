package me.yeonjae.ovlo.adapter.out.oauth;

import me.yeonjae.ovlo.application.dto.result.GoogleUserProfile;
import me.yeonjae.ovlo.domain.auth.exception.AuthException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GoogleOAuthAdapterTest {

    private static final String TOKEN_URI = "https://oauth2.example.test/token";
    private static final String USERINFO_URI = "https://oauth2.example.test/userinfo";

    private MockRestServiceServer server;
    private GoogleOAuthAdapter adapter;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        adapter = new GoogleOAuthAdapter(builder, "client-id", "client-secret", TOKEN_URI, USERINFO_URI);
    }

    @Test
    @DisplayName("예약 문자가 든 인가 코드도 폼 파라미터로 인코딩해 그대로 전달한다")
    void encodesFormParameters() {
        String authCode = "4/0Ab+c&grant_type=evil";
        String redirectUri = "https://ovlo.example.test/callback?x=1&y=2";
        MultiValueMap<String, String> expected = new LinkedMultiValueMap<>();
        expected.add("code", authCode);
        expected.add("client_id", "client-id");
        expected.add("client_secret", "client-secret");
        expected.add("redirect_uri", redirectUri);
        expected.add("grant_type", "authorization_code");

        server.expect(requestTo(TOKEN_URI))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().formData(expected))
                .andRespond(withSuccess("{\"access_token\":\"at-1\",\"token_type\":\"Bearer\"}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo(USERINFO_URI))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer at-1"))
                .andRespond(withSuccess(
                        "{\"email\":\"a@example.test\",\"name\":\"A\",\"picture\":\"p\",\"sub\":\"s-1\"}",
                        MediaType.APPLICATION_JSON));

        GoogleUserProfile profile = adapter.getUserProfile(authCode, redirectUri);

        assertThat(profile).isEqualTo(new GoogleUserProfile("a@example.test", "A", "p", "s-1"));
        server.verify();
    }

    @Test
    @DisplayName("Google 이 토큰 교환을 거절하면 AuthException 으로 바꾼다")
    void mapsRejectionToAuthException() {
        server.expect(requestTo(TOKEN_URI)).andRespond(withStatus(HttpStatus.BAD_REQUEST));

        assertThatThrownBy(() -> adapter.getUserProfile("bad", "https://ovlo.example.test/cb"))
                .isInstanceOf(AuthException.class);
    }
}
