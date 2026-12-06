package kang20.ytcreator.domain.admin.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.stereotype.Component;

@Component
public class AdminKeyHasher {

	private static final String HASH_ALGORITHM = "SHA-256";

	private static final HexFormat HEX = HexFormat.of();

	public String hash(String key) {
		try {
			MessageDigest digest = MessageDigest.getInstance(HASH_ALGORITHM);
			return HEX.formatHex(digest.digest(key.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(HASH_ALGORITHM + " 알고리즘을 찾을 수 없다", e);
		}
	}

	public boolean matches(String key, String storedHash) {
		return MessageDigest.isEqual(
			hash(key).getBytes(StandardCharsets.US_ASCII), storedHash.getBytes(StandardCharsets.US_ASCII));
	}
}
