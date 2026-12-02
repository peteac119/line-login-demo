package com.example.linelogin;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
		"line.channel-id=",
		"line.channel-secret="
})
@AutoConfigureMockMvc
class LoginPageTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void loginPageExplainsMissingChannel() throws Exception {
		mockMvc.perform(get("/"))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString("Log in with LINE")))
				.andExpect(content().string(org.hamcrest.Matchers.containsString("Channel not connected")))
				.andExpect(content().string(org.hamcrest.Matchers.containsString("http://localhost:3847/auth/line/callback")))
				.andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("href=\"/auth/line\""))));
	}

	@Test
	void knownErrorIsShownAndUnknownErrorIsNotEchoed() throws Exception {
		mockMvc.perform(get("/").param("error", "state_mismatch"))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString("did not match this browser session")));

		mockMvc.perform(get("/").param("error", "<script>alert(1)</script>"))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("alert(1)"))));
	}

	@Test
	void welcomeAndLoginRequireAChannelOrSession() throws Exception {
		mockMvc.perform(get("/welcome"))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/"));

		mockMvc.perform(get("/auth/line"))
				.andExpect(status().isFound())
				.andExpect(redirectedUrl("/?error=not_configured"));
	}

}
