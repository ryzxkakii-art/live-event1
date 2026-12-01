package de.zpright.liveevent;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Verbindet das Einstellungs-Menue mit dem Zahnrad-Button im Mod Menu. */
public class LiveEventModMenu implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return parent -> new LiveEventScreen(parent);
	}
}
