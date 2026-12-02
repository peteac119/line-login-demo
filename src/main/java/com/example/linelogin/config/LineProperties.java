package com.example.linelogin.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "line")
public record LineProperties(String channelId, String channelSecret, String redirectUri) {

	public LineProperties {
		channelId = channelId == null ? "" : channelId.trim();
		channelSecret = channelSecret == null ? "" : channelSecret.trim();
		redirectUri = redirectUri == null || redirectUri.isBlank()
				? "http://localhost:3847/auth/line/callback"
				: redirectUri.trim();
	}

	public boolean configured() {
		return !channelId.isBlank() && !channelSecret.isBlank() && !redirectUri.isBlank();
	}

}
