package kang20.ytcreator.domain.auth.service;

import java.security.SecureRandom;
import java.util.List;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

@Component
public class NicknameGenerator {

	public static final int MAX_ATTEMPTS = 5;

	static final int BASE_DIGITS = 4;

	private final RandomGenerator random = new SecureRandom();

	public String generate(int attempt) {
		if (attempt < 0 || attempt >= MAX_ATTEMPTS) {
			throw new IllegalArgumentException("attempt=" + attempt);
		}
		int digits = BASE_DIGITS + attempt;
		return pick(NicknameWords.ADJECTIVES) + pick(NicknameWords.NOUNS) + number(digits);
	}

	private String pick(List<String> words) {
		return words.get(random.nextInt(words.size()));
	}

	private String number(int digits) {
		long bound = (long) Math.pow(10, digits);
		return String.format("%0" + digits + "d", random.nextLong(bound));
	}
}
