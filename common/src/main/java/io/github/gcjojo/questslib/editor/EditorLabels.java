package io.github.gcjojo.questslib.editor;

import com.google.gson.JsonObject;
import dev.architectury.platform.Mod;
import dev.architectury.platform.Platform;
import io.github.gcjojo.questslib.QuestsLib;
import net.minecraft.locale.Language;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

/** Translates the names given to {@link EditorSchemas}, in the languages of the editor. */
public final class EditorLabels {
    public static final List<String> LANGUAGES = List.of("en_us", "fr_fr");

    private EditorLabels() {
    }

    /**
     * @param languages language -> its texts
     * @return language -> label -> text, without the labels which have no translation
     */
    public static JsonObject translate(Set<String> labels, Function<String, Map<String, String>> languages) {
        JsonObject json = new JsonObject();
        for (String code : LANGUAGES) {
            Map<String, String> texts = languages.apply(code);
            JsonObject translated = new JsonObject();
            for (String label : labels)
                if (texts.containsKey(label)) translated.addProperty(label, texts.get(label));
            json.add(code, translated);
        }
        return json;
    }

    /** A server has no resource packs, so the files are read in the mods. */
    static JsonObject fromMods(Set<String> labels) {
        return translate(labels, code -> {
            Map<String, String> texts = new HashMap<>();
            for (Mod mod : Platform.getMods()) mod.findResource("assets").ifPresent(assets -> read(assets, code, texts));
            return texts;
        });
    }

    /** The folder of a mod in the assets isn't always named after its id. */
    private static void read(Path assets, String code, Map<String, String> texts) {
        try (Stream<Path> namespaces = Files.list(assets)) {
            for (Path namespace : namespaces.toList()) {
                Path file = namespace.resolve("lang").resolve(code + ".json");
                if (!Files.isRegularFile(file)) continue;
                try (InputStream stream = Files.newInputStream(file)) {
                    Language.loadFromJson(stream, texts::put);
                }
            }
        } catch (IOException | RuntimeException e) {
            QuestsLib.getLogger().warn("Quest editor: can't read a language file in {}: {}", assets, e.toString());
        }
    }
}
