package com.example.linelogin.line;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.example.linelogin.config.LineProperties;
import com.example.linelogin.session.LineProfile;

@Component
public class LineClient {

	private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() {
	};

	private final RestClient restClient;

	private final LineProperties properties;

	public LineClient(RestClient.Builder builder, LineProperties properties) {
		JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory();
		requestFactory.setReadTimeout(Duration.ofSeconds(10));
		this.restClient = builder.requestFactory(requestFactory).build();
		this.properties = properties;
	}

	public TokenSet exchange(String code) {
		MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
		form.add("grant_type", "authorization_code");
		form.add("code", code);
		form.add("redirect_uri", properties.redirectUri());
		form.add("client_id", properties.channelId());
		form.add("client_secret", properties.channelSecret());

		Map<String, Object> body = postForm(LineEndpoints.TOKEN, form, "token_exchange");
		String accessToken = stringField(body, "access_token");
		String idToken = stringField(body, "id_token");
		if (accessToken == null || idToken == null) {
			throw new LineLoginException("token_exchange");
		}
		return new TokenSet(accessToken, idToken);
	}

	public void verify(String idToken, String expectedNonce) {
		MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
		form.add("id_token", idToken);
		form.add("client_id", properties.channelId());

		Map<String, Object> body = postForm(LineEndpoints.VERIFY, form, "verify_failed");
		if (!LineEndpoints.ISSUER.equals(stringField(body, "iss"))
				|| !properties.channelId().equals(audience(body.get("aud")))
				|| !expectedNonce.equals(stringField(body, "nonce"))
				|| stringField(body, "sub") == null) {
			throw new LineLoginException("verify_failed");
		}
	}

	public LineProfile profile(String accessToken) {
		try {
			Map<String, Object> body = restClient.get()
					.uri(LineEndpoints.PROFILE)
					.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
					.accept(MediaType.APPLICATION_JSON)
					.retrieve()
					.body(MAP);
			String userId = stringField(body, "userId");
			String displayName = stringField(body, "displayName");
			if (userId == null || displayName == null) {
				throw new LineLoginException("profile_failed");
			}
			return new LineProfile(userId, displayName, stringField(body, "pictureUrl"), stringField(body, "statusMessage"));
		}
		catch (LineLoginException exception) {
			throw exception;
		}
		catch (RestClientException exception) {
			throw new LineLoginException("profile_failed");
		}
	}

	private Map<String, Object> postForm(String url, MultiValueMap<String, String> form, String errorCode) {
		try {
			Map<String, Object> body = restClient.post()
					.uri(url)
					.contentType(MediaType.APPLICATION_FORM_URLENCODED)
					.accept(MediaType.APPLICATION_JSON)
					.body(form)
					.retrieve()
					.body(MAP);
			if (body == null) {
				throw new LineLoginException(errorCode);
			}
			return body;
		}
		catch (LineLoginException exception) {
			throw exception;
		}
		catch (RestClientException exception) {
			throw new LineLoginException(errorCode);
		}
	}

	private static String audience(Object aud) {
		if (aud instanceof String value) {
			return value;
		}
		if (aud instanceof List<?> values && !values.isEmpty() && values.get(0) instanceof String value) {
			return value;
		}
		return null;
	}

	private static String stringField(Map<String, Object> body, String name) {
		if (body == null) {
			return null;
		}
		Object value = body.get(name);
		if (value instanceof String text && !text.isBlank()) {
			return text;
		}
		return null;
	}

}
