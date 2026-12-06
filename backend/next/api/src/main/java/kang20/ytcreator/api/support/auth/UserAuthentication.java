package kang20.ytcreator.api.support.auth;

import lombok.Getter;
import java.util.List;
import org.springframework.security.authentication.AbstractAuthenticationToken;

@Getter
public class UserAuthentication extends AbstractAuthenticationToken {

	private final Long userId;
	public UserAuthentication(Long userId) {
		super(List.of());
		this.userId = userId;
		setAuthenticated(true);
	}

	@Override
	public Object getCredentials() {
		return null;
	}

	@Override
	public Object getPrincipal() {
		return userId;
	}
}
