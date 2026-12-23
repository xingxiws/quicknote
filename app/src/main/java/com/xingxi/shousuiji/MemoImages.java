package com.xingxi.shousuiji;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Stores memo images as compressed files in the app's private directory. */
final class MemoImages {
    private static final String DIR = "memo_images";
    private static final int MAX_SIDE = 1600;
    private static final int JPEG_QUALITY = 86;
    private static final long MAX_SOURCE_BYTES = 80L * 1024 * 1024;

    static final class Incoming {
        String name;
        int width;
        int height;

        Incoming(String name, int width, int height) {
            this.name = name;
            this.width = width;
            this.height = height;
        }
    }

    private MemoImages() {
    }

    static File dir(Context c) {
        File d = new File(c.getFilesDir(), DIR);
        if (!d.exists()) d.mkdirs();
        return d;
    }

    static File file(Context c, String name) {
        if (name == null || name.isEmpty()) return null;
        if (name.contains("/") || name.contains("\\") || name.contains("..")) return null;
        return new File(dir(c), name);
    }

    static Incoming importFromUri(Context c, Uri uri) throws IOException {
        File temp = File.createTempFile("memo-src-", ".bin", c.getCacheDir());
        try {
            copyLimited(c, uri, temp);
            return importFile(c, temp);
        } finally {
            if (temp.exists()) temp.delete();
        }
    }

    static Incoming importFile(Context c, File source) throws IOException {
        Bitmap bitmap = null;
        try {
            if (source == null || !source.exists() || source.length() <= 0) {
                throw new IOException(L10n.tr("这张图片无法读取"));
            }
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(source.getAbsolutePath(), bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                throw new IOException(L10n.tr("这张图片无法读取"));
            }

            int orientation = ExifInterface.ORIENTATION_NORMAL;
            try {
                orientation = new ExifInterface(source.getAbsolutePath()).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            } catch (Exception ignored) {
            }

            int sample = 1;
            int maxSide = Math.max(bounds.outWidth, bounds.outHeight);
            while (maxSide / sample > MAX_SIDE * 2) sample *= 2;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            bitmap = BitmapFactory.decodeFile(source.getAbsolutePath(), opts);
            if (bitmap == null) throw new IOException(L10n.tr("这张图片无法读取"));

            bitmap = rotate(bitmap, orientation);
            bitmap = scaleToMax(bitmap, MAX_SIDE);

            String name = "img_" + System.currentTimeMillis() + "_"
                    + UUID.randomUUID().toString().substring(0, 8) + ".jpg";
            File out = new File(dir(c), name);
            FileOutputStream fos = null;
            try {
                fos = new FileOutputStream(out);
                bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos);
                fos.flush();
            } finally {
                if (fos != null) {
                    try {
                        fos.close();
                    } catch (IOException ignored) {
                    }
                }
            }
            return new Incoming(name, bitmap.getWidth(), bitmap.getHeight());
        } catch (Exception e) {
            if (e instanceof IOException) throw (IOException) e;
            throw new IOException(L10n.tr("图片处理失败"), e);
        } finally {
            if (bitmap != null) bitmap.recycle();
        }
    }

    static File newCameraFile(Context c) throws IOException {
        File dir = MemoCameraProvider.cameraDir(c);
        File file = new File(dir, "camera_" + System.currentTimeMillis() + "_"
                + UUID.randomUUID().toString().substring(0, 8) + ".jpg");
        if (!file.createNewFile()) throw new IOException(L10n.tr("无法创建拍照临时文件"));
        return file;
    }

    static Incoming saveBitmap(Context c, Bitmap source) throws IOException {
        if (source == null || source.getWidth() <= 0 || source.getHeight() <= 0) {
            throw new IOException(L10n.tr("图片无法保存"));
        }
        Bitmap bitmap = source;
        if (Math.max(source.getWidth(), source.getHeight()) > MAX_SIDE) {
            bitmap = scaleToMax(source, MAX_SIDE);
        }
        String name = "img_" + System.currentTimeMillis() + "_"
                + UUID.randomUUID().toString().substring(0, 8) + ".jpg";
        File out = new File(dir(c), name);
        FileOutputStream fos = null;
        try {
            fos = new FileOutputStream(out);
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)) {
                throw new IOException(L10n.tr("图片保存失败"));
            }
            fos.flush();
            return new Incoming(name, bitmap.getWidth(), bitmap.getHeight());
        } finally {
            if (fos != null) {
                try {
                    fos.close();
                } catch (IOException ignored) {
                }
            }
            if (bitmap != source) bitmap.recycle();
        }
    }

    static Bitmap load(Context c, String name, int maxSide) {
        File f = file(c, name);
        if (f == null || !f.exists()) return null;
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getAbsolutePath(), bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
        int sample = 1;
        int longest = Math.max(bounds.outWidth, bounds.outHeight);
        while (longest / sample > maxSide * 2) sample *= 2;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.RGB_565;
        try {
            Bitmap bitmap = BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
            if (bitmap == null) return null;
            if (Math.max(bitmap.getWidth(), bitmap.getHeight()) > maxSide) {
                return scaleToMax(bitmap, maxSide);
            }
            return bitmap;
        } catch (OutOfMemoryError e) {
            return null;
        }
    }

    static void delete(Context c, String name) {
        File f = file(c, name);
        if (f != null) f.delete();
    }

    static void deleteBlocks(Context c, List<MemoDoc.Block> blocks) {
        if (c == null || blocks == null) return;
        for (String name : MemoDoc.imageFiles(blocks)) delete(c, name);
    }

    static boolean isSafeName(String name) {
        return name != null && !name.isEmpty() && !name.contains("/")
                && !name.contains("\\") && !name.contains("..");
    }

    static File newImportDir(Context c) {
        cleanupImportTemps(c);
        File dir = new File(c.getCacheDir(), "memo_import_" + System.currentTimeMillis()
                + "_" + UUID.randomUUID().toString().substring(0, 6));
        File images = new File(dir, "images");
        images.mkdirs();
        return dir;
    }

    static void cleanupImportTemps(Context c) {
        File[] children = c.getCacheDir().listFiles();
        if (children == null) return;
        for (File child : children) {
            if (child.getName().startsWith("memo_import_")) deleteTree(child);
        }
    }

    static void cleanupTemps(Context c) {
        if (c == null) return;
        File[] children = c.getCacheDir().listFiles();
        if (children == null) return;
        for (File child : children) {
            String name = child.getName();
            if (name.startsWith("memo-src-")
                    || name.startsWith("memo_import_")
                    || name.startsWith("memo-thumb")
                    || "memo_camera".equals(name)
                    || "memo_thumbs".equals(name)) {
                deleteTree(child);
            }
        }
    }

    static void cleanupOrphans(Context c, NoteDb db) {
        if (c == null || db == null) return;
        Set<String> used = new HashSet<>();
        for (NoteDb.Memo memo : db.listMemos()) {
            List<MemoDoc.Block> blocks = MemoDoc.parse(memo.blocks, memo.text);
            used.addAll(MemoDoc.imageFiles(blocks));
        }
        File[] files = dir(c).listFiles();
        if (files == null) return;
        long now = System.currentTimeMillis();
        for (File file : files) {
            if (!file.isFile()) continue;
            if (used.contains(file.getName())) continue;
            if (now - file.lastModified() < 60_000L) continue;
            file.delete();
        }
    }

    static void cleanupAfterDelete(Context c) {
        if (c == null) return;
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            cleanupTemps(app);
            NoteDb db = new NoteDb(app);
            try {
                cleanupOrphans(app, db);
            } finally {
                db.close();
            }
        }, "memo-image-cleanup").start();
    }

    static String importBackupFile(Context c, File source) throws IOException {
        if (source == null || !source.exists() || !source.isFile()) {
            throw new IOException(L10n.tr("备份里的图片不完整"));
        }
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(source.getAbsolutePath(), bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException(L10n.tr("备份里的图片损坏"));
        }
        String name = "img_" + System.currentTimeMillis() + "_"
                + UUID.randomUUID().toString().substring(0, 8) + ".jpg";
        File out = new File(dir(c), name);
        try (InputStream in = new java.io.FileInputStream(source);
             OutputStream os = new FileOutputStream(out)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
        }
        return name;
    }

    static void deleteTree(File file) {
        if (file == null || !file.exists()) return;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) deleteTree(child);
            }
        }
        file.delete();
    }

    private static void copyLimited(Context c, Uri uri, File dest) throws IOException {
        InputStream in = c.getContentResolver().openInputStream(uri);
        if (in == null) throw new IOException(L10n.tr("打不开图片"));
        try (InputStream input = in; OutputStream out = new FileOutputStream(dest)) {
            byte[] buf = new byte[8192];
            long total = 0;
            int n;
            while ((n = input.read(buf)) > 0) {
                total += n;
                if (total > MAX_SOURCE_BYTES) throw new IOException(L10n.tr("图片太大"));
                out.write(buf, 0, n);
            }
        }
    }

    private static Bitmap rotate(Bitmap src, int orientation) {
        Matrix m = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
                m.setScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_180:
                m.setRotate(180f);
                break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL:
                m.setScale(1f, -1f);
                break;
            case ExifInterface.ORIENTATION_TRANSPOSE:
                m.setRotate(90f);
                m.postScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_90:
                m.setRotate(90f);
                break;
            case ExifInterface.ORIENTATION_TRANSVERSE:
                m.setRotate(-90f);
                m.postScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_270:
                m.setRotate(270f);
                break;
            default:
                return src;
        }
        Bitmap out = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
        if (out != src) src.recycle();
        return out;
    }

    private static Bitmap scaleToMax(Bitmap src, int maxSide) {
        int width = src.getWidth();
        int height = src.getHeight();
        int longest = Math.max(width, height);
        if (longest <= maxSide) return src;
        float scale = maxSide / (float) longest;
        int newW = Math.max(1, Math.round(width * scale));
        int newH = Math.max(1, Math.round(height * scale));
        Bitmap out = Bitmap.createScaledBitmap(src, newW, newH, true);
        if (out != src) src.recycle();
        return out;
    }
}
