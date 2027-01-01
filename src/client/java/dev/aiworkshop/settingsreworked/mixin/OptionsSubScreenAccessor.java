package dev.aiworkshop.settingsreworked.mixin;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads the parent screen of a vanilla options sub-screen. */
@Mixin(OptionsSubScreen.class)
public interface OptionsSubScreenAccessor {

	@Accessor("lastScreen")
	Screen settingsReworked$getLastScreen();
}
