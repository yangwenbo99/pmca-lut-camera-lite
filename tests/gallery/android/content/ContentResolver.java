package android.content;
import android.database.Cursor;
import android.net.Uri;
public final class ContentResolver {
    public Cursor cursor;public int calls;public String selection,order;public String[] projection;
    public Cursor query(Uri uri,String[] projection,String selection,String[] args,String order){
        calls++;this.projection=projection;this.selection=selection;this.order=order;return cursor;
    }
}
