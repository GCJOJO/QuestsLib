package io.github.gcjojo.questslib.editor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** A JSON too big for one packet, received part after part. */
public final class EditorMessage {
    /** Minecraft refuses the packets over 32767 bytes sent by the clients */
    public static final int MAX_PART_SIZE = 30_000;
    private static final int MAX_SIZE = 16 * 1024 * 1024;

    private final ByteArrayOutputStream received = new ByteArrayOutputStream();

    /** @return true once everything is received */
    public boolean add(byte[] part, boolean last) {
        if (received.size() + part.length > MAX_SIZE) throw new EditorException(413, "Too large");
        received.writeBytes(part);
        return last;
    }

    public JsonObject read() {
        try (GZIPInputStream stream = new GZIPInputStream(new ByteArrayInputStream(received.toByteArray()))) {
            byte[] json = stream.readNBytes(MAX_SIZE + 1);
            if (json.length > MAX_SIZE) throw new EditorException(413, "Too large");
            return JsonParser.parseString(new String(json, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (EditorException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new EditorException(400, "Invalid JSON");
        }
    }

    public static List<byte[]> split(JsonObject json) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (GZIPOutputStream stream = new GZIPOutputStream(bytes)) {
            stream.write(json.toString().getBytes(StandardCharsets.UTF_8));
        }
        byte[] all = bytes.toByteArray();
        List<byte[]> parts = new ArrayList<>();
        for (int start = 0; start < all.length; start += MAX_PART_SIZE)
            parts.add(Arrays.copyOfRange(all, start, Math.min(all.length, start + MAX_PART_SIZE)));
        return parts;
    }
}
