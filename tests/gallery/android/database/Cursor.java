package android.database;
public interface Cursor {
    boolean moveToFirst();boolean moveToNext();String getString(int column);int getInt(int column);long getLong(int column);void close();
}
