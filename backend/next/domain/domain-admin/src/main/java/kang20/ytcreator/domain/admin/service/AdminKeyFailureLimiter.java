package kang20.ytcreator.domain.admin.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class AdminKeyFailureLimiter {

	static final int MAX_FAILURES = 10;

	static final Duration WINDOW = Duration.ofMinutes(1);

	static final Duration BLOCK = Duration.ofMinutes(10);

	static final int MAX_TRACKED_IPS = 10_000;

	private final Map<String, FailureWindow> windows;

	private LocalDateTime lastSweep = LocalDateTime.MIN;

	public AdminKeyFailureLimiter() {
		this(MAX_TRACKED_IPS);
	}

	AdminKeyFailureLimiter(int maxTrackedIps) {
		this.windows = new LinkedHashMap<>(16, 0.75f, true) {
			@Override
			protected boolean removeEldestEntry(Map.Entry<String, FailureWindow> eldest) {
				return size() > maxTrackedIps;
			}
		};
	}

	public synchronized boolean isBlocked(String clientIp, LocalDateTime now) {
		FailureWindow window = windows.get(clientIp);
		return window != null && window.isBlocked(now);
	}

	public synchronized void recordFailure(String clientIp, LocalDateTime now) {
		if (!now.isBefore(lastSweep.plus(WINDOW))) {
			windows.values().removeIf(window -> window.isStale(now));
			lastSweep = now;
		}
		windows.computeIfAbsent(clientIp, ip -> new FailureWindow()).record(now);
	}

	private static final class FailureWindow {

		private final Deque<LocalDateTime> failures = new ArrayDeque<>();

		private LocalDateTime blockedUntil;

		void record(LocalDateTime now) {
			failures.addLast(now);
			LocalDateTime windowStart = now.minus(WINDOW);
			while (!failures.getFirst().isAfter(windowStart)) {
				failures.removeFirst();
			}
			if (failures.size() > MAX_FAILURES) {
				blockedUntil = now.plus(BLOCK);
				failures.clear();
			}
		}

		boolean isBlocked(LocalDateTime now) {
			return blockedUntil != null && now.isBefore(blockedUntil);
		}

		boolean isStale(LocalDateTime now) {
			return !isBlocked(now) && (failures.isEmpty() || !failures.getLast().isAfter(now.minus(WINDOW)));
		}
	}
}
