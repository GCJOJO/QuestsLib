package io.github.gcjojo.questslib.editor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.architectury.event.events.common.LifecycleEvent;
import lombok.Setter;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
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
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.*;
import java.util.function.Function;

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
    /** Translates the names given by the mods. The client replaces it, to also use its resource packs. */
    @Setter
    private static Function<Set<String>, JsonObject> labelTranslator = EditorLabels::fromMods;
    private static EditorServer running;

    static {
        LifecycleEvent.SERVER_STOPPING.register(server -> stop());
    }

    private final Object owner;
    private final EditorBackend backend;
    private final HttpServer http;
    private final ExecutorService executor;
    private final String token;
    private final Map<Item, byte[]> icons = new ConcurrentHashMap<>();
    /** The version of the quests the page is working on */
    private volatile String revision = "";

    private EditorServer(Object owner, EditorBackend backend) throws IOException {
        this.owner = owner;
        this.backend = backend;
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

    /** Starts the editor of a server running in this game. @return the link to open */
    public static String open(MinecraftServer server) throws IOException {
        return open(server, new LocalEditor(server, server.isDedicatedServer() ? "the console" : "the owner"));
    }

    /**
     * Starts the editor if needed.
     *
     * @param owner the server or the connection the backend belongs to
     * @return the link to open
     */
    public static synchronized String open(Object owner, EditorBackend backend) throws IOException {
        if (running != null && running.owner != owner) stop();
        if (running == null) running = new EditorServer(owner, backend);
        // The part after # is never sent over the network nor logged by the server
        return "http://127.0.0.1:" + running.port() + "/#token=" + running.token;
    }

    public static synchronized void stop() {
        if (running == null) return;
        running.http.stop(0);
        running.executor.shutdownNow();
        running = null;
    }

    public static Component openedMessage(String url) {
        return Component.literal("Quest editor opened in your browser. Click here to open it again.")
                .withStyle(style -> style.withColor(ChatFormatting.GREEN).withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, url)));
    }

    private int port() {
        return http.getAddress().getPort();
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            try {
                route(exchange);
            } catch (Exception e) {
                EditorException error = EditorException.from(e);
                sendError(exchange, error.getStatus(), error.getMessage());
            }
        }
    }

    private void route(HttpExchange exchange) throws Exception {
        // Refuses other websites pointing their own domain name to this computer (DNS rebinding)
        String host = exchange.getRequestHeaders().getFirst("Host");
        if (!("127.0.0.1:" + port()).equals(host) && !("localhost:" + port()).equals(host)) throw new EditorException(403, "Forbidden host");

        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();

        if (path.startsWith("/api/icon/")) {
            sendIcon(exchange, path.substring("/api/icon/".length()));
        } else if (path.startsWith("/api/")) {
            checkToken(exchange);
            if (path.equals("/api/state") && method.equals("GET")) sendState(exchange, backend.state());
            else if (path.equals("/api/save") && method.equals("POST")) {
                JsonObject body = readBody(exchange);
                body.addProperty("revision", revision);
                sendState(exchange, backend.save(body));
            } else throw new EditorException(404, "Not found");
        } else {
            sendStatic(exchange, path);
        }
    }

    private void checkToken(HttpExchange exchange) {
        String given = exchange.getRequestHeaders().getFirst("X-QuestsLib-Token");
        if (given == null || !MessageDigest.isEqual(given.getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8)))
            throw new EditorException(401, "Invalid token");
    }

    private void sendState(HttpExchange exchange, JsonObject state) throws IOException {
        revision = state.get("revision").getAsString();
        JsonObject schemas = state.getAsJsonObject("schemas");
        schemas.add("labels", labelTranslator.apply(EditorSchemas.labels(schemas)));
        sendJson(exchange, 200, state);
    }

    private void sendIcon(HttpExchange exchange, String path) throws Exception {
        String[] parts = path.split("/", 3); // registry/namespace/path
        ResourceLocation id = parts.length == 3 ? ResourceLocation.tryBuild(parts[1], parts[2]) : null;
        Item item = id == null ? Items.AIR : findItem(parts[0], id);
        if (item == Items.AIR || iconRenderer == null) throw new EditorException(404, "No icon");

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
        if (type == null || file.contains("..") || file.contains("\\") || file.contains("//")) throw new EditorException(404, "Not found");
        try (InputStream stream = EditorServer.class.getResourceAsStream(WEB_ROOT + file)) {
            if (stream == null) throw new EditorException(404, "Not found");
            exchange.getResponseHeaders().set("Cache-Control", "no-cache");
            send(exchange, 200, type, stream.readAllBytes());
        }
    }

    private static JsonObject readBody(HttpExchange exchange) throws IOException {
        byte[] body = exchange.getRequestBody().readNBytes(MAX_BODY_SIZE + 1);
        if (body.length > MAX_BODY_SIZE) throw new EditorException(413, "Too large");
        try {
            return JsonParser.parseString(new String(body, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (RuntimeException e) {
            throw new EditorException(400, "Invalid JSON");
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
}
