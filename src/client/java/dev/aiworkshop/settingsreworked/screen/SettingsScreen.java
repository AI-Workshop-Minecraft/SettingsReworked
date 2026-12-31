package dev.aiworkshop.settingsreworked.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.aiworkshop.settingsreworked.SettingsReworkedClient;
import dev.aiworkshop.settingsreworked.widget.FlatButton;
import dev.aiworkshop.settingsreworked.widget.Theme;
import dev.aiworkshop.settingsreworked.widget.ToggleWidget;
import dev.aiworkshop.settingsreworked.widget.ValueSlider;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;

/**
 * Settings Reworked main screen: sidebar categories, live search,
 * real vanilla options wired through {@link Options}, and a keybinds
 * page with conflict highlighting and click-to-rebind.
 */
public class SettingsScreen extends Screen {

	private enum Category {
		GENERAL("General"), VIDEO("Video"), AUDIO("Audio"), CONTROLS("Controls"),
		KEYBINDS("Keybinds"), ACCESSIBILITY("Accessibility");

		final String label;

		Category(String label) {
			this.label = label;
		}
	}

	@FunctionalInterface
	private interface ControlFactory {
		AbstractWidget create(int x, int y, int width);
	}

	private record Row(Category category, String label, ControlFactory control, boolean wideControl) {
	}

	private final Screen parent;
	private final Options options;
	private final List<Row> allRows = new ArrayList<>();
	private final List<AbstractWidget> rowWidgets = new ArrayList<>();
	private final List<Row> visibleRows = new ArrayList<>();

	private Category category = Category.GENERAL;
	private String search = "";
	private int scrollOffset = 0;
	private KeyMapping listeningFor = null;

	// Layout, recomputed in init().
	private int panelX, panelY, panelW, panelH;
	private int contentX, contentY, contentW, contentH;
	private static final int SIDEBAR_W = 132;
	private static final int ROW_H = 30;
	private static final int HEADER_H = 52;
	private static final int FOOTER_H = 36;

	public SettingsScreen(Screen parent, Options options) {
		super(Component.literal("Settings Reworked"));
		this.parent = parent;
		this.options = options;
		buildRows();
	}

	// ---------------------------------------------------------------- rows

	private void buildRows() {
		// General
		slider(Category.GENERAL, "Field of view", 30, 110, 1, options.fov().get(),
				v -> String.valueOf(v.intValue()), v -> set(options.fov(), v.intValue()));
		cycle(Category.GENERAL, "GUI scale", guiScaleLabel(options.guiScale().get()),
				() -> cycleGuiScale());
		action(Category.GENERAL, "Language", "Open", () -> minecraft.setScreenAndShow(
				new LanguageSelectScreen(this, options, minecraft.getLanguageManager())));
		action(Category.GENERAL, "Resource packs", "Open", this::openResourcePacks);
		toggle(Category.GENERAL, "Fullscreen", options.fullscreen(), v -> {
			set(options.fullscreen(), v);
			minecraft.getWindow().setFullscreen(v);
			minecraft.getWindow().updateFullscreenIfChanged();
		});
		toggle(Category.GENERAL, "Pause on lost focus", null, null); // replaced below

		// Video
		slider(Category.VIDEO, "Render distance", 2, 32, 1, options.renderDistance().get(),
				v -> v.intValue() + " chunks", v -> set(options.renderDistance(), v.intValue()));
		slider(Category.VIDEO, "Simulation distance", 5, 32, 1, options.simulationDistance().get(),
				v -> v.intValue() + " chunks", v -> set(options.simulationDistance(), v.intValue()));
		slider(Category.VIDEO, "Max FPS", 10, 260, 10, options.framerateLimit().get(),
				v -> v.intValue() >= 260 ? "Unlimited" : String.valueOf(v.intValue()),
				v -> set(options.framerateLimit(), v.intValue()));
		slider(Category.VIDEO, "Brightness", 0, 100, 1, options.gamma().get() * 100,
				v -> v.intValue() + "%", v -> set(options.gamma(), v / 100.0));
		toggle(Category.VIDEO, "VSync", options.enableVsync(), v -> set(options.enableVsync(), v));
		toggle(Category.VIDEO, "Entity shadows", options.entityShadows(),
				v -> set(options.entityShadows(), v));
		toggle(Category.VIDEO, "View bobbing", options.bobView(), v -> set(options.bobView(), v));
		cycle(Category.VIDEO, "Particles", options.particles().get().caption().getString(),
				() -> cycleEnum(options.particles(),
						net.minecraft.server.level.ParticleStatus.values()));
		cycle(Category.VIDEO, "Clouds", options.cloudStatus().get().caption().getString(),
				() -> cycleEnum(options.cloudStatus(), net.minecraft.client.CloudStatus.values()));
		slider(Category.VIDEO, "Biome blend", 0, 7, 1, options.biomeBlendRadius().get(),
				v -> v.intValue() + "x" + v.intValue(),
				v -> set(options.biomeBlendRadius(), v.intValue()));
		slider(Category.VIDEO, "Entity distance", 50, 500, 25,
				options.entityDistanceScaling().get() * 100,
				v -> v.intValue() + "%", v -> set(options.entityDistanceScaling(), v / 100.0));
		slider(Category.VIDEO, "Menu background blur", 0, 10, 1,
				options.menuBackgroundBlurriness().get(),
				v -> String.valueOf(v.intValue()),
				v -> set(options.menuBackgroundBlurriness(), v.intValue()));

		// Audio: every vanilla sound source as an exact-percent slider.
		for (SoundSource source : SoundSource.values()) {
			String label = prettySoundSource(source);
			slider(Category.AUDIO, label, 0, 100, 1,
					options.getSoundSourceOptionInstance(source).get() * 100,
					v -> v.intValue() + "%",
					v -> set(options.getSoundSourceOptionInstance(source), v / 100.0));
		}
		toggle(Category.AUDIO, "Subtitles", options.showSubtitles(),
				v -> set(options.showSubtitles(), v));

		// Controls
		slider(Category.CONTROLS, "Mouse sensitivity", 0, 200, 1, options.sensitivity().get() * 200,
				v -> v.intValue() + "%", v -> set(options.sensitivity(), v / 200.0));
		slider(Category.CONTROLS, "Scroll sensitivity", 0, 100, 5,
				options.mouseWheelSensitivity().get() * 100,
				v -> v.intValue() + "%", v -> set(options.mouseWheelSensitivity(), v / 100.0));
		toggle(Category.CONTROLS, "Invert mouse Y", options.invertMouseY(),
				v -> set(options.invertMouseY(), v));
		toggle(Category.CONTROLS, "Auto jump", options.autoJump(), v -> set(options.autoJump(), v));
		toggle(Category.CONTROLS, "Toggle sprint", options.toggleSprint(),
				v -> set(options.toggleSprint(), v));
		toggle(Category.CONTROLS, "Toggle sneak", options.toggleCrouch(),
				v -> set(options.toggleCrouch(), v));
		toggle(Category.CONTROLS, "Toggle attack", options.toggleAttack(),
				v -> set(options.toggleAttack(), v));
		toggle(Category.CONTROLS, "Toggle use", options.toggleUse(),
				v -> set(options.toggleUse(), v));
		toggle(Category.CONTROLS, "Discrete scrolling", options.discreteMouseScroll(),
				v -> set(options.discreteMouseScroll(), v));

		// Accessibility
		toggle(Category.ACCESSIBILITY, "Subtitles", options.showSubtitles(),
				v -> set(options.showSubtitles(), v));
		cycle(Category.ACCESSIBILITY, "Narrator", options.narrator().get().getName().getString(),
				() -> cycleEnum(options.narrator(), net.minecraft.client.NarratorStatus.values()));
		toggle(Category.ACCESSIBILITY, "High contrast", options.highContrast(),
				v -> set(options.highContrast(), v));
		toggle(Category.ACCESSIBILITY, "Hide lightning flashes", options.hideLightningFlash(),
				v -> set(options.hideLightningFlash(), v));
		toggle(Category.ACCESSIBILITY, "Dark Mojang background", options.darkMojangStudiosBackground(),
				v -> set(options.darkMojangStudiosBackground(), v));
		slider(Category.ACCESSIBILITY, "Screen effect scale", 0, 100, 5,
				options.screenEffectScale().get() * 100,
				v -> v.intValue() + "%", v -> set(options.screenEffectScale(), v / 100.0));
		slider(Category.ACCESSIBILITY, "FOV effect scale", 0, 100, 5,
				options.fovEffectScale().get() * 100,
				v -> v.intValue() + "%", v -> set(options.fovEffectScale(), v / 100.0));
		slider(Category.ACCESSIBILITY, "Darkness effect scale", 0, 100, 5,
				options.darknessEffectScale().get() * 100,
				v -> v.intValue() + "%", v -> set(options.darknessEffectScale(), v / 100.0));
		slider(Category.ACCESSIBILITY, "Chat opacity", 0, 100, 5, options.chatOpacity().get() * 100,
				v -> v.intValue() + "%", v -> set(options.chatOpacity(), v / 100.0));
		slider(Category.ACCESSIBILITY, "Chat scale", 0, 100, 5, options.chatScale().get() * 100,
				v -> v.intValue() + "%", v -> set(options.chatScale(), v / 100.0));

		// Fix up the pause-on-lost-focus row (plain boolean field, not an OptionInstance).
		allRows.removeIf(row -> row.label().equals("Pause on lost focus"));
		allRows.add(5, new Row(Category.GENERAL, "Pause on lost focus",
				(x, y, w) -> new ToggleWidget(x + w - 36, y + 1, options.pauseOnLostFocus, v -> {
					options.pauseOnLostFocus = v;
					options.save();
				}), false));
	}

	private String prettySoundSource(SoundSource source) {
		String name = source.getName();
		return switch (name) {
			case "master" -> "Master volume";
			case "music" -> "Music";
			case "record" -> "Jukebox / note blocks";
			case "weather" -> "Weather";
			case "block" -> "Blocks";
			case "hostile" -> "Hostile creatures";
			case "neutral" -> "Friendly creatures";
			case "player" -> "Players";
			case "ambient" -> "Ambient / environment";
			case "voice" -> "Voice / speech";
			case "ui" -> "UI";
			default -> name;
		};
	}

	private <T> void set(OptionInstance<T> option, T value) {
		option.set(value);
		options.save();
	}

	private void slider(Category cat, String label, double min, double max, double step,
			double initial, java.util.function.Function<Double, String> formatter,
			Consumer<Double> onChange) {
		allRows.add(new Row(cat, label,
				(x, y, w) -> new ValueSlider(x, y, w, label, min, max, step, initial, formatter,
						onChange),
				true));
	}

	private void toggle(Category cat, String label, OptionInstance<Boolean> option,
			Consumer<Boolean> onChange) {
		if (option == null) {
			allRows.add(new Row(cat, label, (x, y, w) -> new ToggleWidget(x + w - 36, y + 1, false,
					v -> { }), false));
			return;
		}
		allRows.add(new Row(cat, label,
				(x, y, w) -> new ToggleWidget(x + w - 36, y + 1, option.get(), onChange), false));
	}

	private void cycle(Category cat, String label, String currentValue, Runnable onCycle) {
		allRows.add(new Row(cat, label, (x, y, w) -> new FlatButton(x + w - 110, y, 110, 20,
				Component.literal(currentValue), () -> {
					onCycle.run();
					rebuildWidgets();
				}), false));
	}

	private void action(Category cat, String label, String buttonText, Runnable onPress) {
		allRows.add(new Row(cat, label, (x, y, w) -> new FlatButton(x + w - 110, y, 110, 20,
				Component.literal(buttonText), onPress), false));
	}

	private <T extends Enum<T>> void cycleEnum(OptionInstance<T> option, T[] values) {
		int next = (option.get().ordinal() + 1) % values.length;
		set(option, values[next]);
		// Rebuild rows so cycle button labels show the new value.
		allRows.clear();
		buildRows();
	}

	private String guiScaleLabel(int scale) {
		return scale == 0 ? "Auto" : String.valueOf(scale);
	}

	private void cycleGuiScale() {
		int next = options.guiScale().get() + 1;
		if (next > 4) {
			next = 0;
		}
		set(options.guiScale(), next);
		minecraft.getWindow().setGuiScale(next);
		allRows.clear();
		buildRows();
	}

	private void openResourcePacks() {
		Path packDir = minecraft.gameDirectory.toPath().resolve("resourcepacks");
		minecraft.setScreenAndShow(new PackSelectionScreen(
				minecraft.getResourcePackRepository(),
				repository -> {
					options.updateResourcePacks(repository);
					minecraft.setScreenAndShow(this);
				},
				packDir,
				Component.literal("Resource packs")));
	}

	// ---------------------------------------------------------------- layout

	@Override
	protected void init() {
		panelW = Math.min(780, width - 32);
		panelH = Math.min(520, height - 32);
		panelX = (width - panelW) / 2;
		panelY = (height - panelH) / 2;
		contentX = panelX + SIDEBAR_W + 16;
		contentY = panelY + HEADER_H + 8;
		contentW = panelW - SIDEBAR_W - 32;
		contentH = panelH - HEADER_H - FOOTER_H - 16;

		// Search box.
		EditBox searchBox = new EditBox(font, panelX + SIDEBAR_W + 16, panelY + 14,
				panelW - SIDEBAR_W - 32, 22, Component.literal("Search settings"));
		searchBox.setHint(Component.literal("Search settings..."));
		searchBox.setValue(search);
		searchBox.setResponder(value -> {
			search = value;
			scrollOffset = 0;
			refreshRows();
		});
		addRenderableWidget(searchBox);

		// Sidebar categories.
		int sideY = panelY + HEADER_H + 8;
		for (Category cat : Category.values()) {
			FlatButton button = new FlatButton(panelX + 10, sideY, SIDEBAR_W - 20, 24,
					Component.literal(cat.label), () -> {
						category = cat;
						search = "";
						scrollOffset = 0;
						rebuildWidgets();
					}).alignLeft(true).selected(cat == category && search.isEmpty());
			addRenderableWidget(button);
			sideY += 30;
		}

		// Footer actions.
		int footerY = panelY + panelH - FOOTER_H + 6;
		addRenderableWidget(new FlatButton(panelX + 10, footerY, 130, 24,
				Component.literal("Vanilla settings"), () -> {
					SettingsReworkedClient.bypassNextOptionsScreen = true;
					minecraft.setScreenAndShow(new OptionsScreen(parent, options));
				}));
		addRenderableWidget(new FlatButton(panelX + panelW - 110, footerY, 100, 24,
				Component.literal("Done"), this::onClose));

		refreshRows();
	}

	private boolean searching() {
		return !search.isBlank();
	}

	private void refreshRows() {
		for (AbstractWidget widget : rowWidgets) {
			removeWidget(widget);
		}
		rowWidgets.clear();
		visibleRows.clear();

		String query = search.trim().toLowerCase();
		if (category == Category.KEYBINDS && !searching()) {
			addKeybindRows("");
		} else {
			for (Row row : allRows) {
				boolean matches = searching()
						? row.label().toLowerCase().contains(query)
						: row.category() == category;
				if (matches) {
					visibleRows.add(row);
				}
			}
			if (searching()) {
				addKeybindRows(query);
			}
		}
		layoutRows();
	}

	private void addKeybindRows(String query) {
		Map<InputConstants.Key, Integer> keyUseCount = new HashMap<>();
		for (KeyMapping mapping : options.keyMappings) {
			if (!mapping.isUnbound()) {
				keyUseCount.merge(keyOf(mapping), 1, Integer::sum);
			}
		}
		for (KeyMapping mapping : options.keyMappings) {
			String label = Component.translatable(mapping.getName()).getString();
			if (!query.isEmpty() && !label.toLowerCase().contains(query)) {
				continue;
			}
			boolean conflict = !mapping.isUnbound()
					&& keyUseCount.getOrDefault(keyOf(mapping), 0) > 1;
			visibleRows.add(new Row(Category.KEYBINDS, label, (x, y, w) -> {
				boolean listening = listeningFor == mapping;
				String keyText = listening ? "> press a key <"
						: mapping.getTranslatedKeyMessage().getString();
				FlatButton keyButton = new FlatButton(x + w - 170, y, 110, 20,
						Component.literal(keyText), () -> {
							listeningFor = mapping;
							refreshRows();
						});
				if (conflict || listening) {
					keyButton.textColor(listening ? Theme.WARNING : Theme.CONFLICT);
				}
				// The reset button rides along as a second widget via rowWidgets.
				FlatButton reset = new FlatButton(x + w - 54, y, 54, 20,
						Component.literal("Reset"), () -> {
							mapping.setKey(mapping.getDefaultKey());
							KeyMapping.resetMapping();
							options.save();
							refreshRows();
						});
				reset.active = !mapping.isDefault();
				rowWidgets.add(reset);
				addRenderableWidget(reset);
				return keyButton;
			}, false));
		}
	}

	private InputConstants.Key keyOf(KeyMapping mapping) {
		return InputConstants.getKey(mapping.saveString());
	}

	private void layoutRows() {
		int maxScroll = Math.max(0, visibleRows.size() * ROW_H - contentH);
		scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));
		for (int i = 0; i < visibleRows.size(); i++) {
			Row row = visibleRows.get(i);
			int rowY = contentY + i * ROW_H - scrollOffset;
			int controlWidth = row.wideControl() ? Math.min(230, contentW) : contentW;
			int controlX = row.wideControl() ? contentX + contentW - controlWidth : contentX;
			AbstractWidget widget = row.control().create(controlX, rowY + 5, controlWidth);
			widget.setVisible(rowY + ROW_H > contentY && rowY < contentY + contentH);
			rowWidgets.add(widget);
			addRenderableWidget(widget);
		}
	}

	private void relayoutOnScroll() {
		for (AbstractWidget widget : rowWidgets) {
			removeWidget(widget);
		}
		rowWidgets.clear();
		layoutRows();
	}

	// ---------------------------------------------------------------- input

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (mouseX >= contentX && mouseX <= contentX + contentW
				&& mouseY >= contentY && mouseY <= contentY + contentH) {
			scrollOffset -= (int) (scrollY * ROW_H);
			relayoutOnScroll();
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (listeningFor != null) {
			if (event.key() == InputConstants.KEY_ESCAPE) {
				listeningFor = null;
			} else if (event.key() == InputConstants.KEY_DELETE
					|| event.key() == InputConstants.KEY_BACKSPACE) {
				listeningFor.setKey(InputConstants.UNKNOWN);
				finishRebind();
			} else {
				listeningFor.setKey(InputConstants.getKey(event));
				finishRebind();
			}
			refreshRows();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (listeningFor != null) {
			listeningFor.setKey(InputConstants.Type.MOUSE.getOrCreate(event.button()));
			finishRebind();
			refreshRows();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	private void finishRebind() {
		listeningFor = null;
		KeyMapping.resetMapping();
		options.save();
	}

	@Override
	public void onClose() {
		options.save();
		minecraft.setScreenAndShow(parent);
	}

	// ---------------------------------------------------------------- render

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		// No extractBackground here: Screen.extractRenderStateWithTooltipAndSubtitles
		// already drew (and blurred) the background before calling this. Calling it
		// again crashes with "Can only blur once per frame" in 26.4.1.
		// Panel + sidebar.
		graphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, Theme.PANEL);
		graphics.outline(panelX, panelY, panelW, panelH, Theme.PANEL_BORDER);
		graphics.fill(panelX, panelY, panelX + SIDEBAR_W, panelY + panelH, Theme.SIDEBAR);
		graphics.verticalLine(panelX + SIDEBAR_W, panelY, panelY + panelH, Theme.PANEL_BORDER);
		graphics.text(font, "Settings", panelX + 16, panelY + 16, Theme.TEXT);
		graphics.text(font, "Reworked", panelX + 16, panelY + 28, Theme.ACCENT);

		// Row backgrounds + labels, clipped to the content area.
		graphics.enableScissor(contentX - 6, contentY, contentX + contentW + 6, contentY + contentH);
		for (int i = 0; i < visibleRows.size(); i++) {
			Row row = visibleRows.get(i);
			int rowY = contentY + i * ROW_H - scrollOffset;
			if (rowY + ROW_H < contentY || rowY > contentY + contentH) {
				continue;
			}
			graphics.fill(contentX - 6, rowY + 2, contentX + contentW + 6, rowY + ROW_H - 2,
					i % 2 == 0 ? Theme.ROW : Theme.PANEL);
			String label = row.label();
			if (searching() && row.category() != category) {
				label = label + "  (" + row.category().label + ")";
			}
			graphics.text(font, label, contentX + 2, rowY + 11, Theme.TEXT);
		}
		if (visibleRows.isEmpty()) {
			graphics.text(font, "No settings match \"" + search + "\"",
					contentX + 2, contentY + 10, Theme.TEXT_DIM);
		}
		graphics.disableScissor();

		// Scrollbar.
		int totalH = visibleRows.size() * ROW_H;
		if (totalH > contentH) {
			int barX = panelX + panelW - 8;
			int barH = Math.max(24, contentH * contentH / totalH);
			int barY = contentY + (contentH - barH) * scrollOffset / Math.max(1, totalH - contentH);
			graphics.fill(barX, contentY, barX + 4, contentY + contentH, Theme.CONTROL);
			graphics.fill(barX, barY, barX + 4, barY + barH, Theme.ACCENT_DIM);
		}

		super.extractRenderState(graphics);
	}
}
