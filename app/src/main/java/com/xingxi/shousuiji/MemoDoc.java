package com.xingxi.shousuiji;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Content of a memo: an ordered list of text and image blocks. */
final class MemoDoc {
    static final String TYPE_TEXT = "text";
    static final String TYPE_IMAGE = "image";

    static final class Block {
        String type;
        String text;
        String file;
        int width;
        int height;

        private Block() {
        }

        static Block text(String value) {
            Block b = new Block();
            b.type = TYPE_TEXT;
            b.text = value == null ? "" : value;
            return b;
        }

        static Block image(String file, int width, int height) {
            Block b = new Block();
            b.type = TYPE_IMAGE;
            b.file = file;
            b.width = width;
            b.height = height;
            return b;
        }

        boolean isText() {
            return TYPE_TEXT.equals(type);
        }

        boolean isImage() {
            return TYPE_IMAGE.equals(type);
        }
    }

    private MemoDoc() {
    }

    static List<Block> parse(String raw, String fallbackText) {
        List<Block> blocks = new ArrayList<>();
        boolean parsed = false;
        if (raw != null && !raw.trim().isEmpty()) {
            try {
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject item = arr.optJSONObject(i);
                    if (item == null) continue;
                    String type = item.optString("type", "");
                    if (TYPE_TEXT.equals(type)) {
                        String value = item.optString("text", "");
                        if (!value.isEmpty()) blocks.add(Block.text(value));
                    } else if (TYPE_IMAGE.equals(type)) {
                        String file = item.optString("file", "");
                        if (!file.isEmpty()) {
                            blocks.add(Block.image(file,
                                    item.optInt("width", 0),
                                    item.optInt("height", 0)));
                        }
                    }
                }
                parsed = true;
            } catch (Exception ignored) {
            }
        }
        if (!parsed && fallbackText != null && !fallbackText.isEmpty()) {
            blocks.add(Block.text(fallbackText));
        }
        return blocks;
    }

    /** Joins adjacent text, drops blank text blocks and empty image references. */
    static List<Block> normalize(List<Block> source) {
        List<Block> out = new ArrayList<>();
        if (source == null) return out;
        for (Block b : source) {
            if (b == null) continue;
            if (b.isImage()) {
                if (b.file != null && !b.file.trim().isEmpty()) {
                    out.add(Block.image(b.file, b.width, b.height));
                }
                continue;
            }
            String value = b.text == null ? "" : b.text;
            if (out.isEmpty() || !out.get(out.size() - 1).isText()) {
                if (!value.trim().isEmpty()) {
                    out.add(Block.text(value));
                }
            } else {
                Block last = out.get(out.size() - 1);
                last.text = last.text + value;
            }
        }
        for (Block b : out) {
            if (b.isText()) {
                b.text = b.text == null ? "" : b.text.trim();
            }
        }
        for (int i = out.size() - 1; i >= 0; i--) {
            Block b = out.get(i);
            if (b.isText() && b.text.isEmpty()) out.remove(i);
        }
        return out;
    }

    static String toJson(List<Block> blocks) {
        JSONArray arr = new JSONArray();
        if (blocks != null) {
            for (Block b : blocks) {
                if (b == null) continue;
                JSONObject item = new JSONObject();
                try {
                    if (b.isImage()) {
                        if (b.file == null || b.file.trim().isEmpty()) continue;
                        item.put("type", TYPE_IMAGE);
                        item.put("file", b.file);
                        item.put("width", b.width);
                        item.put("height", b.height);
                    } else {
                        item.put("type", TYPE_TEXT);
                        item.put("text", b.text == null ? "" : b.text);
                    }
                    arr.put(item);
                } catch (Exception ignored) {
                }
            }
        }
        return arr.toString();
    }

    static String plainText(List<Block> blocks) {
        StringBuilder out = new StringBuilder();
        if (blocks == null) return "";
        for (Block b : blocks) {
            if (b == null || !b.isText()) continue;
            String value = b.text == null ? "" : b.text;
            if (value.isEmpty()) continue;
            if (out.length() > 0) out.append('\n');
            out.append(value);
        }
        return out.toString();
    }

    static List<String> imageFiles(List<Block> blocks) {
        List<String> out = new ArrayList<>();
        if (blocks == null) return out;
        for (Block b : blocks) {
            if (b != null && b.isImage() && b.file != null && !b.file.isEmpty()
                    && !out.contains(b.file)) {
                out.add(b.file);
            }
        }
        return out;
    }

    static int imageCount(List<Block> blocks) {
        if (blocks == null) return 0;
        int count = 0;
        for (Block b : blocks) {
            if (b != null && b.isImage()) count++;
        }
        return count;
    }

    static boolean hasImages(List<Block> blocks) {
        return imageCount(blocks) > 0;
    }
}
