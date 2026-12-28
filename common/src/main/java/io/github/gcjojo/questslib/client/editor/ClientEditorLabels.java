package io.github.gcjojo.questslib.client.editor;

import com.google.gson.JsonObject;
import io.github.gcjojo.questslib.QuestsLib;
import io.github.gcjojo.questslib.editor.EditorLabels;
import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Reads the names in every language of the editor, whatever the language of the game is. */
public final class ClientEditorLabels {
    private ClientEditorLabels() {
    }

    public static JsonObject translate(Set<String> labels) {
        ResourceManager resources = Minecraft.getInstance().getResourceManager();
        return EditorLabels.translate(labels, code -> {
            Map<String, String> texts = new HashMap<>();
            for (String namespace : resources.getNamespaces()) {
                ResourceLocation file = ResourceLocation.fromNamespaceAndPath(namespace, "lang/" + code + ".json");
                for (Resource resource : resources.getResourceStack(file)) {
                    try (InputStream stream = resource.open()) {
                        Language.loadFromJson(stream, texts::put);
                    } catch (IOException | RuntimeException e) {
                        QuestsLib.getLogger().warn("Quest editor: can't read the language file {} of {}", file, resource.sourcePackId());
                    }
                }
            }
            return texts;
        });
    }
}
