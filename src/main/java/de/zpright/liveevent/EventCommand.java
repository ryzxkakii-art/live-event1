package de.zpright.liveevent;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;

/** Client-Befehle: werden nie an den Server geschickt, funktionieren also auf jedem Server. */
public class EventCommand {
	private static void msg(FabricClientCommandSource src, String text) {
		src.sendFeedback(Component.literal("[Live Event] " + text));
	}

	public static void register(CommandDispatcher<FabricClientCommandSource> d) {
		Config c = LiveEventClient.CONFIG;
		d.register(ClientCommands.literal("liveevent")
			.then(ClientCommands.literal("start").executes(ctx -> {
				msg(ctx.getSource(), EventController.start() ? "Event gestartet." : "Du musst in einer Welt sein.");
				return 1;
			}))
			.then(ClientCommands.literal("stop").executes(ctx -> {
				EventController.stop();
				msg(ctx.getSource(), "Event gestoppt.");
				return 1;
			}))
			.then(ClientCommands.literal("skin").then(ClientCommands.argument("name", StringArgumentType.word()).executes(ctx -> {
				String n = StringArgumentType.getString(ctx, "name");
				if (!n.matches("[A-Za-z0-9_]{1,16}")) {
					msg(ctx.getSource(), "Ungueltiger Spielername.");
					return 0;
				}
				c.skin = n; c.save();
				msg(ctx.getSource(), "Skin: " + n);
				return 1;
			})))
			.then(ClientCommands.literal("size").then(ClientCommands.argument("wert", DoubleArgumentType.doubleArg(1.0, 16.0)).executes(ctx -> {
				c.size = DoubleArgumentType.getDouble(ctx, "wert"); c.save();
				msg(ctx.getSource(), "Groesse: " + c.size);
				return 1;
			})))
			.then(ClientCommands.literal("speed").then(ClientCommands.argument("stufe", IntegerArgumentType.integer(1, 3)).executes(ctx -> {
				c.speed = IntegerArgumentType.getInteger(ctx, "stufe"); c.save();
				msg(ctx.getSource(), "Geschwindigkeit: " + c.speed + "x");
				return 1;
			})))
			.then(ClientCommands.literal("distance").then(ClientCommands.argument("chunks", IntegerArgumentType.integer(0, 64)).executes(ctx -> {
				c.chunks = IntegerArgumentType.getInteger(ctx, "chunks"); c.save();
				msg(ctx.getSource(), c.chunks == 0 ? "Entfernung: maximal (Render Distance)" : "Entfernung: " + c.chunks + " Chunks");
				return 1;
			})))
			.then(ClientCommands.literal("lightning").then(ClientCommands.argument("an", BoolArgumentType.bool()).executes(ctx -> {
				c.lightning = BoolArgumentType.getBool(ctx, "an"); c.save();
				msg(ctx.getSource(), "Blitze: " + (c.lightning ? "an" : "aus"));
				return 1;
			})))
			.then(ClientCommands.literal("status").executes(ctx -> {
				msg(ctx.getSource(), (EventController.isRunning() ? "laeuft" : "gestoppt") + " | Skin=" + c.skin
						+ ", Groesse=" + c.size + ", Speed=" + c.speed + "x, Chunks="
						+ (c.chunks == 0 ? "max" : c.chunks) + ", Blitze=" + c.lightning);
				return 1;
			})));
	}
}
