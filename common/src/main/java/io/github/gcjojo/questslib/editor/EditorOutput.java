package io.github.gcjojo.questslib.editor;

import io.github.gcjojo.questslib.QuestsLib;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.repository.RepositorySource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.world.flag.FeatureFlagSet;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * For mod developers: makes the editor save in a folder of the project instead of the opened world.
 * Set the system property {@value #PROPERTY} to a folder containing "data", such as src/main/resources.
 * The game reads the quests and the triggers of this folder directly, with priority over every other pack.
 */
public final class EditorOutput {
    public static final String PROPERTY = "questslib.editor.output";
    static final String PACK_ID = "questslib_editor_output";

    private static final @Nullable Path FOLDER = readFolder();

    private EditorOutput() {
    }

    private static @Nullable Path readFolder() {
        String value = System.getProperty(PROPERTY, "");
        if (value.isBlank()) return null;

        Path folder = Path.of(value).toAbsolutePath().normalize();
        if (!Files.isDirectory(folder)) {
            QuestsLib.getLogger().error("Quest editor: {} is not a folder, the quests will be saved in the world. Check the property {}.", folder, PROPERTY);
            return null;
        }
        QuestsLib.getLogger().info("Quest editor: the quests will be saved in {}", folder);
        return folder;
    }

    /** @return the folder of the project, or null when the editor must save in the world */
    static @Nullable Path folder() {
        return FOLDER;
    }

    /** @return what adds the folder of the project to the datapacks, or null if there is none */
    public static @Nullable RepositorySource repositorySource() {
        return FOLDER == null ? null : consumer -> consumer.accept(createPack(FOLDER));
    }

    /** @return the same packs, with the folder of the project last: the last pack has priority over the others */
    public static List<Pack> moveToTop(List<Pack> packs) {
        if (FOLDER == null || packs.stream().noneMatch(EditorOutput::isOutput)) return packs;

        List<Pack> sorted = new ArrayList<>(packs);
        sorted.sort(Comparator.comparing(EditorOutput::isOutput)); // keeps the order of the others
        return List.copyOf(sorted);
    }

    private static boolean isOutput(Pack pack) {
        return pack.getId().equals(PACK_ID);
    }

    // Created by hand because src/main/resources has no pack.mcmeta
    private static Pack createPack(Path folder) {
        PackLocationInfo location = new PackLocationInfo(PACK_ID, Component.literal("QuestsLib editor output"), PackSource.BUILT_IN, Optional.empty());
        Pack.Metadata metadata = new Pack.Metadata(Component.literal(folder.toString()), PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of());
        PackSelectionConfig alwaysOnTop = new PackSelectionConfig(true, Pack.Position.TOP, true);
        return new Pack(location, new Pack.ResourcesSupplier() {
            @Override
            public PackResources openPrimary(PackLocationInfo info) {
                return new QuestsOnly(info, folder);
            }

            @Override
            public PackResources openFull(PackLocationInfo info, Pack.Metadata ignored) {
                return new QuestsOnly(info, folder);
            }
        }, metadata, alwaysOnTop);
    }

    /** The rest of the folder (recipes, tags, world generation...) is already loaded with the mod. */
    private static final class QuestsOnly extends PathPackResources {
        private QuestsOnly(PackLocationInfo location, Path root) {
            super(location, root);
        }

        @Override
        public @Nullable IoSupplier<InputStream> getResource(PackType type, ResourceLocation id) {
            return QuestFiles.Folder.contains(id.getPath()) ? super.getResource(type, id) : null;
        }

        @Override
        public void listResources(PackType type, String namespace, String path, ResourceOutput output) {
            if (QuestFiles.Folder.contains(path)) super.listResources(type, namespace, path, output);
        }
    }
}
