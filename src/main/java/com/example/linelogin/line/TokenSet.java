package com.example.linelogin.line;

public record TokenSet(String accessToken, String idToken) {

	@Override
	public String toString() {
		return "TokenSet[redacted]";
	}

}
