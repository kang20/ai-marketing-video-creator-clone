package kang20.ytcreator.storage.redis;

import java.util.Map;

@FunctionalInterface
public interface RedisStreamHandler {

	void handle(String messageId, Map<String, String> fields);
}
