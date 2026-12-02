package com.example.linelogin.web;

import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.example.linelogin.config.LineProperties;
import com.example.linelogin.session.LineProfile;
import com.example.linelogin.session.SessionKeys;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@Controller
public class PageController {

	static final Map<String, String> ERRORS = Map.of(
			"not_configured", "Add your LINE channel ID and channel secret, then restart the app.",
			"access_denied", "LINE login was cancelled before access was granted.",
			"state_mismatch", "The login attempt did not match this browser session. Start again from this page.",
			"expired", "That login attempt expired. Start again from this page.",
			"missing_code", "LINE did not return an authorization code. Start again from this page.",
			"token_exchange", "LINE did not accept the authorization code. Check that the callback URL matches the channel settings exactly.",
			"verify_failed", "LINE could not verify the sign-in. Start again from this page.",
			"profile_failed", "LINE signed you in, but the profile could not be loaded. Start again from this page.",
			"line_error", "LINE could not complete sign-in. Start again from this page.");

	private final LineProperties properties;

	public PageController(LineProperties properties) {
		this.properties = properties;
	}

	@GetMapping("/")
	public String login(@RequestParam(name = "error", required = false) String error, HttpServletRequest request,
			Model model) {
		model.addAttribute("configured", properties.configured());
		model.addAttribute("redirectUri", properties.redirectUri());
		model.addAttribute("errorMessage", error == null ? null : ERRORS.get(error));
		model.addAttribute("signedIn", profile(request) != null);
		return "login";
	}

	@GetMapping("/welcome")
	public String welcome(HttpServletRequest request, Model model) {
		LineProfile profile = profile(request);
		if (profile == null) {
			return "redirect:/";
		}
		model.addAttribute("profile", profile);
		return "welcome";
	}

	private static LineProfile profile(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session == null) {
			return null;
		}
		Object value = session.getAttribute(SessionKeys.PROFILE);
		return value instanceof LineProfile profile ? profile : null;
	}

}
