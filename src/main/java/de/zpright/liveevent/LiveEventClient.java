package de.zpright.liveevent;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

/** Live Event - Created by zPright - Private Mod, Special Event. Rein clientseitig (nur fuer dich sichtbar). */
public class LiveEventClient implements ClientModInitializer {
	public static final String MOD_ID = "liveevent";
	public static final Config CONFIG = Config.load();

	@Override
	public void onInitializeClient() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> EventCommand.register(dispatcher));
		ClientTickEvents.END_CLIENT_TICK.register(EventController::tick);
	}
}
