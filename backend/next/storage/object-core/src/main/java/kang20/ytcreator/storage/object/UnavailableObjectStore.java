package kang20.ytcreator.storage.object;

public class UnavailableObjectStore implements ObjectStore {

	@Override
	public boolean exists(String key) {
		throw new UnsupportedOperationException("저장소 연동이 꺼져 있다 — 실물을 확인할 수 없다");
	}

	@Override
	public String signedUrl(String key, ObjectAccess access) {
		throw new UnsupportedOperationException("저장소 연동이 꺼져 있다 — 링크를 만들 수 없다");
	}
}
