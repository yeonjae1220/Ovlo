package me.yeonjae.ovlo.adapter.out.oauth;

import com.fasterxml.jackson.annotation.JsonProperty;
import me.yeonjae.ovlo.application.dto.result.GoogleUserProfile;
import me.yeonjae.ovlo.application.port.out.oauth.GoogleOAuthPort;
import me.yeonjae.ovlo.domain.auth.exception.AuthException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Component
public class GoogleOAuthAdapter implements GoogleOAuthPort {

    private final RestClient restClient;
    private final String clientId;
    private final String clientSecret;
    private final String tokenUri;
    private final String userinfoUri;

    @Autowired
    public GoogleOAuthAdapter(@Value("${google.oauth2.client-id}") String clientId,
                              @Value("${google.oauth2.client-secret}") String clientSecret,
                              @Value("${google.oauth2.token-uri}") String tokenUri,
                              @Value("${google.oauth2.userinfo-uri}") String userinfoUri) {
        this(RestClient.builder(), clientId, clientSecret, tokenUri, userinfoUri);
    }

    // 테스트 전용 — MockRestServiceServer 를 RestClient.Builder 에 묶어 HTTP 를 검증한다
    GoogleOAuthAdapter(RestClient.Builder restClientBuilder, String clientId, String clientSecret,
                       String tokenUri, String userinfoUri) {
        this.restClient = restClientBuilder.build();
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.tokenUri = tokenUri;
        this.userinfoUri = userinfoUri;
    }

    @Override
    public GoogleUserProfile getUserProfile(String authCode, String redirectUri) {
        try {
            GoogleTokenResponse tokenResponse = exchangeAuthCode(authCode, redirectUri);
            GoogleUserInfoResponse userInfo = fetchUserInfo(tokenResponse.accessToken());
            return new GoogleUserProfile(userInfo.email(), userInfo.name(), userInfo.picture(), userInfo.sub());
        } catch (RestClientResponseException e) {
            throw new AuthException("Google 인증에 실패했습니다. 코드를 확인해 주세요");
        }
    }

    private GoogleTokenResponse exchangeAuthCode(String authCode, String redirectUri) {
        // 문자열로 이어 붙이면 인가 코드·redirect_uri 의 '&'·'+'·'=' 가 파라미터를 깨뜨린다 — 폼 인코딩에 맡긴다
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("code", authCode);
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        form.add("redirect_uri", redirectUri);
        form.add("grant_type", "authorization_code");

        return restClient.post()
                .uri(tokenUri)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(GoogleTokenResponse.class);
    }

    private GoogleUserInfoResponse fetchUserInfo(String accessToken) {
        return restClient.get()
                .uri(userinfoUri)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .body(GoogleUserInfoResponse.class);
    }

    private record GoogleTokenResponse(
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("token_type") String tokenType
    ) {}

    private record GoogleUserInfoResponse(
            String email,
            String name,
            String picture,
            String sub
    ) {}
}
