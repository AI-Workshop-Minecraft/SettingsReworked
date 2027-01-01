package dev.aiworkshop.settingsreworked.screen;

import dev.aiworkshop.settingsreworked.widget.FlatButton;
import dev.aiworkshop.settingsreworked.widget.Theme;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.FontOptionsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.LanguageInfo;
import net.minecraft.client.resources.language.LanguageManager;
import net.minecraft.network.chat.Component;

/**
 * Settings Reworked language picker: same dark panel as the main
 * screen, live search by name or code, current language highlighted.
 * Clicking a language applies it immediately using the same mechanism
 * vanilla's LanguageSelectScreen uses on Done in 26.4.1:
 * languageManager.setSelected(code), options.languageCode = code,
 * then minecraft.reloadResourcePacks().
 */
public class LanguageScreen extends Screen {

	private record Entry(String code, String label, String searchText) {
	}

	private final Screen parent;
	private final Options options;
	private final List<Entry> allEntries = new ArrayList<>();
	private final List<Entry> visibleEntries = new ArrayList<>();

	private String search = "";
	private int scrollOffset = 0;
	private double lastMouseX = -1;
	private double lastMouseY = -1;
	private boolean scrolledToCurrent = false;

	// Layout, recomputed in init() from the scaled screen size so the
	// panel adapts to GUI scale like the main settings screen.
	private int panelX, panelY, panelW, panelH;
	private int listX, listY, listW, listH;
	private int headerH = 52;
	private int footerH = 36;
	private int rowH = 24;
	private boolean compact = false;
	private boolean tiny = false;

	public LanguageScreen(Screen parent, Options options) {
		super(Component.literal("Language"));
		this.parent = parent;
		this.options = options;
		LanguageManager languageManager = net.minecraft.client.Minecraft.getInstance()
				.getLanguageManager();
		for (Map.Entry<String, LanguageInfo> entry : languageManager.getLanguages().entrySet()) {
			String code = entry.getKey();
			LanguageInfo info = entry.getValue();
			String label = info.toComponent().getString();
			String searchText = (label + " " + info.name() + " " + info.region() + " " + code)
					.toLowerCase();
			allEntries.add(new Entry(code, label, searchText));
		}
		filterEntries();
	}

	private void filterEntries() {
		visibleEntries.clear();
		String query = search.trim().toLowerCase();
		for (Entry entry : allEntries) {
			if (query.isEmpty() || entry.searchText().contains(query)) {
				visibleEntries.add(entry);
			}
		}
		scrollOffset = 0;
	}

	@Override
	protected void init() {
		tiny = width < 300 || height < 180;
		int margin = tiny ? 4 : (width < 520 || height < 320) ? 8 : 16;
		panelW = Math.min(620, width - margin * 2);
		panelH = Math.min(520, height - margin * 2);
		panelX = (width - panelW) / 2;
		panelY = (height - panelH) / 2;
		compact = tiny || panelH < 340 || panelW < 460;
		headerH = tiny ? 40 : compact ? 62 : 76;
		footerH = tiny ? 22 : compact ? 28 : 36;
		rowH = tiny ? 16 : compact ? 20 : 24;
		int pad = tiny ? 6 : 12;
		listX = panelX + pad;
		listY = panelY + headerH;
		listW = panelW - pad * 2;
		listH = panelH - headerH - footerH - (compact ? 4 : 18);

		// Search box under the title.
		int searchH = tiny ? 14 : compact ? 16 : 20;
		EditBox searchBox = new EditBox(font, listX, panelY + headerH - searchH - 6,
				listW, searchH, Component.literal("Search languages"));
		searchBox.setHint(Component.literal("Search languages..."));
		searchBox.setValue(search);
		searchBox.setResponder(value -> {
			search = value;
			filterEntries();
		});
		addRenderableWidget(searchBox);
		setInitialFocus(searchBox);

		// Footer: Font settings (vanilla screen, returns here) + Done.
		int footerY = panelY + panelH - footerH + 4;
		int footerBtnH = footerH - 8;
		int fontBtnW = tiny ? 76 : 120;
		addRenderableWidget(new FlatButton(panelX + pad, footerY, fontBtnW, footerBtnH,
				Component.literal(tiny ? "Font" : "Font settings"),
				() -> minecraft.setScreenAndShow(new FontOptionsScreen(this, options))));
		int doneW = tiny ? 56 : 80;
		addRenderableWidget(new FlatButton(panelX + panelW - pad - doneW, footerY, doneW,
				footerBtnH, Component.literal("Done"), this::onClose));

		if (!scrolledToCurrent) {
			scrolledToCurrent = true;
			String current = minecraft.getLanguageManager().getSelected();
			for (int i = 0; i < visibleEntries.size(); i++) {
				if (visibleEntries.get(i).code().equals(current)) {
					scrollOffset = Math.max(0, i * rowH - listH / 2);
					break;
				}
			}
		}
		clampScroll();
	}

	private void clampScroll() {
		int maxScroll = Math.max(0, visibleEntries.size() * rowH - listH);
		scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));
	}

	private void select(Entry entry) {
		LanguageManager languageManager = minecraft.getLanguageManager();
		if (entry.code().equals(languageManager.getSelected())) {
			return;
		}
		// Same mechanism vanilla LanguageSelectScreen.onDone() uses.
		languageManager.setSelected(entry.code());
		options.languageCode = entry.code();
		options.save();
		minecraft.reloadResourcePacks();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x();
		double my = event.y();
		if (mx >= listX && mx <= listX + listW && my >= listY && my <= listY + listH) {
			int index = (scrollOffset + (int) (my - listY)) / rowH;
			if (index >= 0 && index < visibleEntries.size()) {
				select(visibleEntries.get(index));
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (mouseX >= listX && mouseX <= listX + listW
				&& mouseY >= listY && mouseY <= listY + listH) {
			scrollOffset -= (int) (scrollY * rowH);
			clampScroll();
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		// Enter applies the first search result.
		if ((event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN
				|| event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER)
				&& !visibleEntries.isEmpty()) {
			select(visibleEntries.get(0));
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void mouseMoved(double mouseX, double mouseY) {
		lastMouseX = mouseX;
		lastMouseY = mouseY;
		super.mouseMoved(mouseX, mouseY);
	}

	@Override
	public void onClose() {
		options.save();
		minecraft.setScreenAndShow(parent);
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

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		// No extractBackground here: Screen already drew (and blurred)
		// the background before calling this. Calling it again crashes
		// with "Can only blur once per frame" in 26.4.1.
		graphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, Theme.PANEL);
		graphics.outline(panelX, panelY, panelW, panelH, Theme.PANEL_BORDER);
		int pad = tiny ? 6 : 12;
		graphics.text(font, "Language", panelX + pad, panelY + (tiny ? 6 : 10), Theme.TEXT);
		if (!tiny) {
			graphics.text(font, "Settings Reworked", panelX + pad + font.width("Language") + 8,
					panelY + 10, Theme.ACCENT);
		}

		String current = minecraft.getLanguageManager().getSelected();
		clampScroll();
		graphics.enableScissor(listX, listY, listX + listW, listY + listH);
		for (int i = 0; i < visibleEntries.size(); i++) {
			Entry entry = visibleEntries.get(i);
			int rowY = listY + i * rowH - scrollOffset;
			if (rowY + rowH < listY || rowY > listY + listH) {
				continue;
			}
			boolean isCurrent = entry.code().equals(current);
			boolean hovered = lastMouseX >= listX && lastMouseX <= listX + listW
					&& lastMouseY >= rowY && lastMouseY < rowY + rowH;
			int background = isCurrent ? Theme.ACCENT_DIM
					: hovered ? Theme.ROW_HOVER : (i % 2 == 0 ? Theme.ROW : Theme.PANEL);
			graphics.fill(listX, rowY + 1, listX + listW, rowY + rowH - 1, background);
			if (isCurrent) {
				graphics.fill(listX, rowY + 1, listX + 3, rowY + rowH - 1, Theme.ACCENT);
			}
			String right = isCurrent ? "Current  " + entry.code() : entry.code();
			int rightW = font.width(right);
			graphics.text(font, truncate(entry.label(), listW - rightW - 28),
					listX + 10, rowY + (rowH - 8) / 2, Theme.TEXT);
			graphics.text(font, right, listX + listW - rightW - 8,
					rowY + (rowH - 8) / 2, isCurrent ? Theme.TEXT : Theme.TEXT_DIM);
		}
		if (visibleEntries.isEmpty()) {
			graphics.text(font, "No languages match \"" + search + "\"",
					listX + 2, listY + 10, Theme.TEXT_DIM);
		}
		graphics.disableScissor();

		// Scrollbar.
		int totalH = visibleEntries.size() * rowH;
		if (totalH > listH) {
			int barX = panelX + panelW - 6;
			int barH = Math.max(24, listH * listH / totalH);
			int barY = listY + (listH - barH) * scrollOffset / Math.max(1, totalH - listH);
			graphics.fill(barX, listY, barX + 4, listY + listH, Theme.CONTROL);
			graphics.fill(barX, barY, barX + 4, barY + barH, Theme.ACCENT_DIM);
		}

		// Vanilla warning, kept.
		if (!compact) {
			String warning = "(Language translations may not be 100% accurate)";
			graphics.centeredText(font, warning, panelX + panelW / 2,
					panelY + panelH - footerH - 12, Theme.TEXT_DIM);
		}

		super.extractRenderState(graphics);
	}
}
