package justfatlard.shulker_browser;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Main implements ModInitializer {
	public static final String MOD_ID = "shulker-browser-justfatlard";
	private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		// Nothing to register. The whole mod is one interception and a container view of an item
		// that already holds everything it needs.
		LOGGER.info("Loaded");
	}
}
