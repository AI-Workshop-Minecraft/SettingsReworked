package dev.aiworkshop.settingsreworked.widget;

import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** A flat pill toggle. Green when on, grey when off. */
public class ToggleWidget extends AbstractWidget {
	private boolean value;
	private final Consumer<Boolean> onChange;

	public ToggleWidget(int x, int y, boolean initial, Consumer<Boolean> onChange) {
		super(x, y, 36, 18, Component.literal("Toggle"));
		this.value = initial;
		this.onChange = onChange;
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		value = !value;
		playDownSound(Minecraft.getInstance().getSoundManager());
		onChange.accept(value);
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
		int x = getX();
		int y = getY();
		int track = value ? Theme.ACCENT_DIM : Theme.CONTROL;
		if (isHovered()) {
			track = value ? Theme.ACCENT : Theme.CONTROL_HOVER;
		}
		graphics.fill(x, y, x + width, y + height, track);
		int knobSize = height - 4;
		int knobX = value ? x + width - knobSize - 2 : x + 2;
		graphics.fill(knobX, y + 2, knobX + knobSize, y + 2 + knobSize, 0xFFFFFFFF);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
