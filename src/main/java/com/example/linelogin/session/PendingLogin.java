package com.example.linelogin.session;

import java.io.Serializable;
import java.time.Duration;

public record PendingLogin(String state, String nonce, long createdAtEpochMs) implements Serializable {

	public static final Duration LIFETIME = Duration.ofMinutes(10);

	public boolean expired() {
		return System.currentTimeMillis() - createdAtEpochMs > LIFETIME.toMillis();
	}

}
