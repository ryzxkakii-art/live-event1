package de.zpright.liveevent;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

public class Config {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("liveevent.json");

	public String skin = "Notch";       // Spielername, dessen Skin die Figur bekommt
	public double size = 10.0;          // Groesse 1.0 - 16.0 (16 = Vanilla-Maximum, 10 = ca. wie im Video)
	public int speed = 1;               // 1x, 2x, 3x
	public int chunks = 0;              // Entfernung in Chunks, 0 = maximal (Render Distance)
	public boolean lightning = true;    // Blitze an/aus

	public static Config load() {
		try {
			if (Files.exists(FILE)) {
				Config c = GSON.fromJson(Files.readString(FILE), Config.class);
				if (c != null) {
					if (c.skin == null || !c.skin.matches("[A-Za-z0-9_]{1,16}")) c.skin = "Notch";
					c.size = Math.max(1.0, Math.min(16.0, c.size));
					c.speed = Math.max(1, Math.min(3, c.speed));
					c.chunks = Math.max(0, Math.min(64, c.chunks));
					return c;
				}
			}
		} catch (Exception e) {
			System.err.println("[LiveEvent] Config konnte nicht geladen werden: " + e);
		}
		Config c = new Config();
		c.save();
		return c;
	}

	public void save() {
		try {
			Files.writeString(FILE, GSON.toJson(this));
		} catch (Exception e) {
			System.err.println("[LiveEvent] Config konnte nicht gespeichert werden: " + e);
		}
	}
}
