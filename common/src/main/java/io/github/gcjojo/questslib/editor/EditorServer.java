package io.github.gcjojo.questslib.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.architectury.event.events.common.LifecycleEvent;
import io.github.gcjojo.questslib.QuestsLib;
import lombok.Setter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;

import java.io.IOException;
import java.io.InputStream;
import java.net.BindException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Serves the quest editor to the browser of this computer only.
 * Everything but the static files and the icons needs the token given in the link.
 */
public final class EditorServer {
    private static final int PREFERRED_PORT = 25599;
    private static final int MAX_BODY_SIZE = 16 * 1024 * 1024;
    private static final String WEB_ROOT = "/questslib_editor/";
    private static final Map<String, String> CONTENT_TYPES = Map.of(
            "html", "text/html; charset=utf-8",
            "js", "text/javascript; charset=utf-8",
            "css", "text/css; charset=utf-8",
            "svg", "image/svg+xml",
            "png", "image/png",
            "woff2", "font/woff2");

    /** Draws an item as a PNG. Only set on the client. */
    @Setter
    private static Function<ItemStack, CompletableFuture<byte[]>> iconRenderer;
    private static EditorServer running;

    static {
        LifecycleEvent.SERVER_STOPPING.register(server -> stop());
    }

    private final MinecraftServer server;
    private final HttpServer http;
    private final ExecutorService executor;
    private final String token;
    private final Map<Item, byte[]> icons = new ConcurrentHashMap<>();

    private EditorServer(MinecraftServer server) throws IOException {
        this.server = server;
        byte[] random = new byte[24];
        new SecureRandom().nextBytes(random);
        this.token = HexFormat.of().formatHex(random);

        this.http = bind();
        this.executor = Executors.newFixedThreadPool(4, runnable -> {
            Thread thread = new Thread(runnable, "QuestsLib editor");
            thread.setDaemon(true);
            return thread;
        });
        http.setExecutor(executor);
        http.createContext("/", this::handle);
        http.start();
    }

    private static HttpServer bind() throws IOException {
        InetAddress loopback = InetAddress.getByName("127.0.0.1");
        try {
            // A stable port lets the browser remember the options of the editor
            return HttpServer.create(new InetSocketAddress(loopback, PREFERRED_PORT), 0);
        } catch (BindException e) {
            return HttpServer.create(new InetSocketAddress(loopback, 0), 0);
        }
    }

    /** Starts the editor if needed. @return the link to open */
    public static synchronized String open(MinecraftServer server) throws IOException {
        if (running != null && running.server != server) stop();
        if (running == null) running = new EditorServer(server);
        // The part after # is never sent over the network nor logged by the server
        return "http://127.0.0.1:" + running.port() + "/#token=" + running.token;
    }

    public static synchronized void stop() {
        if (running == null) return;
        running.http.stop(0);
        running.executor.shutdownNow();
        running = null;
    }

    private int port() {
        return http.getAddress().getPort();
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            try {
                route(exchange);
            } catch (HttpError e) {
                sendError(exchange, e.status, e.getMessage());
            } catch (IllegalArgumentException e) {
                sendError(exchange, 400, e.getMessage());
            } catch (Exception e) {
                Throwable cause = e instanceof CompletionException && e.getCause() != null ? e.getCause() : e;
                if (cause instanceof IllegalArgumentException) {
                    sendError(exchange, 400, cause.getMessage());
                    return;
                }
                QuestsLib.printException("Quest editor request failed", cause);
                sendError(exchange, 500, cause.toString());
            }
        }
    }

    private void route(HttpExchange exchange) throws Exception {
        // Refuses other websites pointing their own domain name to this computer (DNS rebinding)
        String host = exchange.getRequestHeaders().getFirst("Host");
        if (!("127.0.0.1:" + port()).equals(host) && !("localhost:" + port()).equals(host)) throw new HttpError(403, "Forbidden host");

        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();

        if (path.startsWith("/api/icon/")) {
            sendIcon(exchange, path.substring("/api/icon/".length()));
        } else if (path.startsWith("/api/")) {
            checkToken(exchange);
            if (path.equals("/api/state") && method.equals("GET")) sendJson(exchange, 200, state());
            else if (path.equals("/api/save") && method.equals("POST")) {
                save(readBody(exchange));
                sendJson(exchange, 200, state());
            } else throw new HttpError(404, "Not found");
        } else {
            sendStatic(exchange, path);
        }
    }

    private void checkToken(HttpExchange exchange) {
        String given = exchange.getRequestHeaders().getFirst("X-QuestsLib-Token");
        if (given == null || !MessageDigest.isEqual(given.getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8)))
            throw new HttpError(401, "Invalid token");
    }

    private static Map<ResourceLocation, JsonArray> readFiles(JsonObject body, String key, QuestFiles.Folder folder) {
        Map<ResourceLocation, JsonArray> files = new LinkedHashMap<>();
        if (body.has(key)) for (JsonElement element : body.getAsJsonArray(key)) {
            JsonObject file = element.getAsJsonObject();
            files.put(ResourceLocation.parse(file.get("id").getAsString()), file.getAsJsonArray(folder.key));
        }
        return files;
    }

    private static List<ResourceLocation> readIds(JsonObject body, String key) {
        List<ResourceLocation> ids = new ArrayList<>();
        if (body.has(key)) body.getAsJsonArray(key).forEach(id -> ids.add(ResourceLocation.parse(id.getAsString())));
        return ids;
    }

    private JsonObject state() {
        return onServer(() -> {
            JsonObject json = new JsonObject();
            json.addProperty("world", server.getWorldData().getLevelName());
            json.add("dataset", GameDataset.export(server));
            json.add("schemas", EditorSchemas.toJson());
            json.add("files", QuestFiles.read(server, QuestFiles.Folder.QUESTS));
            json.add("triggerFiles", QuestFiles.read(server, QuestFiles.Folder.TRIGGERS));
            json.add("translations", QuestFiles.readTranslations(server));
            return json;
        });
    }

    private synchronized void save(JsonObject body) throws Exception {
        Map<ResourceLocation, JsonArray> quests = readFiles(body, "files", QuestFiles.Folder.QUESTS);
        Map<ResourceLocation, JsonArray> triggers = readFiles(body, "triggerFiles", QuestFiles.Folder.TRIGGERS);
        JsonObject translations = body.getAsJsonObject("translations");

        QuestFiles.validate(quests);
        QuestFiles.validateTriggers(triggers);
        if (translations != null) QuestFiles.validateTranslations(translations);

        QuestFiles.write(server,
                Map.of(QuestFiles.Folder.QUESTS, quests, QuestFiles.Folder.TRIGGERS, triggers),
                Map.of(QuestFiles.Folder.QUESTS, readIds(body, "removed"), QuestFiles.Folder.TRIGGERS, readIds(body, "removedTriggers")));
        if (translations != null) QuestFiles.writeTranslations(server, translations);

        onServer(() -> QuestFiles.reload(server)).get(60, TimeUnit.SECONDS);
        QuestsLib.getLogger().info("Quest editor saved {} file(s).", quests.size() + triggers.size());
    }

    private <T> T onServer(Supplier<T> task) {
        return server.submit(task).orTimeout(30, TimeUnit.SECONDS).join();
    }

    private void sendIcon(HttpExchange exchange, String path) throws Exception {
        String[] parts = path.split("/", 3); // registry/namespace/path
        ResourceLocation id = parts.length == 3 ? ResourceLocation.tryBuild(parts[1], parts[2]) : null;
        Item item = id == null ? Items.AIR : findItem(parts[0], id);
        if (item == Items.AIR || iconRenderer == null) throw new HttpError(404, "No icon");

        byte[] png = icons.get(item);
        if (png == null) {
            png = iconRenderer.apply(new ItemStack(item)).get(20, TimeUnit.SECONDS);
            icons.put(item, png);
        }
        exchange.getResponseHeaders().set("Cache-Control", "max-age=300");
        send(exchange, 200, "image/png", png);
    }

    private static Item findItem(String registry, ResourceLocation id) {
        return switch (registry) {
            case GameDataset.ITEMS -> BuiltInRegistries.ITEM.get(id);
            case GameDataset.BLOCKS -> BuiltInRegistries.BLOCK.get(id).asItem();
            case GameDataset.ENTITIES -> BuiltInRegistries.ENTITY_TYPE.getOptional(id)
                    .map(SpawnEggItem::byId).map(egg -> (Item) egg).orElse(Items.AIR);
            default -> Items.AIR;
        };
    }

    private void sendStatic(HttpExchange exchange, String path) throws IOException {
        String file = path.equals("/") ? "index.html" : path.substring(1);
        String type = CONTENT_TYPES.get(file.substring(file.lastIndexOf('.') + 1));
        if (type == null || file.contains("..") || file.contains("\\") || file.contains("//")) throw new HttpError(404, "Not found");
        try (InputStream stream = EditorServer.class.getResourceAsStream(WEB_ROOT + file)) {
            if (stream == null) throw new HttpError(404, "Not found");
            exchange.getResponseHeaders().set("Cache-Control", "no-cache");
            send(exchange, 200, type, stream.readAllBytes());
        }
    }

    private static JsonObject readBody(HttpExchange exchange) throws IOException {
        byte[] body = exchange.getRequestBody().readNBytes(MAX_BODY_SIZE + 1);
        if (body.length > MAX_BODY_SIZE) throw new HttpError(413, "Too large");
        try {
            return JsonParser.parseString(new String(body, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (RuntimeException e) {
            throw new HttpError(400, "Invalid JSON");
        }
    }

    private static void sendError(HttpExchange exchange, int status, String message) throws IOException {
        if (exchange.getResponseCode() != -1) return; // the answer has already started
        JsonObject json = new JsonObject();
        json.addProperty("error", message);
        sendJson(exchange, status, json);
    }

    private static void sendJson(HttpExchange exchange, int status, JsonObject json) throws IOException {
        send(exchange, status, "application/json; charset=utf-8", json.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static void send(HttpExchange exchange, int status, String type, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.getResponseHeaders().set("X-Frame-Options", "DENY");
        exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
        if (body.length > 0) exchange.getResponseBody().write(body);
    }

    private static final class HttpError extends RuntimeException {
        private final int status;

        private HttpError(int status, String message) {
            super(message);
            this.status = status;
        }
    }
}
