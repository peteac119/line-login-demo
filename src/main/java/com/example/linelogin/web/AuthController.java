package com.example.linelogin.web;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.example.linelogin.config.LineProperties;
import com.example.linelogin.line.LineAuthorization;
import com.example.linelogin.line.LineClient;
import com.example.linelogin.line.LineLoginException;
import com.example.linelogin.line.TokenSet;
import com.example.linelogin.session.LineProfile;
import com.example.linelogin.session.PendingLogin;
import com.example.linelogin.session.SessionKeys;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@Controller
public class AuthController {

	private static final Logger log = LoggerFactory.getLogger(AuthController.class);

	private static final Set<String> FAILURES = Set.of("token_exchange", "verify_failed", "profile_failed");

	private final LineProperties properties;

	private final LineAuthorization authorization;

	private final LineClient lineClient;

	private final SecureRandom random = new SecureRandom();

	public AuthController(LineProperties properties, LineAuthorization authorization, LineClient lineClient) {
		this.properties = properties;
		this.authorization = authorization;
		this.lineClient = lineClient;
	}

	@GetMapping("/auth/line")
	public String start(HttpServletRequest request) {
		if (!properties.configured()) {
			return "redirect:/?error=not_configured";
		}
		String state = randomToken();
		String nonce = randomToken();
		request.getSession(true)
				.setAttribute(SessionKeys.PENDING, new PendingLogin(state, nonce, System.currentTimeMillis()));
		URI uri = authorization.authorizationUri(state, nonce);
		return "redirect:" + uri.toASCIIString();
	}

	@GetMapping("/auth/line/callback")
	public String callback(@RequestParam(name = "code", required = false) String code,
			@RequestParam(name = "state", required = false) String state,
			@RequestParam(name = "error", required = false) String error, HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		PendingLogin pending = session == null ? null : (PendingLogin) session.getAttribute(SessionKeys.PENDING);
		if (pending == null || !same(pending.state(), state)) {
			return "redirect:/?error=state_mismatch";
		}
		session.removeAttribute(SessionKeys.PENDING);
		if (pending.expired()) {
			return "redirect:/?error=expired";
		}
		if (error != null && !error.isBlank()) {
			return "redirect:/?error=" + ("access_denied".equals(error) ? "access_denied" : "line_error");
		}
		if (code == null || code.isBlank()) {
			return "redirect:/?error=missing_code";
		}
		try {
			TokenSet tokens = lineClient.exchange(code);
			lineClient.verify(tokens.idToken(), pending.nonce());
			LineProfile profile = lineClient.profile(tokens.accessToken());
			request.changeSessionId();
			HttpSession fresh = request.getSession(true);
			fresh.removeAttribute(SessionKeys.PENDING);
			fresh.setAttribute(SessionKeys.PROFILE, profile);
			return "redirect:/welcome";
		}
		catch (LineLoginException exception) {
			String codeName = FAILURES.contains(exception.code()) ? exception.code() : "line_error";
			log.warn("LINE login failed: {}", codeName);
			return "redirect:/?error=" + codeName;
		}
	}

	@PostMapping("/logout")
	public String logout(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
		return "redirect:/";
	}

	private String randomToken() {
		byte[] bytes = new byte[32];
		random.nextBytes(bytes);
		return HexFormat.of().formatHex(bytes);
	}

	private static boolean same(String expected, String actual) {
		if (expected == null || actual == null) {
			return false;
		}
		return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
				actual.getBytes(StandardCharsets.UTF_8));
	}

}
