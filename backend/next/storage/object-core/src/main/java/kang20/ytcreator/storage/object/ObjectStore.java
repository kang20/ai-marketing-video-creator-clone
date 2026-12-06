package kang20.ytcreator.storage.object;

public interface ObjectStore {

	boolean exists(String key);

	String signedUrl(String key, ObjectAccess access);
}
