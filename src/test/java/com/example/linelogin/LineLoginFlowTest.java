package com.example.linelogin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.example.linelogin.line.LineClient;
import com.example.linelogin.line.LineLoginException;
import com.example.linelogin.line.TokenSet;
import com.example.linelogin.session.LineProfile;
import com.example.linelogin.session.PendingLogin;
import com.example.linelogin.session.SessionKeys;

@SpringBootTest(properties = {
		"line.channel-id=1234567890",
		"line.channel-secret=super-secret-value",
		"line.redirect-uri=http://localhost:3847/auth/line/callback"
})
@AutoConfigureMockMvc
class LineLoginFlowTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private LineClient lineClient;

	@Test
	void loginPageOffersLineAndHidesSetup() throws Exception {
		mockMvc.perform(get("/"))
				.andExpect(status().isOk())
				.andExpect(content().string(Matchers.containsString("href=\"/auth/line\"")))
				.andExpect(content().string(Matchers.not(Matchers.containsString("Channel not connected"))));
	}

	@Test
	void startRedirectsToLineWithoutTheChannelSecret() throws Exception {
		MvcResult start = mockMvc.perform(get("/auth/line"))
				.andExpect(status().isFound())
				.andReturn();

		String location = start.getResponse().getHeader("Location");
		MockHttpSession session = (MockHttpSession) start.getRequest().getSession(false);
		PendingLogin pending = (PendingLogin) session.getAttribute(SessionKeys.PENDING);

		assertThat(location).startsWith("https://access.line.me/oauth2/v2.1/authorize?");
		assertThat(location).contains("response_type=code");
		assertThat(location).contains("client_id=1234567890");
		assertThat(location).contains("redirect_uri=http%3A%2F%2Flocalhost%3A3847%2Fauth%2Fline%2Fcallback");
		assertThat(location).contains("scope=profile%20openid");
		assertThat(location).contains("state=" + pending.state());
		assertThat(location).contains("nonce=" + pending.nonce());
		assertThat(location).doesNotContain("super-secret-value");
		verifyNoInteractions(lineClient);
	}

	@Test
	void callbackRejectsAStateThatDoesNotMatchTheSession() throws Exception {
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PENDING, new PendingLogin("expected", "nonce", System.currentTimeMillis()));

		mockMvc.perform(get("/auth/line/callback").param("code", "auth-code").param("state", "other").session(session))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/?error=state_mismatch"));

		verifyNoInteractions(lineClient);
	}

	@Test
	void callbackRejectsAnExpiredLogin() throws Exception {
		long created = System.currentTimeMillis() - Duration.ofMinutes(11).toMillis();
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PENDING, new PendingLogin("expected", "nonce", created));

		mockMvc.perform(get("/auth/line/callback").param("code", "auth-code").param("state", "expected").session(session))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/?error=expired"));

		verifyNoInteractions(lineClient);
	}

	@Test
	void cancelledConsentReturnsToLogin() throws Exception {
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PENDING, new PendingLogin("expected", "nonce", System.currentTimeMillis()));

		mockMvc.perform(get("/auth/line/callback").param("error", "access_denied").param("state", "expected").session(session))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/?error=access_denied"));

		verifyNoInteractions(lineClient);
	}

	@Test
	void tokenFailureDoesNotOpenTheWelcomePage() throws Exception {
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PENDING, new PendingLogin("expected", "nonce", System.currentTimeMillis()));
		when(lineClient.exchange("auth-code")).thenThrow(new LineLoginException("token_exchange"));

		mockMvc.perform(get("/auth/line/callback").param("code", "auth-code").param("state", "expected").session(session))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/?error=token_exchange"));

		mockMvc.perform(get("/welcome").session(session))
				.andExpect(redirectedUrl("/"));
	}

	@Test
	void successfulLoginShowsTheProfileAndLogoutClearsIt() throws Exception {
		MvcResult start = mockMvc.perform(get("/auth/line")).andExpect(status().isFound()).andReturn();
		MockHttpSession session = (MockHttpSession) start.getRequest().getSession(false);
		PendingLogin pending = (PendingLogin) session.getAttribute(SessionKeys.PENDING);
		String sessionIdBeforeLogin = session.getId();
		when(lineClient.exchange("auth-code")).thenReturn(new TokenSet("access-token", "id-token"));
		when(lineClient.profile("access-token")).thenReturn(
				new LineProfile("U123", "Mika", "https://profile.line-scdn.net/a.jpg", "Walking home"));

		MvcResult callback = mockMvc.perform(get("/auth/line/callback")
				.param("code", "auth-code")
				.param("state", pending.state())
				.session(session))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/welcome"))
				.andReturn();

		verify(lineClient).verify("id-token", pending.nonce());
		MockHttpSession signedIn = (MockHttpSession) callback.getRequest().getSession(false);
		assertThat(signedIn.getId()).isNotEqualTo(sessionIdBeforeLogin);

		mockMvc.perform(get("/welcome").session(signedIn))
				.andExpect(status().isOk())
				.andExpect(content().string(Matchers.containsString("Mika")))
				.andExpect(content().string(Matchers.containsString("U123")))
				.andExpect(content().string(Matchers.containsString("Walking home")))
				.andExpect(content().string(Matchers.containsString("https://profile.line-scdn.net/a.jpg")));

		mockMvc.perform(post("/logout").session(signedIn))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/"));
		assertThat(signedIn.isInvalid()).isTrue();
	}

	@Test
	void welcomePageIgnoresAnInsecurePictureUrl() throws Exception {
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(SessionKeys.PROFILE, new LineProfile("U9", "No Photo", "http://example.com/a.jpg", " "));

		mockMvc.perform(get("/welcome").session(session))
				.andExpect(status().isOk())
				.andExpect(content().string(Matchers.containsString("No Photo")))
				.andExpect(content().string(Matchers.containsString("No status message")))
				.andExpect(content().string(Matchers.not(Matchers.containsString("http://example.com"))));
	}

}
