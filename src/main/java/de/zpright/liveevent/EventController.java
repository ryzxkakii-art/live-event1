package de.zpright.liveevent;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.levelgen.Heightmap;

import java.lang.reflect.Method;
import java.util.Random;

/**
 * Rein clientseitig: Die Figur ist ein lokales Mannequin, das nur in DEINEM Client existiert.
 * Es werden keine Pakete an den Server gesendet, andere Spieler sehen nichts davon.
 */
public class EventController {
	private static final Random RND = new Random();
	private static final int FIGURE_ID = 2_000_000_001;   // ausserhalb der Server-IDs
	private static int boltId = 2_000_000_100;

	private static boolean running;
	private static Entity figure;
	private static ClientLevel figureLevel;
	private static double dirX, dirZ, side;
	private static int moveDir = 1, flipTimer, lightningTimer, spawnFailures, spawnCooldown;
	private static long t;
	private static boolean leftHand, crouched;
	private static String appliedSkin;
	private static double appliedSize;

	public static boolean isRunning() { return running; }

	public static boolean start() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return false;
		stop();
		float yaw = mc.player.getYRot() * (float) Math.PI / 180f;
		dirX = -Math.sin(yaw);
		dirZ = Math.cos(yaw);
		side = 0; t = 0; flipTimer = 40; lightningTimer = 60; spawnFailures = 0; spawnCooldown = 0;
		running = true;
		return true;
	}

	public static void stop() {
		running = false;
		removeFigure();
	}

	private static void removeFigure() {
		try {
			if (figure != null) figure.discard();
		} catch (Exception ignored) { }
		figure = null;
		figureLevel = null;
	}

	private static void msg(Minecraft mc, String text) {
		try {
			if (mc.player != null) mc.player.displayClientMessage(Component.literal("[Live Event] " + text), false);
		} catch (Exception ignored) { }
	}

	// ---------------- Skin (reflektiv, damit kleine API-Unterschiede nicht crashen) ----------------

	private static boolean applySkin(Entity e, String name) {
		try {
			Class<?> rp = Class.forName("net.minecraft.world.item.component.ResolvableProfile");
			Object profile = rp.getMethod("createUnresolved", String.class).invoke(null, name);
			for (Class<?> c = e.getClass(); c != null; c = c.getSuperclass()) {
				for (Method m : c.getDeclaredMethods()) {
					if (m.getName().equals("setProfile") && m.getParameterCount() == 1
							&& m.getParameterTypes()[0].isInstance(profile)) {
						m.setAccessible(true);
						m.invoke(e, profile);
						return true;
					}
				}
			}
			Class<?> dc = Class.forName("net.minecraft.core.component.DataComponents");
			Object type = dc.getField("PROFILE").get(null);
			for (Class<?> c = e.getClass(); c != null; c = c.getSuperclass()) {
				for (Method m : c.getDeclaredMethods()) {
					if (m.getName().equals("setComponent") && m.getParameterCount() == 2) {
						m.setAccessible(true);
						m.invoke(e, type, profile);
						return true;
					}
				}
			}
		} catch (Throwable ex) {
			System.err.println("[LiveEvent] Skin konnte nicht gesetzt werden: " + ex);
		}
		return false;
	}

	private static void applySize(Entity e, double size) {
		if (e instanceof LivingEntity le && le.getAttribute(Attributes.SCALE) != null) {
			le.getAttribute(Attributes.SCALE).setBaseValue(size);
		}
	}

	// ---------------- Hilfen ----------------

	private static boolean chunkLoaded(ClientLevel level, BlockPos pos) {
		try {
			Method m = level.getClass().getMethod("hasChunkAt", BlockPos.class);
			return (Boolean) m.invoke(level, pos);
		} catch (Throwable t) {
			return true;
		}
	}

	private static int renderDistance(Minecraft mc) {
		try {
			Method m = mc.options.getClass().getMethod("getEffectiveRenderDistance");
			return (Integer) m.invoke(mc.options);
		} catch (Throwable ex) {
			return mc.options.renderDistance().get();
		}
	}

	private static double groundY(ClientLevel level, double x, double z, double fallback) {
		BlockPos p = BlockPos.containing(x, fallback, z);
		if (!chunkLoaded(level, p)) return fallback;
		return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p).getY();
	}

	// ---------------- Tick ----------------

	public static void tick(Minecraft mc) {
		if (!running) return;
		try {
			doTick(mc);
		} catch (Throwable ex) {
			System.err.println("[LiveEvent] Fehler, Event wird gestoppt: " + ex);
			ex.printStackTrace();
			msg(mc, "Fehler: " + ex + " (Event gestoppt)");
			stop();
		}
	}

	private static void doTick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null || mc.player == null) { stop(); return; }   // Welt verlassen
		Config cfg = LiveEventClient.CONFIG;

		if (figure != null && (figureLevel != level || figure.isRemoved())) { figure = null; figureLevel = null; }
		if (spawnCooldown > 0) spawnCooldown--;

		// --- Entfernung: nie weiter als die geladene Render Distance ---
		int maxChunks = Math.max(2, renderDistance(mc) - 1);
		int chunks = cfg.chunks <= 0 ? maxChunks : Math.min(cfg.chunks, maxChunks);
		double dist = chunks * 16.0;

		// --- Zufaellige Links/Rechts-Bewegung ---
		if (--flipTimer <= 0) {
			moveDir = RND.nextBoolean() ? 1 : -1;
			flipTimer = 40 + RND.nextInt(80);
		}
		double sideLimit = 12 + cfg.size * 3;
		side += moveDir * 0.3 * cfg.speed;
		if (side > sideLimit) { side = sideLimit; moveDir = -1; }
		if (side < -sideLimit) { side = -sideLimit; moveDir = 1; }

		double rx = -dirZ, rz = dirX;
		double x = mc.player.getX() + dirX * dist + rx * side;
		double z = mc.player.getZ() + dirZ * dist + rz * side;
		double y = groundY(level, x, z, mc.player.getY());
		float yaw = (float) Math.toDegrees(Math.atan2(-(rx * moveDir), rz * moveDir));

		// --- Figur erstellen ---
		if (figure == null) {
			if (spawnCooldown > 0) return;
			spawnCooldown = 40;
			Entity e = EntityTypes.MANNEQUIN.create(level, EntitySpawnReason.LOAD);
			if (e == null) {
				if (++spawnFailures >= 3) { msg(mc, "Figur konnte nicht erstellt werden. Event gestoppt."); stop(); }
				return;
			}
			e.setId(FIGURE_ID);
			e.setNoGravity(true);
			e.setPos(x, y, z);
			if (!applySkin(e, cfg.skin)) msg(mc, "Skin konnte nicht gesetzt werden (Standard-Skin wird genutzt).");
			applySize(e, cfg.size);
			level.addEntity(e);
			figure = e;
			figureLevel = level;
			appliedSkin = cfg.skin;
			appliedSize = cfg.size;
			spawnFailures = 0;
			t = 0;
		}
		Entity e = figure;

		// Skin-/Groessen-Aenderung live uebernehmen
		if (!cfg.skin.equals(appliedSkin)) { applySkin(e, cfg.skin); appliedSkin = cfg.skin; }
		if (cfg.size != appliedSize) { applySize(e, cfg.size); appliedSize = cfg.size; }

		// --- Bewegen (alte Position fuer weiche Darstellung merken) ---
		e.xo = e.getX(); e.yo = e.getY(); e.zo = e.getZ();
		e.setPos(x, y, z);
		e.setYRot(yaw);
		e.yRotO = yaw;
		if (e instanceof LivingEntity le) {
			le.yBodyRot = yaw; le.yBodyRotO = yaw;
			le.yHeadRot = yaw; le.yHeadRotO = yaw;
		}

		// --- Ducken + in die Luft schlagen (1x / 2x / 3x) ---
		int cycle = Math.max(6, 30 / cfg.speed);
		long phase = t++ % cycle;
		if (phase == 0) crouched = true;
		if (phase == (cycle * 2) / 3) crouched = false;
		e.setPose(crouched ? Pose.CROUCHING : Pose.STANDING);
		if (phase == cycle / 3 && e instanceof LivingEntity le) {
			le.swing(leftHand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
			leftHand = !leftHand;
		}

		// --- Normale Vanilla-Blitze neben der Figur (nur visuell, kein Feuer/Schaden moeglich) ---
		if (cfg.lightning && --lightningTimer <= 0) {
			lightningTimer = 30 + RND.nextInt(90);
			double ang = RND.nextDouble() * Math.PI * 2;
			double r = 4 + cfg.size * (0.7 + RND.nextDouble() * 0.8);
			double bx = x + Math.cos(ang) * r, bz = z + Math.sin(ang) * r;
			double by = groundY(level, bx, bz, y);
			LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
			if (bolt != null) {
				if (++boltId > 2_000_900_000) boltId = 2_000_000_100;
				bolt.setId(boltId);
				bolt.setPos(bx, by, bz);
				level.addEntity(bolt);
			}
		}
	}
}
