package com.example.linelogin.line;

import java.net.URI;
import java.nio.charset.StandardCharsets;

import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

import com.example.linelogin.config.LineProperties;

@Component
public class LineAuthorization {

	private final LineProperties properties;

	public LineAuthorization(LineProperties properties) {
		this.properties = properties;
	}

	public URI authorizationUri(String state, String nonce) {
		return UriComponentsBuilder.fromUriString(LineEndpoints.AUTHORIZE)
				.queryParam("response_type", "code")
				.queryParam("client_id", encode(properties.channelId()))
				.queryParam("redirect_uri", encode(properties.redirectUri()))
				.queryParam("state", encode(state))
				.queryParam("scope", encode("profile openid"))
				.queryParam("nonce", encode(nonce))
				.build(true)
				.toUri();
	}

	private static String encode(String value) {
		return UriUtils.encode(value, StandardCharsets.UTF_8);
	}

}
