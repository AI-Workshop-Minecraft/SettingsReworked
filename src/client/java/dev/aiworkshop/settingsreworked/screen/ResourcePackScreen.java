package dev.aiworkshop.settingsreworked.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import dev.aiworkshop.settingsreworked.SettingsReworkedClient;
import dev.aiworkshop.settingsreworked.widget.FlatButton;
import dev.aiworkshop.settingsreworked.widget.Theme;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.util.Util;

/**
 * Settings Reworked resource pack screen: Available | Selected
 * columns in the same dark panel as the rest of the mod, with search,
 * pack icons, enable/disable and reorder buttons, and drag and drop
 * between and within the columns.
 *
 * All selection state goes through vanilla's PackSelectionModel, so
 * required/fixed packs, the high contrast option sync and the final
 * apply on Done (model.commit() -> output consumer, which is
 * Options.updateResourcePacks) behave exactly like vanilla.
 * Incompatible packs ask for confirmation first, like vanilla.
 * Dropping pack files into the window copies them into the pack
 * folder after a confirmation, like vanilla.
 */
public class ResourcePackScreen extends Screen {

	private static final Identifier DEFAULT_ICON =
			Identifier.withDefaultNamespace("textures/misc/unknown_pack.png");
	private static final int DRAG_THRESHOLD = 4;

	private final PackRepository repository;
	private final Consumer<PackRepository> output;
	private final Path packDir;
	private final PackSelectionModel model;
	private final Map<String, Identifier> packIcons = new HashMap<>();
	private final List<Identifier> ownedIcons = new ArrayList<>();

	private List<PackSelectionModel.Entry> available = List.of();
	private List<PackSelectionModel.Entry> selected = List.of();
	private String search = "";
	private int availableScroll = 0;
	private int selectedScroll = 0;
	private double lastMouseX = -1;
	private double lastMouseY = -1;

	// Drag state.
	private PackSelectionModel.Entry dragEntry = null;
	private boolean dragFromSelected = false;
	private boolean dragging = false;
	private double dragStartX = 0;
	private double dragStartY = 0;

	// Layout, recomputed in init() from the scaled screen size.
	private int panelX, panelY, panelW, panelH;
	private int headerH = 64;
	private int footerH = 36;
	private int rowH = 38;
	private int iconSize = 32;
	private boolean compact = false;
	private boolean tiny = false;
	private int colTitleY, listY, listH;
	private int availX, selX, colW;

	public ResourcePackScreen(PackRepository repository,
			Consumer<PackRepository> output, Path packDir) {
		super(Component.literal("Resource packs"));
		this.repository = repository;
		this.output = output;
		this.packDir = packDir;
		this.model = new PackSelectionModel(entry -> refresh(), this::iconFor,
				repository, output);
		refresh();
	}

	// ------------------------------------------------------------ model

	private void refresh() {
		String query = search.trim().toLowerCase(Locale.ROOT);
		available = model.getUnselected()
				.filter(entry -> matches(entry, query)).toList();
		selected = model.getSelected()
				.filter(entry -> matches(entry, query)).toList();
		availableScroll = clampScroll(availableScroll, available.size());
		selectedScroll = clampScroll(selectedScroll, selected.size());
	}

	private static boolean matches(PackSelectionModel.Entry entry, String query) {
		if (query.isEmpty()) {
			return true;
		}
		return entry.getId().toLowerCase(Locale.ROOT).contains(query)
				|| entry.getTitle().getString().toLowerCase(Locale.ROOT).contains(query)
				|| entry.getDescription().getString().toLowerCase(Locale.ROOT)
						.contains(query);
	}

	private PackSelectionModel.Entry findSelected(String id) {
		return model.getSelected().filter(e -> e.getId().equals(id))
				.findFirst().orElse(null);
	}

	private PackSelectionModel.Entry findAvailable(String id) {
		return model.getUnselected().filter(e -> e.getId().equals(id))
				.findFirst().orElse(null);
	}

	/** Move a selected pack so it sits before beforeId (null = bottom). */
	private void moveSelectedBefore(String id, String beforeId) {
		for (int guard = 0; guard < 200; guard++) {
			List<PackSelectionModel.Entry> all = model.getSelected().toList();
			int current = -1;
			int before = all.size();
			for (int i = 0; i < all.size(); i++) {
				if (all.get(i).getId().equals(id)) {
					current = i;
				}
				if (beforeId != null && all.get(i).getId().equals(beforeId)) {
					before = i;
				}
			}
			if (current < 0) {
				return;
			}
			int desired = PackDragLogic.desiredIndex(current, before, all.size());
			if (current == desired) {
				return;
			}
			PackSelectionModel.Entry entry = all.get(current);
			if (current > desired) {
				if (!entry.canMoveUp()) {
					return;
				}
				entry.moveUp();
			} else {
				if (!entry.canMoveDown()) {
					return;
				}
				entry.moveDown();
			}
		}
	}

	private void enablePack(PackSelectionModel.Entry entry, String beforeId) {
		if (!entry.canSelect()) {
			return;
		}
		if (!entry.getCompatibility().isCompatible()) {
			// Same confirmation vanilla shows for incompatible packs.
			String id = entry.getId();
			minecraft.setScreenAndShow(new ConfirmScreen(confirmed -> {
				minecraft.setScreenAndShow(this);
				if (confirmed) {
					PackSelectionModel.Entry fresh = findAvailable(id);
					if (fresh != null && fresh.canSelect()) {
						fresh.select();
						moveSelectedBefore(id, beforeId);
						refresh();
					}
				}
			}, Component.translatable("pack.incompatible.confirm.title"),
					entry.getCompatibility().getConfirmation()));
			return;
		}
		String id = entry.getId();
		entry.select();
		moveSelectedBefore(id, beforeId);
		refresh();
	}

	private void disablePack(PackSelectionModel.Entry entry) {
		if (entry.canUnselect()) {
			entry.unselect();
			refresh();
		}
	}

	// ------------------------------------------------------------- icons

	private Identifier iconFor(Pack pack) {
		return packIcons.computeIfAbsent(pack.getId(), id -> loadIcon(pack));
	}

	/** Same pack.png loading vanilla's PackSelectionScreen does. */
	private Identifier loadIcon(Pack pack) {
		try (PackMetadataResources resources = pack.openMetadata()) {
			IoSupplier<InputStream> supplier = resources.getRootResource("pack.png");
			if (supplier == null) {
				return DEFAULT_ICON;
			}
			String id = pack.getId();
			Identifier location = Identifier.withDefaultNamespace("pack/"
					+ Util.sanitizeName(id, c -> c != '/') + "/"
					+ Integer.toHexString(id.hashCode()) + "/icon");
			try (InputStream stream = supplier.get();
					NativeImage image = NativeImage.read(stream)) {
				TextureResources texture =
						TextureResources.from2dImage(location::toString, image);
				minecraft.getTextureManager().registerProvider(location,
						new ExternalTextureProvider(texture));
				ownedIcons.add(location);
				return location;
			}
		} catch (Exception e) {
			SettingsReworkedClient.LOGGER.warn("Failed to load icon from pack {}",
					pack.getId(), e);
			return DEFAULT_ICON;
		}
	}

	private void closeIcons() {
		for (Identifier location : ownedIcons) {
			minecraft.getTextureManager().release(location);
		}
		ownedIcons.clear();
		packIcons.clear();
	}

	// ------------------------------------------------------------ layout

	@Override
	protected void init() {
		tiny = width < 320 || height < 200;
		int margin = tiny ? 4 : (width < 560 || height < 340) ? 8 : 16;
		panelW = Math.min(780, width - margin * 2);
		panelH = Math.min(540, height - margin * 2);
		panelX = (width - panelW) / 2;
		panelY = (height - panelH) / 2;
		compact = tiny || panelH < 360 || panelW < 520;
		headerH = tiny ? 44 : compact ? 58 : 68;
		footerH = tiny ? 22 : compact ? 28 : 36;
		rowH = tiny ? 24 : compact ? 32 : 38;
		iconSize = tiny ? 18 : compact ? 26 : 32;
		int pad = tiny ? 6 : 12;
		int gap = tiny ? 6 : 12;
		colW = (panelW - pad * 2 - gap) / 2;
		availX = panelX + pad;
		selX = availX + colW + gap;
		colTitleY = panelY + headerH;
		listY = colTitleY + (tiny ? 12 : 16);
		listH = panelY + panelH - footerH - listY - 4;

		int searchH = tiny ? 14 : compact ? 16 : 20;
		EditBox searchBox = new EditBox(font, availX, panelY + headerH - searchH - 6,
				panelW - pad * 2, searchH, Component.literal("Search packs"));
		searchBox.setHint(Component.literal("Search packs..."));
		searchBox.setValue(search);
		searchBox.setResponder(value -> {
			search = value;
			availableScroll = 0;
			selectedScroll = 0;
			refresh();
		});
		addRenderableWidget(searchBox);
		setInitialFocus(searchBox);

		int footerY = panelY + panelH - footerH + 4;
		int footerBtnH = footerH - 8;
		int openW = tiny ? 84 : 130;
		addRenderableWidget(new FlatButton(availX, footerY, openW, footerBtnH,
				Component.literal(tiny ? "Open folder" : "Open pack folder"),
				() -> com.mojang.blaze3d.Blaze3D.openPath(packDir)));
		int doneW = tiny ? 56 : 80;
		addRenderableWidget(new FlatButton(panelX + panelW - pad - doneW, footerY,
				doneW, footerBtnH, Component.literal("Done"), this::onClose));
		refresh();
	}

	private int clampScroll(int scroll, int count) {
		int max = Math.max(0, count * rowH - listH);
		return Math.max(0, Math.min(scroll, max));
	}

	// ------------------------------------------------------------- input

	private record Hit(boolean selectedColumn, int index,
			PackSelectionModel.Entry entry) {
	}

	private Hit hitTest(double mx, double my) {
		if (my < listY || my > listY + listH) {
			return null;
		}
		if (mx >= availX && mx <= availX + colW) {
			int index = (availableScroll + (int) (my - listY)) / rowH;
			if (index >= 0 && index < available.size()) {
				return new Hit(false, index, available.get(index));
			}
		}
		if (mx >= selX && mx <= selX + colW) {
			int index = (selectedScroll + (int) (my - listY)) / rowH;
			if (index >= 0 && index < selected.size()) {
				return new Hit(true, index, selected.get(index));
			}
		}
		return null;
	}

	/** Small action buttons on the right edge of a row. -1 = none. */
	private int buttonAt(Hit hit, double mx) {
		int colX = hit.selectedColumn() ? selX : availX;
		int btnW = tiny ? 14 : 18;
		int right = colX + colW - 4;
		int count = hit.selectedColumn() ? 3 : 1;
		for (int i = 0; i < count; i++) {
			int bx = right - btnW * (count - i);
			if (mx >= bx && mx < bx + btnW) {
				return i;
			}
		}
		return -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x();
		double my = event.y();
		if (event.isLeftMouse()) {
			Hit hit = hitTest(mx, my);
			if (hit != null) {
				int button = buttonAt(hit, mx);
				if (button >= 0) {
					pressButton(hit, button);
					return true;
				}
				// Start a potential drag; a plain click does nothing
				// (buttons and drag are the interactions, like vanilla
				// where clicking a pack only selects the row).
				dragEntry = hit.entry();
				dragFromSelected = hit.selectedColumn();
				dragging = false;
				dragStartX = mx;
				dragStartY = my;
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	private void pressButton(Hit hit, int button) {
		PackSelectionModel.Entry entry = hit.entry();
		if (!hit.selectedColumn()) {
			enablePack(entry, null);
			return;
		}
		switch (button) {
			case 0 -> {
				if (entry.canMoveUp()) {
					entry.moveUp();
					refresh();
				}
			}
			case 1 -> {
				if (entry.canMoveDown()) {
					entry.moveDown();
					refresh();
				}
			}
			case 2 -> disablePack(entry);
			default -> {
			}
		}
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (dragEntry != null && event.isLeftMouse()) {
			lastMouseX = event.x();
			lastMouseY = event.y();
			if (Math.abs(event.x() - dragStartX) > DRAG_THRESHOLD
					|| Math.abs(event.y() - dragStartY) > DRAG_THRESHOLD) {
				dragging = true;
			}
			return true;
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragEntry != null && event.isLeftMouse()) {
			PackSelectionModel.Entry entry = dragEntry;
			boolean fromSelected = dragFromSelected;
			boolean wasDragging = dragging;
			dragEntry = null;
			dragging = false;
			if (wasDragging) {
				drop(entry, fromSelected, event.x(), event.y());
			}
			return true;
		}
		return super.mouseReleased(event);
	}

	private void drop(PackSelectionModel.Entry entry, boolean fromSelected,
			double mx, double my) {
		boolean overAvailable = mx >= availX && mx <= availX + colW
				&& my >= listY - 8 && my <= listY + listH + 8;
		boolean overSelected = mx >= selX && mx <= selX + colW
				&& my >= listY - 8 && my <= listY + listH + 8;
		if (overAvailable && fromSelected) {
			PackSelectionModel.Entry fresh = findSelected(entry.getId());
			if (fresh != null) {
				disablePack(fresh);
			}
			return;
		}
		if (overSelected) {
			int insert = PackDragLogic.insertIndexAt((int) my - listY,
					selectedScroll, rowH, selected.size());
			String beforeId = insert < selected.size()
					? selected.get(insert).getId() : null;
			if (entry.getId().equals(beforeId)) {
				return;
			}
			if (fromSelected) {
				moveSelectedBefore(entry.getId(), beforeId);
				refresh();
			} else {
				PackSelectionModel.Entry fresh = findAvailable(entry.getId());
				if (fresh != null) {
					enablePack(fresh, beforeId);
				}
			}
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY,
			double scrollX, double scrollY) {
		if (mouseY >= listY && mouseY <= listY + listH) {
			if (mouseX >= availX && mouseX <= availX + colW) {
				availableScroll = clampScroll(
						availableScroll - (int) (scrollY * rowH), available.size());
				return true;
			}
			if (mouseX >= selX && mouseX <= selX + colW) {
				selectedScroll = clampScroll(
						selectedScroll - (int) (scrollY * rowH), selected.size());
				return true;
			}
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_ESCAPE && dragEntry != null) {
			// Esc cancels an in-progress drag instead of closing.
			dragEntry = null;
			dragging = false;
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
		closeIcons();
		// Vanilla applies on Done/Esc: commit sets the repository
		// selection and runs the output consumer, which saves the
		// options and returns to the previous screen.
		model.commit();
	}

	// -------------------------------------------------------- file drop

	@Override
	public void onFilesDrop(List<Path> paths) {
		String names = paths.stream()
				.map(path -> path.getFileName().toString())
				.reduce((a, b) -> a + ", " + b).orElse("");
		minecraft.setScreenAndShow(new ConfirmScreen(confirmed -> {
			if (confirmed) {
				copyDroppedPacks(paths);
			}
			minecraft.setScreenAndShow(this);
		}, Component.translatable("pack.dropConfirm"), Component.literal(names)));
	}

	private void copyDroppedPacks(List<Path> paths) {
		List<String> rejected = new ArrayList<>();
		boolean failed = false;
		for (Path path : paths) {
			if (!isPackFile(path)) {
				rejected.add(path.getFileName().toString());
				continue;
			}
			Path destination = packDir.resolve(path.getFileName().toString());
			try {
				Files.createDirectories(packDir);
				if (Files.exists(destination)) {
					failed = true;
					continue;
				}
				if (Files.isDirectory(path)) {
					copyDirectory(path, destination);
				} else {
					Files.copy(path, destination, StandardCopyOption.COPY_ATTRIBUTES);
				}
			} catch (IOException e) {
				SettingsReworkedClient.LOGGER.warn(
						"Failed to copy pack file from {} to {}", path, destination, e);
				failed = true;
			}
		}
		if (failed) {
			SystemToast.onPackCopyFailure(minecraft, packDir.toString());
		}
		model.findNewPacks();
		refresh();
		if (!rejected.isEmpty()) {
			minecraft.setScreenAndShow(new AlertScreen(
					() -> minecraft.setScreenAndShow(this),
					Component.translatable("pack.dropRejected.title"),
					Component.translatable("pack.dropRejected.message",
							String.join(", ", rejected))));
		}
	}

	/** A dropped pack is a zip or a folder with pack.mcmeta, no symlinks. */
	private static boolean isPackFile(Path path) {
		if (Files.isSymbolicLink(path)) {
			return false;
		}
		if (Files.isDirectory(path)) {
			return Files.isRegularFile(path.resolve("pack.mcmeta"));
		}
		return path.getFileName().toString().toLowerCase(Locale.ROOT)
				.endsWith(".zip");
	}

	private static void copyDirectory(Path source, Path destination)
			throws IOException {
		try (Stream<Path> walk = Files.walk(source)) {
			for (Path path : walk.toList()) {
				if (Files.isSymbolicLink(path)) {
					continue;
				}
				Path target = destination.resolve(source.relativize(path));
				if (Files.isDirectory(path)) {
					Files.createDirectories(target);
				} else {
					Files.copy(path, target, StandardCopyOption.COPY_ATTRIBUTES);
				}
			}
		}
	}

	// ------------------------------------------------------------ render

	private String truncate(String text, int maxWidth) {
		if (maxWidth <= 0) {
			return "";
		}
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
		// No extractBackground: Screen already blurred the background.
		graphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, Theme.PANEL);
		graphics.outline(panelX, panelY, panelW, panelH, Theme.PANEL_BORDER);
		int pad = tiny ? 6 : 12;
		graphics.text(font, "Resource packs", panelX + pad,
				panelY + (tiny ? 5 : 9), Theme.TEXT);
		if (!compact) {
			String hint = "Drag packs between columns, or drop pack files here";
			graphics.text(font, hint,
					panelX + panelW - pad - font.width(hint), panelY + 9,
					Theme.TEXT_DIM);
		}
		graphics.text(font, "Available", availX, colTitleY, Theme.TEXT_DIM);
		graphics.text(font, "Selected", selX, colTitleY, Theme.TEXT_DIM);
		if (!tiny) {
			String top = "top = highest priority";
			graphics.text(font, top, selX + colW - font.width(top), colTitleY,
					Theme.TEXT_DIM);
		}

		renderColumn(graphics, available, availX, availableScroll, false);
		renderColumn(graphics, selected, selX, selectedScroll, true);
		renderDropHighlight(graphics);
		super.extractRenderState(graphics);
		renderDragGhost(graphics);
	}

	private void renderColumn(GuiGraphicsExtractor graphics,
			List<PackSelectionModel.Entry> entries, int colX, int scroll,
			boolean selectedColumn) {
		graphics.fill(colX, listY, colX + colW, listY + listH, Theme.SIDEBAR);
		graphics.outline(colX, listY, colW, listH, Theme.PANEL_BORDER);
		graphics.enableScissor(colX, listY, colX + colW, listY + listH);
		for (int i = 0; i < entries.size(); i++) {
			PackSelectionModel.Entry entry = entries.get(i);
			int rowY = listY + i * rowH - scroll;
			if (rowY + rowH < listY || rowY > listY + listH) {
				continue;
			}
			boolean isDragSource = dragging && dragEntry != null
					&& dragEntry.getId().equals(entry.getId())
					&& dragFromSelected == selectedColumn;
			boolean hovered = lastMouseX >= colX && lastMouseX <= colX + colW
					&& lastMouseY >= rowY && lastMouseY < rowY + rowH;
			int background = isDragSource ? Theme.ACCENT_DIM
					: hovered ? Theme.ROW_HOVER
					: (i % 2 == 0 ? Theme.ROW : Theme.PANEL);
			graphics.fill(colX + 1, rowY + 1, colX + colW - 1, rowY + rowH - 1,
					background);
			int iconY = rowY + (rowH - iconSize) / 2;
			graphics.blit(GuiPipeline.TEXTURED, entry.getIconTexture(),
					colX + 4, iconY, 0.0F, 0.0F, iconSize, iconSize,
					iconSize, iconSize);
			int textX = colX + 4 + iconSize + 6;
			int btnAreaW = (selectedColumn ? 3 : 1) * (tiny ? 14 : 18) + 8;
			int textW = colW - (textX - colX) - btnAreaW;
			boolean incompatible = !entry.getCompatibility().isCompatible();
			String title = entry.getTitle().getString();
			if (incompatible) {
				title = "! " + title;
			}
			graphics.text(font, truncate(title, textW), textX,
					rowY + (tiny ? 3 : 5),
					incompatible ? Theme.WARNING : Theme.TEXT);
			if (!tiny) {
				String description = entry.isRequired()
						? entry.getDescription().getString() + " (required)"
						: entry.getDescription().getString();
				graphics.text(font, truncate(description, textW), textX,
						rowY + 5 + 11, Theme.TEXT_DIM);
			}
			renderButtons(graphics, entry, colX, rowY, selectedColumn);
		}
		if (entries.isEmpty()) {
			graphics.text(font, selectedColumn ? "No packs selected" : "No packs",
					colX + 8, listY + 8, Theme.TEXT_DIM);
		}
		graphics.disableScissor();
		// Scrollbar.
		int totalH = entries.size() * rowH;
		if (totalH > listH) {
			int barX = colX + colW - 5;
			int barH = Math.max(20, listH * listH / totalH);
			int barY = listY + (listH - barH) * scroll
					/ Math.max(1, totalH - listH);
			graphics.fill(barX, listY, barX + 3, listY + listH, Theme.CONTROL);
			graphics.fill(barX, barY, barX + 3, barY + barH, Theme.ACCENT_DIM);
		}
	}

	private void renderButtons(GuiGraphicsExtractor graphics,
			PackSelectionModel.Entry entry, int colX, int rowY,
			boolean selectedColumn) {
		String[] labels = selectedColumn ? new String[] {"^", "v", "x"}
				: new String[] {"+"};
		boolean[] enabled = selectedColumn
				? new boolean[] {entry.canMoveUp(), entry.canMoveDown(),
						entry.canUnselect()}
				: new boolean[] {entry.canSelect()};
		int btnW = tiny ? 14 : 18;
		int btnH = Math.min(rowH - 8, tiny ? 14 : 20);
		int btnY = rowY + (rowH - btnH) / 2;
		int right = colX + colW - 4;
		for (int i = 0; i < labels.length; i++) {
			int bx = right - btnW * (labels.length - i);
			graphics.fill(bx, btnY, bx + btnW - 2, btnY + btnH,
					enabled[i] ? Theme.CONTROL : Theme.SIDEBAR);
			graphics.centeredText(font, labels[i], bx + (btnW - 2) / 2,
					btnY + (btnH - 8) / 2,
					enabled[i] ? Theme.TEXT : Theme.TEXT_DIM);
		}
	}

	private void renderDropHighlight(GuiGraphicsExtractor graphics) {
		if (!dragging || dragEntry == null) {
			return;
		}
		double mx = lastMouseX;
		double my = lastMouseY;
		if (mx >= selX && mx <= selX + colW && my >= listY - 8
				&& my <= listY + listH + 8) {
			graphics.outline(selX, listY, colW, listH, Theme.ACCENT);
			int insert = PackDragLogic.insertIndexAt((int) my - listY,
					selectedScroll, rowH, selected.size());
			int lineY = listY + insert * rowH - selectedScroll;
			lineY = Math.max(listY, Math.min(lineY, listY + listH));
			graphics.fill(selX + 2, lineY - 1, selX + colW - 2, lineY + 1,
					Theme.ACCENT);
		} else if (dragFromSelected && mx >= availX && mx <= availX + colW
				&& my >= listY - 8 && my <= listY + listH + 8) {
			graphics.outline(availX, listY, colW, listH, Theme.CONFLICT);
		}
	}

	private void renderDragGhost(GuiGraphicsExtractor graphics) {
		if (!dragging || dragEntry == null) {
			return;
		}
		int ghostW = Math.min(colW, 220);
		int ghostH = rowH;
		int gx = (int) lastMouseX - ghostW / 2;
		int gy = (int) lastMouseY - ghostH / 2;
		graphics.fill(gx, gy, gx + ghostW, gy + ghostH, 0xE62E7D4F);
		graphics.outline(gx, gy, ghostW, ghostH, Theme.ACCENT);
		graphics.blit(GuiPipeline.TEXTURED, dragEntry.getIconTexture(),
				gx + 4, gy + (ghostH - iconSize) / 2, 0.0F, 0.0F,
				iconSize, iconSize, iconSize, iconSize);
		int textX = gx + 4 + iconSize + 6;
		graphics.text(font,
				truncate(dragEntry.getTitle().getString(), ghostW - iconSize - 16),
				textX, gy + (ghostH - 8) / 2, Theme.TEXT);
	}
}
