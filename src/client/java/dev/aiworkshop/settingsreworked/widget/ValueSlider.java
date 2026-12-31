package dev.aiworkshop.settingsreworked.widget;

import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

/**
 * Flat slider with the exact value drawn inside it, e.g. "Render distance: 12".
 * Works in real units; the normalised 0..1 position is derived from min/max/step.
 */
public class ValueSlider extends AbstractSliderButton {
	private final double min;
	private final double max;
	private final double step;
	private final String label;
	private final Function<Double, String> formatter;
	private final Consumer<Double> onChange;
	private double current;

	public ValueSlider(int x, int y, int width, int height, String label, double min, double max, double step,
			double initial, Function<Double, String> formatter, Consumer<Double> onChange) {
		super(x, y, width, height, Component.literal(label), (initial - min) / (max - min));
		this.min = min;
		this.max = max;
		this.step = step;
		this.label = label;
		this.formatter = formatter;
		this.onChange = onChange;
		this.current = snap(initial);
		updateMessage();
	}

	private double snap(double raw) {
		double snapped = Math.round((raw - min) / step) * step + min;
		return Math.max(min, Math.min(max, snapped));
	}

	@Override
	protected void updateMessage() {
		setMessage(Component.literal(formatter.apply(current)));
	}

	@Override
	protected void applyValue() {
		double next = snap(min + value * (max - min));
		if (next != current) {
			current = next;
			onChange.accept(current);
		}
		updateMessage();
	}

	@Override
	public void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
		int x = getX();
		int y = getY();
		graphics.fill(x, y, x + width, y + height, isHovered() ? Theme.CONTROL_HOVER : Theme.CONTROL);
		int filled = (int) Math.round(value * width);
		graphics.fill(x, y, x + filled, y + height, Theme.ACCENT_DIM);
		int handleX = Math.max(x, Math.min(x + width - 2, x + filled - 1));
		graphics.fill(handleX, y, handleX + 2, y + height, Theme.TEXT);
		// Value only (the row label is drawn by the screen), right-aligned
		// and drawn after the fill so it stays readable.
		net.minecraft.client.gui.Font font = net.minecraft.client.Minecraft.getInstance().font;
		String valueText = getMessage().getString();
		graphics.text(font, valueText, x + width - font.width(valueText) - 6,
				y + (height - 8) / 2, Theme.TEXT);
	}
}
