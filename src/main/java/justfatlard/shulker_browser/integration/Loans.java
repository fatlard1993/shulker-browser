package justfatlard.shulker_browser.integration;

import java.lang.reflect.Method;

import justfatlard.shulker_browser.Main;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Whether a player's pack is on loan, as Pandorical's loans say, where Pandorical is installed: an
 * arena's loadout, a lesson's props, a builder's materials, none of them theirs to move about.
 *
 * <p>Reached by name rather than by importing it, the way {@link ChestUtilsScreen} reaches
 * chest-utils, so this mod neither compiles nor runs against Pandorical. Without it nothing is ever
 * on loan. With it but no loans to find (one from before 15.35.0, or a renamed class), that is said
 * once in the log rather than left to look like a pack that is never lent.
 */
public final class Loans {
	private Loans() {}

	private static final String API = "justfatlard.pandorical.api.PandoricalApi";
	private static final String LOAN_API = "justfatlard.pandorical.api.LoanApi";

	private static boolean looked = false;
	private static Object loans = null;
	private static Method onLoan = null;

	/** Why this player's pack is not theirs right now, put to them, or null when it is. */
	public static Component why(ServerPlayer player) {
		if (!resolve()) return null;
		try {
			return (Component) onLoan.invoke(loans, player);
		} catch (ReflectiveOperationException | RuntimeException e) {
			Main.LOGGER.warn("Asking Pandorical whether {}'s pack is on loan failed; treated as their own", player.getGameProfile().name(), e);
			return null;
		}
	}

	private static synchronized boolean resolve() {
		if (looked) return onLoan != null;
		looked = true;

		if (!FabricLoader.getInstance().isModLoaded("pandorical")) return false;

		try {
			loans = Class.forName(API).getMethod("loans").invoke(null);
			onLoan = Class.forName(LOAN_API).getMethod("onLoan", ServerPlayer.class);
		} catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
			loans = null;
			onLoan = null;
			Main.LOGGER.warn("Pandorical is installed but its loans could not be found (15.35.0 and on); a pack on loan is not told apart", e);
		}
		return onLoan != null;
	}
}
