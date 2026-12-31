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

	public ValueSlider(int x, int y, int width, String label, double min, double max, double step,
			double initial, Function<Double, String> formatter, Consumer<Double> onChange) {
		super(x, y, width, 20, Component.literal(label), (initial - min) / (max - min));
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
		setMessage(Component.literal(label + ": " + formatter.apply(current)));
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
		graphics.fill(x + filled - 1, y, x + filled + 1, y + height, 0xFFFFFFFF);
		graphics.centeredText(net.minecraft.client.Minecraft.getInstance().font, getMessage(),
				x + width / 2, y + (height - 8) / 2, Theme.TEXT);
	}
}
