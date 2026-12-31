package dev.aiworkshop.settingsreworked;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Settings Reworked: a cleaner settings screen for Minecraft.
 * Built by AI Workshop. The vanilla Options screen is intercepted in
 * {@code MinecraftMixin} and replaced with our screen; the vanilla
 * screen stays reachable through the "Vanilla settings" button.
 */
public class SettingsReworkedClient implements ClientModInitializer {
	public static final String MOD_ID = "settingsreworked";
	public static final Logger LOGGER = LoggerFactory.getLogger("Settings Reworked");

	/** When true, the next OptionsScreen is let through untouched. */
	public static boolean bypassNextOptionsScreen = false;

	@Override
	public void onInitializeClient() {
		LOGGER.info("Settings Reworked loaded");
	}
}
