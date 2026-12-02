package com.example.linelogin.session;

import java.io.Serializable;

public record LineProfile(String userId, String displayName, String pictureUrl, String statusMessage)
		implements Serializable {

	public String safePicture() {
		if (pictureUrl != null && pictureUrl.startsWith("https://")) {
			return pictureUrl;
		}
		return null;
	}

	public String initial() {
		String name = displayName == null ? "" : displayName.trim();
		if (name.isEmpty()) {
			return "?";
		}
		int codePoint = name.codePointAt(0);
		return new String(Character.toChars(codePoint));
	}

	public boolean hasStatusMessage() {
		return statusMessage != null && !statusMessage.isBlank();
	}

}
