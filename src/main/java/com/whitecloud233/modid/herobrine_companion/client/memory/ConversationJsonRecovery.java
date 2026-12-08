package com.whitecloud233.modid.herobrine_companion.client.memory;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.MalformedJsonException;

import java.io.EOFException;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.util.Optional;

/** EOF recovery retains completed values; an unfinished string is never invented. */
public final class ConversationJsonRecovery {
    private ConversationJsonRecovery() { }

    public static Optional<JsonObject> recover(String source) {
        int nul = source.indexOf('\u0000');
        if (nul >= 0) {
            if (!source.substring(nul).chars().allMatch(c -> c == 0 || Character.isWhitespace(c))) return Optional.empty();
            source = source.substring(0, nul);
        }
        if (source.startsWith("\uFEFF")) source = source.substring(1);
        try (JsonReader reader = new JsonReader(new StringReader(source))) {
            Value recovered = readValue(reader);
            if (recovered.complete() && reader.peek() != JsonToken.END_DOCUMENT) return Optional.empty();
            return recovered.element().isJsonObject() ? Optional.of(recovered.element().getAsJsonObject()) : Optional.empty();
        } catch (IOException | NumberFormatException e) {
            return Optional.empty();
        }
    }

    private static Value readValue(JsonReader reader) throws IOException {
        return switch (reader.peek()) {
            case BEGIN_OBJECT -> readObject(reader);
            case BEGIN_ARRAY -> readArray(reader);
            case STRING -> new Value(new JsonPrimitive(reader.nextString()), true);
            case NUMBER -> new Value(new JsonPrimitive(new BigDecimal(reader.nextString())), true);
            case BOOLEAN -> new Value(new JsonPrimitive(reader.nextBoolean()), true);
            case NULL -> { reader.nextNull(); yield new Value(JsonNull.INSTANCE, true); }
            default -> throw new MalformedJsonException("Expected a JSON value");
        };
    }

    private static Value readObject(JsonReader reader) throws IOException {
        JsonObject object = new JsonObject();
        reader.beginObject();
        try {
            while (reader.hasNext()) {
                String name = reader.nextName();
                Value value = readValue(reader);
                object.add(name, value.element());
                if (!value.complete()) return new Value(object, false);
            }
            reader.endObject();
            return new Value(object, true);
        } catch (EOFException e) {
            return new Value(object, false);
        } catch (MalformedJsonException e) {
            if (isTruncated(e)) return new Value(object, false);
            throw e;
        }
    }

    private static Value readArray(JsonReader reader) throws IOException {
        JsonArray array = new JsonArray();
        reader.beginArray();
        try {
            while (reader.hasNext()) {
                Value value = readValue(reader);
                array.add(value.element());
                if (!value.complete()) return new Value(array, false);
            }
            reader.endArray();
            return new Value(array, true);
        } catch (EOFException e) {
            return new Value(array, false);
        } catch (MalformedJsonException e) {
            if (isTruncated(e)) return new Value(array, false);
            throw e;
        }
    }

    private static boolean isTruncated(MalformedJsonException error) {
        String message = error.getMessage();
        return message.startsWith("Unterminated string") || message.startsWith("Unterminated escape sequence")
                || message.startsWith("End of input");
    }

    private record Value(JsonElement element, boolean complete) { }
}
