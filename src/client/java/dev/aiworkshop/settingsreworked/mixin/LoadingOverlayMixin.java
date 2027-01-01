package dev.aiworkshop.settingsreworked.mixin;

import dev.aiworkshop.settingsreworked.widget.Theme;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Dark loading screen in the Settings Reworked theme.
 *
 * Vanilla fills the splash with the red Mojang brand colour
 * (BRAND_BACKGROUND, or pure black when the vanilla dark-background
 * accessibility option is on) and draws a white progress bar. We keep
 * the Mojang Studios logo exactly as vanilla renders it and only
 * recolour the background to our charcoal and the progress bar to
 * our green accent. This covers the initial load and every resource
 * reload (language change, resource packs, F3+T), since all of them
 * go through LoadingOverlay.
 */
@Mixin(LoadingOverlay.class)
public abstract class LoadingOverlayMixin {

	@Redirect(
			method = "extractRenderState",
			at = @At(
					value = "INVOKE",
					target = "Ljava/util/function/IntSupplier;getAsInt()I"))
	private int settingsReworked$darkBackground(IntSupplier brandBackground) {
		return Theme.SIDEBAR;
	}

	@Redirect(
			method = "extractProgressBar",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/util/ARGB;color(IIII)I"))
	private int settingsReworked$accentProgressBar(int alpha, int red, int green, int blue) {
		return ARGB.color(alpha,
				(Theme.ACCENT >> 16) & 0xFF,
				(Theme.ACCENT >> 8) & 0xFF,
				Theme.ACCENT & 0xFF);
	}
}
