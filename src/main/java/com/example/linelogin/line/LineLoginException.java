package com.example.linelogin.line;

public class LineLoginException extends RuntimeException {

	private final String code;

	public LineLoginException(String code) {
		super(code);
		this.code = code;
	}

	public String code() {
		return code;
	}

}
