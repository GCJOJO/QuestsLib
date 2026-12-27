package io.github.gcjojo.questslib.editor;

import com.google.gson.JsonObject;
import dev.architectury.event.events.common.PlayerEvent;
import dev.architectury.networking.NetworkManager;
import io.github.gcjojo.questslib.network.packets.EditorRequest;
import io.github.gcjojo.questslib.network.packets.EditorResponse;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Answers the editors opened by the admins on their own computer. */
public final class EditorRequests {
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "QuestsLib remote editor");
        thread.setDaemon(true);
        return thread;
    });
    /** Only used on the server thread */
    private static final Map<UUID, Upload> UPLOADS = new HashMap<>();

    private EditorRequests() {
    }

    public static void register() {
        NetworkManager.registerReceiver(NetworkManager.Side.C2S, EditorRequest.TYPE, EditorRequest.STREAM_CODEC, (request, context) ->
                context.queue(() -> receive((ServerPlayer) context.getPlayer(), request)));
        PlayerEvent.PLAYER_QUIT.register(player -> UPLOADS.remove(player.getUUID()));
    }

    private static void receive(ServerPlayer player, EditorRequest request) {
        try {
            // Checked for each packet: anyone can send them, and an admin can lose their rights
            if (!player.hasPermissions(Commands.LEVEL_GAMEMASTERS)) throw new EditorException(403, "You are not allowed to edit the quests of this server.");

            Upload upload = UPLOADS.get(player.getUUID());
            if (upload == null || upload.id != request.id()) UPLOADS.put(player.getUUID(), upload = new Upload(request.id(), new EditorMessage()));
            if (!upload.message.add(request.data(), request.last())) return;
        } catch (EditorException e) {
            UPLOADS.remove(player.getUUID());
            sendError(player, request.id(), e);
            return;
        }

        EditorMessage message = UPLOADS.remove(player.getUUID()).message;
        EditorBackend editor = new LocalEditor(player.getServer(), player.getScoreboardName());
        EXECUTOR.execute(() -> {
            try {
                JsonObject body = message.read();
                send(player, request.id(), 200, request.save() ? editor.save(body) : editor.state());
            } catch (Exception e) {
                sendError(player, request.id(), EditorException.from(e));
            }
        });
    }

    private static void sendError(ServerPlayer player, int id, EditorException error) {
        JsonObject json = new JsonObject();
        json.addProperty("error", error.getMessage());
        try {
            send(player, id, error.getStatus(), json);
        } catch (IOException e) {
            EditorException.from(e);
        }
    }

    private static void send(ServerPlayer player, int id, int status, JsonObject json) throws IOException {
        List<byte[]> parts = EditorMessage.split(json);
        player.getServer().execute(() -> {
            if (player.hasDisconnected()) return;
            for (int i = 0; i < parts.size(); i++)
                NetworkManager.sendToPlayer(player, new EditorResponse(id, status, i == parts.size() - 1, parts.get(i)));
        });
    }

    private record Upload(int id, EditorMessage message) {
    }
}
