package com.example.linelogin.line;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;

import org.junit.jupiter.api.Test;

import com.example.linelogin.config.LineProperties;
import com.example.linelogin.session.LineProfile;

class LineLoginModelTest {

	@Test
	void authorizationUriUsesTheAuthorizationCodeParameters() {
		LineAuthorization authorization = new LineAuthorization(
				new LineProperties("1234567890", "secret", "http://localhost:3847/auth/line/callback"));

		URI uri = authorization.authorizationUri("state-value", "nonce-value");

		assertThat(uri).hasToString("https://access.line.me/oauth2/v2.1/authorize?response_type=code&client_id=1234567890&redirect_uri=http%3A%2F%2Flocalhost%3A3847%2Fauth%2Fline%2Fcallback&state=state-value&scope=profile%20openid&nonce=nonce-value");
	}

	@Test
	void blankPropertiesAreNotConfigured() {
		assertThat(new LineProperties("  ", null, "  ").configured()).isFalse();
		assertThat(new LineProperties("id", "secret", null).redirectUri())
				.isEqualTo("http://localhost:3847/auth/line/callback");
	}

	@Test
	void profileHidesNonHttpsPicturesAndKeepsTheFirstCharacter() {
		LineProfile profile = new LineProfile("U1", " みか ", "http://example.com/a.png", " ");

		assertThat(profile.safePicture()).isNull();
		assertThat(profile.initial()).isEqualTo("み");
		assertThat(profile.hasStatusMessage()).isFalse();
		assertThat(new TokenSet("access", "id").toString()).doesNotContain("access");
	}

}
