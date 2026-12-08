package com.whitecloud233.modid.herobrine_companion.client.companion.access;

import org.xml.sax.Attributes;
import org.xml.sax.helpers.DefaultHandler;

import javax.xml.parsers.SAXParserFactory;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipInputStream;

public final class DocumentTextExtractor {
    public static final int MAX_FILE_BYTES = 2 * 1024 * 1024;
    public static final int MAX_TEXT_CHARS = 24_000;
    private static final Set<String> TEXT = Set.of("txt", "md", "json", "log", "csv");

    public record Text(String value, boolean truncated) { }

    private DocumentTextExtractor() { }

    public static Text extract(String filename, byte[] bytes) throws IOException {
        if (bytes.length > MAX_FILE_BYTES) throw new IOException("Document exceeds 2 MiB");
        int dot = filename.lastIndexOf('.');
        String extension = dot < 0 ? "" : filename.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (TEXT.contains(extension)) return limited(decode(bytes));
        if (extension.equals("docx")) return docx(bytes);
        throw new IOException("Supported formats: UTF-8 txt, md, json, log, csv and docx");
    }

    private static String decode(byte[] bytes) throws IOException {
        try {
            String text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
            if (text.indexOf('\0') >= 0) throw new IOException("Binary data is not a text document");
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException error) { throw new IOException("Text must be valid UTF-8", error); }
    }

    private static Text docx(byte[] bytes) throws IOException {
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            int entries = 0;
            long expanded = 0;
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (++entries > 256) throw new IOException("Too many document archive entries");
                byte[] content = zip.readNBytes(MAX_FILE_BYTES + 1);
                expanded += content.length;
                if (content.length > MAX_FILE_BYTES || expanded > 8L * MAX_FILE_BYTES) throw new IOException("Expanded document exceeds limit");
                if (!entry.getName().equals("word/document.xml")) continue;
                SAXParserFactory factory = SAXParserFactory.newInstance();
                factory.setNamespaceAware(true);
                factory.setXIncludeAware(false);
                factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
                factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
                factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
                StringBuilder output = new StringBuilder();
                factory.newSAXParser().parse(new ByteArrayInputStream(content), new DefaultHandler() {
                    private boolean text;
                    @Override public void startElement(String uri, String local, String name, Attributes attributes) {
                        text = local.equals("t");
                        if (local.equals("tab")) output.append('\t');
                    }
                    @Override public void characters(char[] chars, int start, int length) {
                        if (text && output.length() <= MAX_TEXT_CHARS) output.append(chars, start, Math.min(length, MAX_TEXT_CHARS + 1 - output.length()));
                    }
                    @Override public void endElement(String uri, String local, String name) {
                        if (local.equals("t")) text = false;
                        if (local.equals("p") && output.length() <= MAX_TEXT_CHARS) output.append('\n');
                    }
                });
                return limited(output.toString());
            }
        } catch (IOException error) { throw error; }
        catch (Exception error) { throw new IOException("Cannot read document text safely", error); }
        throw new IOException("DOCX document body is missing");
    }

    private static Text limited(String value) {
        if (value.length() <= MAX_TEXT_CHARS) return new Text(value, false);
        int end = MAX_TEXT_CHARS;
        if (Character.isHighSurrogate(value.charAt(end - 1))) end--;
        return new Text(value.substring(0, end), true);
    }
}
