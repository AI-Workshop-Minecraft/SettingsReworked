package dev.aiworkshop.settingsreworked.mixin;

import dev.aiworkshop.settingsreworked.SettingsReworkedClient;
import dev.aiworkshop.settingsreworked.screen.SettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Replaces the vanilla Options screen with Settings Reworked wherever
 * it is opened from (title screen, pause menu, ...). The screen the
 * player came from is preserved as the parent screen.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {

	@ModifyVariable(method = "setScreenAndShow", at = @At("HEAD"), argsOnly = true)
	private Screen settingsReworked$replaceOptionsScreen(Screen screen) {
		if (screen instanceof OptionsScreen optionsScreen) {
			if (SettingsReworkedClient.bypassNextOptionsScreen) {
				SettingsReworkedClient.bypassNextOptionsScreen = false;
				return screen;
			}
			Minecraft minecraft = (Minecraft) (Object) this;
			return new SettingsScreen(optionsScreen.getLastScreen(), minecraft.options);
		}
		return screen;
	}
}
