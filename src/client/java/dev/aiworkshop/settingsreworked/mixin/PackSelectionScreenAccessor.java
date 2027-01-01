package dev.aiworkshop.settingsreworked.mixin;

import java.nio.file.Path;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads the model and pack folder of a vanilla pack selection screen. */
@Mixin(PackSelectionScreen.class)
public interface PackSelectionScreenAccessor {

	@Accessor("model")
	PackSelectionModel settingsReworked$getModel();

	@Accessor("packDir")
	Path settingsReworked$getPackDir();
}
