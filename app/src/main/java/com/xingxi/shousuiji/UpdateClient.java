package com.xingxi.shousuiji;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Fetches the public release feed and downloads a verified update APK. */
final class UpdateClient {
    static final String[] LATEST_URLS = {
            "https://api.github.com/repos/xingxiws/quicknote/contents/latest.json?ref=main",
            "https://cdn.jsdelivr.net/gh/xingxiws/quicknote@main/latest.json",
            "https://raw.githubusercontent.com/xingxiws/quicknote/main/latest.json"
    };

    interface Progress {
        void onProgress(long done, long total);
    }

    private UpdateClient() {
    }

    static JSONObject fetchLatest() throws Exception {
        Exception last = null;
        for (String url : LATEST_URLS) {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                c.setRequestProperty("User-Agent", "QuickNote/1.9");
                c.setRequestProperty("Accept", "application/vnd.github.raw");
                int code = c.getResponseCode();
                if (code < 200 || code >= 300) {
                    throw new java.io.IOException("HTTP " + code);
                }
                try (InputStream in = c.getInputStream()) {
                    return new JSONObject(readAll(in));
                }
            } catch (Exception e) {
                last = e;
            } finally {
                if (c != null) c.disconnect();
            }
        }
        throw last == null ? new java.io.IOException("网络请求失败") : last;
    }

    private static String readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    static String fileSha256(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new java.io.FileInputStream(file)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) digest.update(buf, 0, n);
        }
        StringBuilder hex = new StringBuilder();
        for (byte b : digest.digest()) hex.append(String.format("%02x", b));
        return hex.toString();
    }

    static void download(String urlText, File target, String expectedSha256,
                         Progress progress, final boolean[] cancelled) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(urlText).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", "QuickNote/1.9");
        c.setInstanceFollowRedirects(true);
        try {
            int code = c.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new java.io.IOException("HTTP " + code);
            }
            long total = c.getContentLengthLong();
            long done = 0;
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream in = c.getInputStream();
                 FileOutputStream out = new FileOutputStream(target)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) != -1) {
                    if (cancelled != null && cancelled[0]) {
                        out.flush();
                        target.delete();
                        throw new InterruptedException("cancelled");
                    }
                    out.write(buf, 0, n);
                    digest.update(buf, 0, n);
                    done += n;
                    if (progress != null) progress.onProgress(done, total);
                }
            }
            if (expectedSha256 != null && !expectedSha256.isEmpty()) {
                StringBuilder hex = new StringBuilder();
                for (byte b : digest.digest()) hex.append(String.format("%02x", b));
                if (!expectedSha256.equalsIgnoreCase(hex.toString())) {
                    target.delete();
                    throw new java.io.IOException("APK 校验失败");
                }
            }
        } finally {
            c.disconnect();
        }
    }
}
