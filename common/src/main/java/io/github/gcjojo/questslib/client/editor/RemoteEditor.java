package io.github.gcjojo.questslib.client.editor;

import com.google.gson.JsonObject;
import dev.architectury.networking.NetworkManager;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.editor.*;
import io.github.gcjojo.questslib.network.packets.EditorRequest;
import io.github.gcjojo.questslib.network.packets.EditorResponse;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

/** Edits the quests of the server the player is connected to, through the connection of the game. */
public final class RemoteEditor implements EditorBackend {
    private static final AtomicInteger NEXT_ID = new AtomicInteger();
    private static final Map<Integer, Request> REQUESTS = new ConcurrentHashMap<>();

    private final ClientPacketListener connection;

    private RemoteEditor(ClientPacketListener connection) {
        this.connection = connection;
    }

    public static void open() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientPacketListener connection = minecraft.getConnection();
        if (connection == null || minecraft.player == null) return;
        try {
            String url = EditorServer.open(connection, new RemoteEditor(connection));
            Util.getPlatform().openUri(url);
            minecraft.player.sendSystemMessage(EditorServer.openedMessage(url));
        } catch (Exception e) {
            QuestsLib.printException("Couldn't start the quest editor", e);
            minecraft.player.sendSystemMessage(Component.literal("Couldn't start the quest editor: " + e.getMessage()).withStyle(ChatFormatting.RED));
        }
    }

    public static void receive(EditorResponse response) {
        Request request = REQUESTS.get(response.id());
        if (request == null) return;
        try {
            if (!request.message.add(response.data(), response.last())) return;
            JsonObject json = request.message.read();
            if (response.status() == 200) request.answer.complete(json);
            else throw new EditorException(response.status(), json.get("error").getAsString());
        } catch (RuntimeException e) {
            request.answer.completeExceptionally(e);
        }
    }

    /** Called when the player leaves the server. */
    public static void close() {
        EditorServer.stop();
        REQUESTS.values().forEach(request -> request.answer.completeExceptionally(disconnected()));
    }

    @Override
    public JsonObject state() throws Exception {
        return localized(send(false, new JsonObject()));
    }

    @Override
    public JsonObject save(JsonObject body) throws Exception {
        return localized(send(true, body));
    }

    /** The server only knows the names in English, and not always those of the mods. */
    private static JsonObject localized(JsonObject state) {
        GameDataset.localize(state.getAsJsonObject("dataset"));
        return state;
    }

    private JsonObject send(boolean save, JsonObject body) throws Exception {
        List<byte[]> parts = EditorMessage.split(body);
        int id = NEXT_ID.incrementAndGet();
        Request request = new Request(new EditorMessage(), new CompletableFuture<>());
        REQUESTS.put(id, request);
        try {
            Minecraft.getInstance().execute(() -> {
                if (Minecraft.getInstance().getConnection() != connection) {
                    request.answer.completeExceptionally(disconnected());
                    return;
                }
                for (int i = 0; i < parts.size(); i++)
                    NetworkManager.sendToServer(new EditorRequest(id, save, i == parts.size() - 1, parts.get(i)));
            });
            return request.answer.get(100, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            throw new EditorException(504, "The server doesn't answer.");
        } finally {
            REQUESTS.remove(id);
        }
    }

    private static EditorException disconnected() {
        return new EditorException(503, "You are no longer connected to the server.");
    }

    private record Request(EditorMessage message, CompletableFuture<JsonObject> answer) {
    }
}
