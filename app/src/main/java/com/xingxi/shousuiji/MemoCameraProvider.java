package com.xingxi.shousuiji;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;

/** Serves one temporary camera output file to the system camera app. */
public class MemoCameraProvider extends ContentProvider {
    static final String AUTHORITY = "com.xingxi.shousuiji.camera";
    private static final String DIR = "memo_camera";

    static File cameraDir(Context c) {
        File dir = new File(c.getCacheDir(), DIR);
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    static Uri uriFor(File file) {
        return new Uri.Builder()
                .scheme("content")
                .authority(AUTHORITY)
                .appendPath("image")
                .appendPath(file.getName())
                .build();
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        File file = fileFor(uri);
        if (file == null) return null;
        String[] columns = projection != null ? projection : new String[]{
                MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.SIZE};
        MatrixCursor cursor = new MatrixCursor(columns, 1);
        MatrixCursor.RowBuilder row = cursor.newRow();
        for (String column : columns) {
            if (MediaStore.MediaColumns.DISPLAY_NAME.equals(column)) {
                row.add(file.getName());
            } else if (MediaStore.MediaColumns.SIZE.equals(column)) {
                row.add(file.length());
            } else if (MediaStore.MediaColumns.DATA.equals(column)
                    || "_data".equals(column)) {
                row.add(file.getAbsolutePath());
            } else {
                row.add(null);
            }
        }
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        return "image/jpeg";
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File file = fileFor(uri);
        if (file == null) throw new FileNotFoundException(L10n.tr("照片临时文件不存在"));
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        int flags;
        if ("w".equals(mode) || "wt".equals(mode)) {
            flags = ParcelFileDescriptor.MODE_WRITE_ONLY
                    | ParcelFileDescriptor.MODE_CREATE
                    | ParcelFileDescriptor.MODE_TRUNCATE;
        } else if ("wa".equals(mode)) {
            flags = ParcelFileDescriptor.MODE_WRITE_ONLY
                    | ParcelFileDescriptor.MODE_CREATE
                    | ParcelFileDescriptor.MODE_APPEND;
        } else if ("rw".equals(mode) || "rwt".equals(mode)) {
            flags = ParcelFileDescriptor.MODE_READ_WRITE
                    | ParcelFileDescriptor.MODE_CREATE
                    | ParcelFileDescriptor.MODE_TRUNCATE;
        } else {
            flags = ParcelFileDescriptor.MODE_READ_ONLY;
        }
        return ParcelFileDescriptor.open(file, flags);
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection,
                      String[] selectionArgs) {
        return 0;
    }

    private File fileFor(Uri uri) {
        Context context = getContext();
        if (context == null || uri == null) return null;
        List<String> segments = uri.getPathSegments();
        if (segments == null || segments.size() != 2 || !"image".equals(segments.get(0))) {
            return null;
        }
        String name = segments.get(1);
        if (!MemoImages.isSafeName(name)) return null;
        File dir = cameraDir(context);
        File file = new File(dir, name);
        try {
            if (!file.getCanonicalPath().startsWith(
                    dir.getCanonicalPath() + File.separator)) {
                return null;
            }
        } catch (Exception e) {
            return null;
        }
        return file;
    }
}
