package kang20.ytcreator.storage.db;

public final class EnumColumns {

	private EnumColumns() {
	}

	public static <E extends Enum<E>> E valueOf(Class<E> type, String column) {
		return column == null ? null : Enum.valueOf(type, column);
	}
}
