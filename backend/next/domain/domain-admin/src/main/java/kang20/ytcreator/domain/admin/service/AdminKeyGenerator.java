package kang20.ytcreator.domain.admin.service;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

@Component
public class AdminKeyGenerator {

	public static final String PREFIX = "ytca_";

	static final int RANDOM_LENGTH = 43;

	private static final String ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";

	private final SecureRandom secureRandom = new SecureRandom();

	public String generate() {
		StringBuilder key = new StringBuilder(PREFIX.length() + RANDOM_LENGTH).append(PREFIX);
		for (int i = 0; i < RANDOM_LENGTH; i++) {
			key.append(ALPHABET.charAt(secureRandom.nextInt(ALPHABET.length())));
		}
		return key.toString();
	}
}
