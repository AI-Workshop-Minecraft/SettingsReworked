package dev.aiworkshop.settingsreworked.mixin;

import dev.aiworkshop.settingsreworked.SettingsReworkedClient;
import dev.aiworkshop.settingsreworked.screen.LanguageScreen;
import dev.aiworkshop.settingsreworked.screen.ResourcePackScreen;
import dev.aiworkshop.settingsreworked.screen.SettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Replaces the vanilla Options screen with Settings Reworked wherever
 * it is opened from (title screen, pause menu, ...).
 *
 * In 26.4.1 vanilla opens screens through Gui#setScreen; the title and
 * pause screens call it directly with a new OptionsScreen.
 * Minecraft#setScreenAndShow only delegates to Gui#setScreen and is
 * not on that path, so intercepting it (as 0.0.1 did) never triggered.
 * The screen the player came from is preserved as the parent screen.
 */
@Mixin(Gui.class)
public abstract class GuiMixin {

	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen settingsReworked$replaceOptionsScreen(Screen screen) {
		if (screen instanceof OptionsScreen optionsScreen) {
			if (SettingsReworkedClient.bypassNextOptionsScreen) {
				SettingsReworkedClient.bypassNextOptionsScreen = false;
				return screen;
			}
			SettingsReworkedClient.LOGGER.info("Replacing vanilla Options screen with Settings Reworked");
			return new SettingsScreen(optionsScreen.getLastScreen(), Minecraft.getInstance().options);
		}
		if (screen instanceof LanguageSelectScreen languageScreen) {
			// Vanilla language picker opened from elsewhere (e.g. the
			// vanilla Options screen): swap in the themed picker,
			// keeping the screen the player came from as parent.
			Screen parent = ((OptionsSubScreenAccessor) languageScreen)
					.settingsReworked$getLastScreen();
			SettingsReworkedClient.LOGGER.info(
					"Replacing vanilla Language screen with Settings Reworked");
			return new LanguageScreen(parent, Minecraft.getInstance().options);
		}
		if (screen instanceof PackSelectionScreen packScreen) {
			// Vanilla resource pack screen opened from elsewhere (e.g.
			// the vanilla Options screen): swap in the themed screen
			// with the same repository, apply callback and pack folder.
			// The callback returns to the previous screen on Done.
			PackSelectionScreenAccessor screenAccess =
					(PackSelectionScreenAccessor) packScreen;
			PackSelectionModelAccessor modelAccess = (PackSelectionModelAccessor)
					(Object) screenAccess.settingsReworked$getModel();
			SettingsReworkedClient.LOGGER.info(
					"Replacing vanilla Resource packs screen with Settings Reworked");
			return new ResourcePackScreen(
					modelAccess.settingsReworked$getRepository(),
					modelAccess.settingsReworked$getOutput(),
					screenAccess.settingsReworked$getPackDir());
		}
		return screen;
	}
}
