package dev.aiworkshop.settingsreworked.widget;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Closed-state dropdown button: shows the current value and a chevron.
 * The open list is rendered and handled by the owning screen as an
 * overlay so it draws above the rows below it.
 */
public class DropdownWidget extends AbstractWidget {
	private final List<String> options;
	private int selected;
	private final Consumer<Integer> onSelect;
	private final Runnable onToggleOpen;
	private boolean open;

	public DropdownWidget(int x, int y, int width, int height, List<String> options,
			int selected, Consumer<Integer> onSelect, Runnable onToggleOpen) {
		super(x, y, width, height, Component.literal(options.get(selected)));
		this.options = options;
		this.selected = selected;
		this.onSelect = onSelect;
		this.onToggleOpen = onToggleOpen;
	}

	public List<String> options() {
		return options;
	}

	public int selected() {
		return selected;
	}

	public boolean isOpen() {
		return open;
	}

	public void setOpen(boolean open) {
		this.open = open;
	}

	public void select(int index) {
		selected = index;
		setMessage(Component.literal(options.get(index)));
		onSelect.accept(index);
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		playDownSound(Minecraft.getInstance().getSoundManager());
		onToggleOpen.run();
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
		int x = getX();
		int y = getY();
		int background = open ? Theme.CONTROL_HOVER
				: (isHovered() ? Theme.CONTROL_HOVER : Theme.CONTROL);
		graphics.fill(x, y, x + width, y + height, background);
		if (open) {
			graphics.outline(x, y, width, height, Theme.ACCENT_DIM);
		}
		Font font = Minecraft.getInstance().font;
		String text = getMessage().getString();
		int maxTextW = width - 22;
		if (font.width(text) > maxTextW) {
			int end = text.length();
			while (end > 0 && font.width(text.substring(0, end) + "...") > maxTextW) {
				end--;
			}
			text = text.substring(0, end) + "...";
		}
		graphics.text(font, text, x + 8, y + (height - 8) / 2, Theme.TEXT);
		graphics.text(font, open ? "^" : "v", x + width - 12, y + (height - 8) / 2,
				Theme.TEXT_DIM);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
