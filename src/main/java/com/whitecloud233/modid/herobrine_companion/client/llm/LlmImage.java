package com.whitecloud233.modid.herobrine_companion.client.llm;

import java.util.Base64;

public record LlmImage(String mediaType, String base64) {
    public LlmImage {
        if (!"image/png".equals(mediaType) && !"image/jpeg".equals(mediaType)) throw new IllegalArgumentException("Unsupported image type");
        if (base64 == null || base64.length() > 4_194_304) throw new IllegalArgumentException("Image exceeds request limit");
        Base64.getDecoder().decode(base64);
    }

    public static LlmImage png(byte[] bytes) { return new LlmImage("image/png", Base64.getEncoder().encodeToString(bytes)); }
    public String dataUrl() { return "data:" + mediaType + ";base64," + base64; }
    @Override public String toString() { return "LlmImage[" + mediaType + ", redacted]"; }
}
