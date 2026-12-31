package dev.aiworkshop.settingsreworked.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.aiworkshop.settingsreworked.SettingsReworkedClient;
import dev.aiworkshop.settingsreworked.widget.DropdownWidget;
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
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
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
		AbstractWidget create(int x, int y, int width, int height);
	}

	private record Row(Category category, String label, ControlFactory control, boolean wideControl) {
	}

	private final Screen parent;
	private final Options options;
	private final List<Row> allRows = new ArrayList<>();
	private final List<AbstractWidget> rowWidgets = new ArrayList<>();
	private final List<Row> visibleRows = new ArrayList<>();

	private Category category = Category.GENERAL;
	private DropdownWidget openDropdown = null;
	private int dropdownScroll = 0;
	private double lastMouseX = -1;
	private double lastMouseY = -1;
	private String search = "";
	private int scrollOffset = 0;
	private KeyMapping listeningFor = null;

	// Layout, recomputed in init().
	private int panelX, panelY, panelW, panelH;
	private int contentX, contentY, contentW, contentH;
	// Responsive layout, recomputed from the scaled screen size in init()
	// so the panel adapts to GUI scale instead of overflowing at small sizes.
	private int sidebarW = 132;
	private int rowH = 30;
	private int headerH = 52;
	private int footerH = 36;
	private int controlH = 20;
	private boolean compact = false;
	private boolean tiny = false;

	public SettingsScreen(Screen parent, Options options) {
		super(Component.literal("Settings Reworked"));
		this.parent = parent;
		this.options = options;
		buildRows();
	}

	// ---------------------------------------------------------------- rows

	private void buildRows() {
		// General
		slider(Category.GENERAL, "Field of view", 30, 110, 1, () -> options.fov().get(),
				v -> String.valueOf(v.intValue()), v -> set(options.fov(), v.intValue()));
		// Dropdown index IS the vanilla guiScale value: Auto=0, 1=1,
		// 2=2, 3=3, 4=4. Display reads options.guiScale() live via the
		// supplier; selecting writes that exact value and lets vanilla
		// resizeGui() apply it (calculateScale(option), so Auto and
		// too-large scales clamp the same way vanilla does). Do NOT call
		// window.setGuiScale(index) directly: for Auto that is
		// setGuiScale(0), a division by zero in the scaled-size math.
		dropdown(Category.GENERAL, "GUI scale",
				List.of("Auto", "1", "2", "3", "4"),
				() -> clamp(options.guiScale().get(), 0, 4),
				index -> {
					set(options.guiScale(), index);
					// Re-init at the new scaled size so the layout adapts
					// instead of staying at the old size or vanishing.
					minecraft.resizeGui();
					rebuildWidgets();
				});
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
		slider(Category.VIDEO, "Render distance", 2, 32, 1, () -> options.renderDistance().get(),
				v -> v.intValue() + " chunks", v -> set(options.renderDistance(), v.intValue()));
		slider(Category.VIDEO, "Simulation distance", 5, 32, 1, () -> options.simulationDistance().get(),
				v -> v.intValue() + " chunks", v -> set(options.simulationDistance(), v.intValue()));
		slider(Category.VIDEO, "Max FPS", 10, 260, 10, () -> options.framerateLimit().get(),
				v -> v.intValue() >= 260 ? "Unlimited" : String.valueOf(v.intValue()),
				v -> set(options.framerateLimit(), v.intValue()));
		slider(Category.VIDEO, "Brightness", 0, 100, 1, () -> options.gamma().get() * 100,
				v -> v.intValue() + "%", v -> set(options.gamma(), v / 100.0));
		toggle(Category.VIDEO, "VSync", options.enableVsync(), v -> set(options.enableVsync(), v));
		toggle(Category.VIDEO, "Entity shadows", options.entityShadows(),
				v -> set(options.entityShadows(), v));
		toggle(Category.VIDEO, "View bobbing", options.bobView(), v -> set(options.bobView(), v));
		enumDropdown(Category.VIDEO, "Particles", options.particles(),
				net.minecraft.server.level.ParticleStatus.values(),
				v -> v.caption().getString());
		enumDropdown(Category.VIDEO, "Clouds", options.cloudStatus(),
				net.minecraft.client.CloudStatus.values(),
				v -> v.caption().getString());
		slider(Category.VIDEO, "Biome blend", 0, 7, 1, () -> options.biomeBlendRadius().get(),
				v -> v.intValue() + "x" + v.intValue(),
				v -> set(options.biomeBlendRadius(), v.intValue()));
		slider(Category.VIDEO, "Entity distance", 50, 500, 25,
				() -> options.entityDistanceScaling().get() * 100,
				v -> v.intValue() + "%", v -> set(options.entityDistanceScaling(), v / 100.0));
		slider(Category.VIDEO, "Menu background blur", 0, 10, 1,
				() -> options.menuBackgroundBlurriness().get(),
				v -> String.valueOf(v.intValue()),
				v -> set(options.menuBackgroundBlurriness(), v.intValue()));

		// Audio: every vanilla sound source as an exact-percent slider.
		for (SoundSource source : SoundSource.values()) {
			String label = prettySoundSource(source);
			slider(Category.AUDIO, label, 0, 100, 1,
					() -> options.getSoundSourceOptionInstance(source).get() * 100,
					v -> v.intValue() + "%",
					v -> set(options.getSoundSourceOptionInstance(source), v / 100.0));
		}
		toggle(Category.AUDIO, "Subtitles", options.showSubtitles(),
				v -> set(options.showSubtitles(), v));

		// Controls
		slider(Category.CONTROLS, "Mouse sensitivity", 0, 200, 1, () -> options.sensitivity().get() * 200,
				v -> v.intValue() + "%", v -> set(options.sensitivity(), v / 200.0));
		slider(Category.CONTROLS, "Scroll sensitivity", 0, 100, 5,
				() -> options.mouseWheelSensitivity().get() * 100,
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
		enumDropdown(Category.ACCESSIBILITY, "Narrator", options.narrator(),
				net.minecraft.client.NarratorStatus.values(),
				v -> v.getName().getString());
		toggle(Category.ACCESSIBILITY, "High contrast", options.highContrast(),
				v -> set(options.highContrast(), v));
		toggle(Category.ACCESSIBILITY, "Hide lightning flashes", options.hideLightningFlash(),
				v -> set(options.hideLightningFlash(), v));
		toggle(Category.ACCESSIBILITY, "Dark Mojang background", options.darkMojangStudiosBackground(),
				v -> set(options.darkMojangStudiosBackground(), v));
		slider(Category.ACCESSIBILITY, "Screen effect scale", 0, 100, 5,
				() -> options.screenEffectScale().get() * 100,
				v -> v.intValue() + "%", v -> set(options.screenEffectScale(), v / 100.0));
		slider(Category.ACCESSIBILITY, "FOV effect scale", 0, 100, 5,
				() -> options.fovEffectScale().get() * 100,
				v -> v.intValue() + "%", v -> set(options.fovEffectScale(), v / 100.0));
		slider(Category.ACCESSIBILITY, "Darkness effect scale", 0, 100, 5,
				() -> options.darknessEffectScale().get() * 100,
				v -> v.intValue() + "%", v -> set(options.darknessEffectScale(), v / 100.0));
		slider(Category.ACCESSIBILITY, "Chat opacity", 0, 100, 5, () -> options.chatOpacity().get() * 100,
				v -> v.intValue() + "%", v -> set(options.chatOpacity(), v / 100.0));
		slider(Category.ACCESSIBILITY, "Chat scale", 0, 100, 5, () -> options.chatScale().get() * 100,
				v -> v.intValue() + "%", v -> set(options.chatScale(), v / 100.0));

		// Fix up the pause-on-lost-focus row (plain boolean field, not an OptionInstance).
		allRows.removeIf(row -> row.label().equals("Pause on lost focus"));
		allRows.add(5, new Row(Category.GENERAL, "Pause on lost focus",
				(x, y, w, h) -> new ToggleWidget(x + w - 36, y, h, options.pauseOnLostFocus, v -> {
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
			DoubleSupplier initial, java.util.function.Function<Double, String> formatter,
			Consumer<Double> onChange) {
		// Read the current option value every time the widget is created.
		// Capturing it once in buildRows() goes stale: refreshRows() and
		// rebuildWidgets() recreate widgets, and a captured initial value
		// would show the old setting after the user changed it.
		allRows.add(new Row(cat, label,
				(x, y, w, h) -> new ValueSlider(x, y, w, h, label, min, max, step,
						initial.getAsDouble(), formatter, onChange),
				true));
	}

	private void toggle(Category cat, String label, OptionInstance<Boolean> option,
			Consumer<Boolean> onChange) {
		if (option == null) {
			allRows.add(new Row(cat, label, (x, y, w, h) -> new ToggleWidget(x + w - 36, y, h, false,
					v -> { }), false));
			return;
		}
		allRows.add(new Row(cat, label,
				(x, y, w, h) -> new ToggleWidget(x + w - 36, y, h, option.get(), onChange), false));
	}

	private void dropdown(Category cat, String label, List<String> choices,
			IntSupplier selected, Consumer<Integer> onSelect) {
		// Same stale-capture trap as sliders: the selected index must be
		// read from the live option at widget creation, not captured in
		// buildRows(). GUI scale rebuilds widgets right after selecting,
		// so a captured index showed "Auto" while the scale was already 3.
		allRows.add(new Row(cat, label, (x, y, w, h) -> {
			DropdownWidget[] self = new DropdownWidget[1];
			self[0] = new DropdownWidget(x + w - buttonW(w), y, buttonW(w), h,
					choices, clamp(selected.getAsInt(), 0, choices.size() - 1),
					onSelect, () -> toggleDropdown(self[0]));
			return self[0];
		}, false));
	}

	private <T extends Enum<T>> void enumDropdown(Category cat, String label,
			OptionInstance<T> option, T[] values,
			java.util.function.Function<T, String> labelFn) {
		List<String> choices = new ArrayList<>();
		for (T value : values) {
			choices.add(labelFn.apply(value));
		}
		dropdown(cat, label, choices, () -> option.get().ordinal(),
				index -> set(option, values[index]));
	}

	private void toggleDropdown(DropdownWidget dropdown) {
		if (openDropdown == dropdown) {
			closeDropdown();
		} else {
			closeDropdown();
			openDropdown = dropdown;
			dropdown.setOpen(true);
			dropdownScroll = 0;
		}
	}

	private void closeDropdown() {
		if (openDropdown != null) {
			openDropdown.setOpen(false);
			openDropdown = null;
		}
	}

	private void action(Category cat, String label, String buttonText, Runnable onPress) {
		allRows.add(new Row(cat, label, (x, y, w, h) -> new FlatButton(x + w - buttonW(w), y,
				buttonW(w), h, Component.literal(buttonText), onPress), false));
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

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	private static int buttonW(int rowWidth) {
		return clamp(rowWidth * 38 / 100, 64, 110);
	}

	// ---------------------------------------------------------------- layout

	@Override
	protected void init() {
		tiny = width < 300 || height < 180;
		int margin = tiny ? 4 : (width < 520 || height < 320) ? 8 : 16;
		panelW = Math.min(780, width - margin * 2);
		panelH = Math.min(520, height - margin * 2);
		panelX = (width - panelW) / 2;
		panelY = (height - panelH) / 2;
		compact = tiny || panelH < 340 || panelW < 560;
		sidebarW = tiny ? 58 : clamp(panelW * 30 / 100, 96, 132);
		headerH = tiny ? 22 : compact ? 34 : 52;
		footerH = tiny ? 22 : compact ? 28 : 36;
		rowH = tiny ? 20 : compact ? 24 : 30;
		controlH = tiny ? 14 : compact ? 16 : 20;
		int pad = tiny ? 4 : 6;
		contentX = panelX + sidebarW + (tiny ? 8 : 12);
		contentY = panelY + headerH + pad;
		contentW = panelW - sidebarW - (tiny ? 16 : 24);
		contentH = panelH - headerH - footerH - pad * 2;

		// Search box.
		int searchH = tiny ? 14 : compact ? 16 : 22;
		EditBox searchBox = new EditBox(font, contentX, panelY + (headerH - searchH) / 2,
				contentW, searchH, Component.literal("Search settings"));
		searchBox.setHint(Component.literal("Search settings..."));
		searchBox.setValue(search);
		searchBox.setResponder(value -> {
			search = value;
			scrollOffset = 0;
			refreshRows();
		});
		addRenderableWidget(searchBox);

		// Sidebar categories, sized to always fit above the footer.
		int gap = tiny ? 1 : compact ? 3 : 6;
		int catH = Math.min(24, (contentH - gap * (Category.values().length - 1))
				/ Category.values().length);
		int sideY = contentY;
		for (Category cat : Category.values()) {
			FlatButton button = new FlatButton(panelX + 8, sideY, sidebarW - 16, catH,
					Component.literal(cat.label), () -> {
						category = cat;
						search = "";
						scrollOffset = 0;
						rebuildWidgets();
					}).alignLeft(true).selected(cat == category && search.isEmpty());
			addRenderableWidget(button);
			sideY += catH + gap;
		}

		// Footer actions.
		int footerY = panelY + panelH - footerH + 4;
		int footerBtnH = footerH - 8;
		addRenderableWidget(new FlatButton(panelX + 8, footerY, sidebarW - 16, footerBtnH,
				Component.literal(tiny ? "Vanilla" : "Vanilla settings"), () -> {
					SettingsReworkedClient.bypassNextOptionsScreen = true;
					minecraft.setScreenAndShow(new OptionsScreen(parent, options));
				}));
		addRenderableWidget(new FlatButton(panelX + panelW - (tiny ? 64 : 88), footerY,
				tiny ? 56 : 80, footerBtnH,
				Component.literal("Done"), this::onClose));

		refreshRows();
	}

	private boolean searching() {
		return !search.isBlank();
	}

	private void refreshRows() {
		closeDropdown();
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
			visibleRows.add(new Row(Category.KEYBINDS, label, (x, y, w, h) -> {
				boolean listening = listeningFor == mapping;
				String keyText = listening ? "> press a key <"
						: mapping.getTranslatedKeyMessage().getString();
				int resetW = clamp(w * 18 / 100, 40, 54);
				int keyW = clamp(w * 38 / 100, 70, 110);
				FlatButton keyButton = new FlatButton(x + w - resetW - 6 - keyW, y, keyW, h,
						Component.literal(keyText), () -> {
							listeningFor = mapping;
							refreshRows();
						});
				if (conflict || listening) {
					keyButton.textColor(listening ? Theme.WARNING : Theme.CONFLICT);
				}
				// The reset button rides along as a second widget via rowWidgets.
				FlatButton reset = new FlatButton(x + w - resetW, y, resetW, h,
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
		int maxScroll = Math.max(0, visibleRows.size() * rowH - contentH);
		scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));
		for (int i = 0; i < visibleRows.size(); i++) {
			Row row = visibleRows.get(i);
			int rowY = contentY + i * rowH - scrollOffset;
			int controlWidth = row.wideControl()
					? clamp(contentW * 45 / 100, 90, 230) : contentW;
			int controlX = row.wideControl() ? contentX + contentW - controlWidth : contentX;
			int widgetsBefore = rowWidgets.size();
			AbstractWidget widget = row.control().create(controlX,
					rowY + (rowH - controlH) / 2, controlWidth, controlH);
			// Only fully visible rows render; partial rows at the scroll edge
			// would draw controls outside the content area. Applies to extra
			// widgets a row creates too (keybind Reset).
			boolean fullyVisible = rowY >= contentY && rowY + rowH <= contentY + contentH;
			widget.setVisible(fullyVisible);
			for (int j = widgetsBefore; j < rowWidgets.size(); j++) {
				rowWidgets.get(j).setVisible(fullyVisible);
			}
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
		if (openDropdown != null) {
			int[] geo = dropdownGeometry();
			if (mouseX >= geo[0] && mouseX <= geo[0] + geo[2]
					&& mouseY >= geo[1] && mouseY <= geo[1] + geo[3]) {
				int maxScroll = Math.max(0, openDropdown.options().size() - geo[4]);
				dropdownScroll = clamp(dropdownScroll - (int) Math.signum(scrollY), 0, maxScroll);
				return true;
			}
		}
		if (mouseX >= contentX && mouseX <= contentX + contentW
				&& mouseY >= contentY && mouseY <= contentY + contentH) {
			scrollOffset -= (int) (scrollY * rowH);
			relayoutOnScroll();
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (openDropdown != null && event.key() == InputConstants.KEY_ESCAPE) {
			closeDropdown();
			return true;
		}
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
		if (openDropdown != null) {
			int[] geo = dropdownGeometry();
			double mx = event.x();
			double my = event.y();
			DropdownWidget dropdown = openDropdown;
			if (mx >= geo[0] && mx <= geo[0] + geo[2] && my >= geo[1] && my <= geo[1] + geo[3]) {
				int index = dropdownScroll + (int) ((my - geo[1]) / geo[5]);
				closeDropdown();
				if (index >= 0 && index < dropdown.options().size()) {
					dropdown.select(index);
				}
				return true;
			}
			// Clicking the dropdown itself toggles via its onClick; anywhere
			// else just closes without clicking through.
			boolean onButton = mx >= dropdown.getX() && mx <= dropdown.getX() + dropdown.getWidth()
					&& my >= dropdown.getY() && my <= dropdown.getY() + dropdown.getHeight();
			if (!onButton) {
				closeDropdown();
				return true;
			}
		}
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

	@Override
	public void mouseMoved(double mouseX, double mouseY) {
		lastMouseX = mouseX;
		lastMouseY = mouseY;
		super.mouseMoved(mouseX, mouseY);
	}

	/** x, y, width, height, visibleItems, itemHeight for the open dropdown list. */
	private int[] dropdownGeometry() {
		DropdownWidget d = openDropdown;
		int itemH = Math.max(14, controlH);
		int below = panelY + panelH - 4 - (d.getY() + d.getHeight());
		int above = d.getY() - (panelY + 4);
		boolean openUp = below < Math.min(d.options().size(), 8) * itemH && above > below;
		int space = openUp ? above : below;
		int visible = Math.max(1, Math.min(Math.min(d.options().size(), 8), space / itemH));
		int listH = visible * itemH;
		int listY = openUp ? d.getY() - listH : d.getY() + d.getHeight();
		return new int[] {d.getX(), listY, d.getWidth(), listH, visible, itemH};
	}

	private String truncate(String text, int maxWidth) {
		if (font.width(text) <= maxWidth) {
			return text;
		}
		String ellipsis = "...";
		int end = text.length();
		while (end > 0 && font.width(text.substring(0, end) + ellipsis) > maxWidth) {
			end--;
		}
		return text.substring(0, end) + ellipsis;
	}

	// ---------------------------------------------------------------- render

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		// No extractBackground here: Screen.extractRenderStateWithTooltipAndSubtitles
		// already drew (and blurred) the background before calling this. Calling it
		// again crashes with "Can only blur once per frame" in 26.4.1.
		// Panel + sidebar.
		graphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, Theme.PANEL);
		graphics.fill(panelX, panelY, panelX + sidebarW, panelY + panelH, Theme.SIDEBAR);
		graphics.outline(panelX, panelY, panelW, panelH, Theme.PANEL_BORDER);
		graphics.verticalLine(panelX + sidebarW, panelY, panelY + panelH, Theme.PANEL_BORDER);
		if (compact) {
			graphics.text(font, truncate("Settings Reworked", sidebarW - 16),
					panelX + 8, panelY + (headerH - 8) / 2, Theme.TEXT);
		} else {
			graphics.text(font, "Settings", panelX + 16, panelY + 14, Theme.TEXT);
			graphics.text(font, "Reworked", panelX + 16, panelY + 26, Theme.ACCENT);
		}

		// Row backgrounds + labels, clipped to the content area.
		graphics.enableScissor(contentX - 6, contentY, contentX + contentW + 6, contentY + contentH);
		for (int i = 0; i < visibleRows.size(); i++) {
			Row row = visibleRows.get(i);
			int rowY = contentY + i * rowH - scrollOffset;
			if (rowY + rowH < contentY || rowY > contentY + contentH) {
				continue;
			}
			graphics.fill(contentX - 6, rowY + 2, contentX + contentW + 6, rowY + rowH - 2,
					i % 2 == 0 ? Theme.ROW : Theme.PANEL);
			String label = row.label();
			if (searching() && row.category() != category) {
				label = label + "  (" + row.category().label + ")";
			}
			graphics.text(font, truncate(label, Math.min(contentW * 52 / 100, contentW - clamp(contentW * 45 / 100, 90, 230) - 10)),
					contentX + 2, rowY + (rowH - 8) / 2, Theme.TEXT);
		}
		if (visibleRows.isEmpty()) {
			graphics.text(font, "No settings match \"" + search + "\"",
					contentX + 2, contentY + 10, Theme.TEXT_DIM);
		}
		graphics.disableScissor();

		// Scrollbar.
		int totalH = visibleRows.size() * rowH;
		if (totalH > contentH) {
			int barX = panelX + panelW - 8;
			int barH = Math.max(24, contentH * contentH / totalH);
			int barY = contentY + (contentH - barH) * scrollOffset / Math.max(1, totalH - contentH);
			graphics.fill(barX, contentY, barX + 4, contentY + contentH, Theme.CONTROL);
			graphics.fill(barX, barY, barX + 4, barY + barH, Theme.ACCENT_DIM);
		}

		super.extractRenderState(graphics);

		// Open dropdown list, above everything else.
		if (openDropdown != null) {
			int[] geo = dropdownGeometry();
			int listX = geo[0];
			int listY = geo[1];
			int listW = geo[2];
			int listH = geo[3];
			int visible = geo[4];
			int itemH = geo[5];
			int maxScroll = Math.max(0, openDropdown.options().size() - visible);
			dropdownScroll = clamp(dropdownScroll, 0, maxScroll);
			graphics.fill(listX, listY, listX + listW, listY + listH, Theme.CONTROL);
			for (int i = 0; i < visible; i++) {
				int index = dropdownScroll + i;
				int itemY = listY + i * itemH;
				boolean hovered = lastMouseX >= listX && lastMouseX <= listX + listW
						&& lastMouseY >= itemY && lastMouseY < itemY + itemH;
				if (index == openDropdown.selected()) {
					graphics.fill(listX, itemY, listX + listW, itemY + itemH, Theme.ACCENT_DIM);
				} else if (hovered) {
					graphics.fill(listX, itemY, listX + listW, itemY + itemH, Theme.CONTROL_HOVER);
				}
				graphics.text(font, truncate(openDropdown.options().get(index), listW - 16),
						listX + 8, itemY + (itemH - 8) / 2, Theme.TEXT);
			}
			graphics.outline(listX, listY, listW, listH, Theme.PANEL_BORDER);
		}
	}
}
