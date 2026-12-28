package io.github.gcjojo.questslib.mixin;

import io.github.gcjojo.questslib.editor.EditorOutput;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.RepositorySource;
import net.minecraft.server.packs.repository.ServerPacksSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Loads the output folder of the quest editor as a datapack. Does nothing without the property of {@link EditorOutput}. */
@Mixin(PackRepository.class)
public class PackRepositoryMixin {
    @Shadow
    @Final
    @Mutable
    private Set<RepositorySource> sources;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void questslib$addEditorOutput(RepositorySource[] initialSources, CallbackInfo ci) {
        // The resource packs of the client use this class too
        if (sources.stream().noneMatch(source -> source instanceof ServerPacksSource)) return;

        RepositorySource output = EditorOutput.repositorySource();
        if (output == null) return;

        sources = new LinkedHashSet<>(sources);
        sources.add(output);
    }

    // The game puts the datapacks added to an existing world after this one, so they would hide the files of the project
    @Inject(method = "rebuildSelected", at = @At("RETURN"), cancellable = true)
    private void questslib$keepEditorOutputOnTop(Collection<String> ids, CallbackInfoReturnable<List<Pack>> cir) {
        cir.setReturnValue(EditorOutput.moveToTop(cir.getReturnValue()));
    }
}
