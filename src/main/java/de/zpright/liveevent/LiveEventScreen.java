package de.zpright.liveevent;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Method;
import java.util.Locale;

/** Live Event - Einstellungen (Mod Menu). Created by zPright. Rein clientseitig. */
public class LiveEventScreen extends Screen {
	private static final String[] COMMANDS = {
		"Befehle:",
		"/liveevent start",
		"/liveevent stop",
		"/liveevent skin <Name>",
		"/liveevent size <1-16>",
		"/liveevent speed <1-3>",
		"/liveevent distance <0-64>",
		"/liveevent lightning <true|false>",
		"/liveevent status"
	};

	private final Screen parent;
	private final Config cfg = LiveEventClient.CONFIG;
	private Button start, stop;

	public LiveEventScreen(Screen parent) {
		super(Component.literal("Live Event"));
		this.parent = parent;
	}

	// ---------- Hilfsfunktionen (reflektiv, damit kleine API-Unterschiede nicht crashen) ----------

	private static void openScreen(Minecraft mc, Screen target) {
		if (mc == null) return;
		try {
			Object gui = Minecraft.class.getField("gui").get(mc);
			gui.getClass().getMethod("setScreen", Screen.class).invoke(gui, target);
			return;
		} catch (ReflectiveOperationException ignored) { }
		for (String name : new String[] {"setScreenAndShow", "setScreen"}) {
			try {
				Method m = Minecraft.class.getMethod(name, Screen.class);
				m.invoke(mc, target);
				return;
			} catch (ReflectiveOperationException ignored) { }
		}
		System.err.println("[LiveEvent] Konnte Screen nicht wechseln.");
	}

	private boolean inWorld() {
		return this.minecraft != null && this.minecraft.player != null && this.minecraft.level != null;
	}

	// ---------- Aufbau ----------

	@Override
	protected void init() {
		int w = 220;
		int x = this.width / 2 - w / 2;
		int y = 44;
		int step = 24;

		EditBox skin = new EditBox(this.font, x, y, w, 20, Component.literal("Skin"));
		skin.setMaxLength(16);
		skin.setValue(cfg.skin);
		skin.setHint(Component.literal("Spielername fuer den Skin"));
		skin.setResponder(v -> {
			if (v.matches("[A-Za-z0-9_]{1,16}")) cfg.skin = v;
		});
		this.addRenderableWidget(skin);
		y += step;

		this.addRenderableWidget(new Slider(x, y, w, (cfg.size - 1.0) / 15.0) {
			@Override protected void apply(double v) { cfg.size = Math.round((1.0 + v * 15.0) * 2.0) / 2.0; }
			@Override protected String label() { return String.format(Locale.ROOT, "Groesse: %.1fx", cfg.size); }
		});
		y += step;

		this.addRenderableWidget(new Slider(x, y, w, (cfg.speed - 1) / 2.0) {
			@Override protected void apply(double v) { cfg.speed = (int) Math.round(v * 2.0) + 1; }
			@Override protected String label() { return "Duck-Geschwindigkeit: " + cfg.speed + "x"; }
		});
		y += step;

		this.addRenderableWidget(new Slider(x, y, w, Math.min(cfg.chunks, 32) / 32.0) {
			@Override protected void apply(double v) { cfg.chunks = (int) Math.round(v * 32.0); }
			@Override protected String label() {
				return "Entfernung: " + (cfg.chunks == 0 ? "Maximal (Render Distance)" : cfg.chunks + " Chunks");
			}
		});
		y += step;

		this.addRenderableWidget(Button.builder(lightningText(), b -> {
			cfg.lightning = !cfg.lightning;
			b.setMessage(lightningText());
		}).bounds(x, y, w, 20).build());
		y += step + 6;

		start = Button.builder(Component.literal("Start"), b -> { cfg.save(); EventController.start(); })
				.bounds(x, y, w / 2 - 2, 20).build();
		stop = Button.builder(Component.literal("Stop"), b -> EventController.stop())
				.bounds(x + w / 2 + 2, y, w / 2 - 2, 20).build();
		start.active = inWorld();
		stop.active = inWorld();
		this.addRenderableWidget(start);
		this.addRenderableWidget(stop);
		y += step + 6;

		this.addRenderableWidget(Button.builder(Component.literal("Fertig"), b -> onClose())
				.bounds(x, y, w, 20).build());
	}

	private Component lightningText() {
		return Component.literal("Blitze: " + (cfg.lightning ? "AN" : "AUS"));
	}

	@Override
	public void onClose() {
		cfg.save();
		openScreen(this.minecraft, parent);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		g.text(this.font, "Live Event", this.width / 2 - this.font.width("Live Event") / 2, 12, 0xFFFFD700, true);
		String by = "Created by zPright - Private Mod, Special Event";
		g.text(this.font, by, this.width / 2 - this.font.width(by) / 2, 26, 0xFFAAAAAA, true);

		// Befehle unten rechts
		int lh = this.font.lineHeight + 2;
		int y = this.height - 6 - COMMANDS.length * lh;
		for (int i = 0; i < COMMANDS.length; i++) {
			String line = COMMANDS[i];
			int color = i == 0 ? 0xFFFFD700 : 0xFFCCCCCC;
			g.text(this.font, line, this.width - 6 - this.font.width(line), y + i * lh, color, true);
		}
	}

	/** Slider-Helfer: Wert 0..1. */
	private abstract static class Slider extends AbstractSliderButton {
		Slider(int x, int y, int w, double value) {
			super(x, y, w, 20, Component.empty(), Math.max(0.0, Math.min(1.0, value)));
			updateMessage();
		}
		protected abstract void apply(double v);
		protected abstract String label();
		@Override protected void updateMessage() { setMessage(Component.literal(label())); }
		@Override protected void applyValue() { apply(this.value); }
	}
}
