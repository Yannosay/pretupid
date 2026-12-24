package net.pretupid.client.ui;

import java.util.function.DoubleConsumer;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;

public final class NumberField {
	private static final Pattern NUMBER = Pattern.compile("-?(\\d+\\.?\\d*|\\.\\d+)");
	private static final int MAX_LENGTH = 9;
	private final TextInput input = new TextInput(MAX_LENGTH, character -> character >= '0' && character <= '9' || character == '-' || character == '.' || character == ',');
	private DoubleConsumer target = value -> {
	};
	private boolean editing;

	public NumberField() {
		input.onChange(this::apply);
		input.onSubmit(() -> input.setFocused(false));
	}

	private void apply(String text) {
		String number = text.replace(',', '.');
		if (NUMBER.matcher(number).matches()) {
			target.accept(Double.parseDouble(number));
		}
	}

	public void draw(UiContext ui, int x, int y, int w, int h, String shown, DoubleConsumer onChange) {
		target = onChange;
		if (input.focused() && !editing) {
			input.selectAll();
		} else if (!input.focused()) {
			input.setValueSilently(shown);
		}
		editing = input.focused();
		input.draw(ui, x, y, w, h, Component.empty());
	}
}
