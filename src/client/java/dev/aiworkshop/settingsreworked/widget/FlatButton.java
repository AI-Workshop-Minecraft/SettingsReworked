package dev.aiworkshop.settingsreworked.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Flat text button used for the sidebar, actions and keybind rows. */
public class FlatButton extends AbstractWidget {
	private final Runnable onPress;
	private boolean selected;
	private int textColor = Theme.TEXT;
	private boolean alignLeft;

	public FlatButton(int x, int y, int width, int height, Component message, Runnable onPress) {
		super(x, y, width, height, message);
		this.onPress = onPress;
	}

	public FlatButton selected(boolean selected) {
		this.selected = selected;
		return this;
	}

	public FlatButton textColor(int color) {
		this.textColor = color;
		return this;
	}

	public FlatButton alignLeft(boolean alignLeft) {
		this.alignLeft = alignLeft;
		return this;
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		playDownSound(Minecraft.getInstance().getSoundManager());
		onPress.run();
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
		int x = getX();
		int y = getY();
		int background = selected ? Theme.ACCENT_DIM : (isHovered() ? Theme.CONTROL_HOVER : Theme.CONTROL);
		graphics.fill(x, y, x + width, y + height, background);
		if (selected) {
			graphics.fill(x, y, x + 3, y + height, Theme.ACCENT);
		}
		Font font = Minecraft.getInstance().font;
		int textY = y + (height - 8) / 2;
		String text = getMessage().getString();
		int maxTextW = width - (alignLeft ? 14 : 8);
		if (font.width(text) > maxTextW) {
			int end = text.length();
			while (end > 0 && font.width(text.substring(0, end) + "...") > maxTextW) {
				end--;
			}
			text = text.substring(0, end) + "...";
		}
		if (alignLeft) {
			graphics.text(font, text, x + 8, textY, textColor);
		} else {
			graphics.centeredText(font, text, x + width / 2, textY, textColor);
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
