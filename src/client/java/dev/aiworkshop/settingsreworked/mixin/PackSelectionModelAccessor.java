package dev.aiworkshop.settingsreworked.mixin;

import java.util.function.Consumer;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.server.packs.repository.PackRepository;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads the repository and apply callback of a vanilla pack model. */
@Mixin(PackSelectionModel.class)
public interface PackSelectionModelAccessor {

	@Accessor("repository")
	PackRepository settingsReworked$getRepository();

	@Accessor("output")
	Consumer<PackRepository> settingsReworked$getOutput();
}
