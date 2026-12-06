package kang20.ytcreator.domain.auth.service;

import kang20.ytcreator.domain.auth.model.MyInfo;
import kang20.ytcreator.model.auth.UserContext;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MyInfoService {

	private final AuthUserReader authUserReader;

	@Transactional(readOnly = true)
	public MyInfo find(UserContext user) {
		return authUserReader.findById(user.userId())
			.map(found -> new MyInfo(found.nickname(), found.registeredAt()))
			.orElseThrow(() -> new CoreException(ErrorType.UNAUTHORIZED));
	}
}
