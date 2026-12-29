package justfatlard.shulker_browser;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import org.jspecify.annotations.Nullable;

/** Opening a shulker box that is still in somebody's pocket. */
public final class ShulkerBrowser {
	private ShulkerBrowser() {}

	public static boolean isShulker(ItemStack stack) {
		return stack.getItem() instanceof BlockItem placed
			&& placed.getBlock() instanceof ShulkerBoxBlock;
	}

	/**
	 * Whether this player's pack is on loan (an arena's loadout, a lesson's props, as the mod lending
	 * it tells Pandorical), told to them and true. A box opened then would move things between a pack
	 * that is not theirs and a box that may outlast the loan: made from nothing one way, lost the other.
	 */
	public static boolean refusedOnLoan(ServerPlayer player) {
		Component lent = justfatlard.shulker_browser.integration.Loans.why(player);
		if (lent == null) return false;
		player.sendSystemMessage(Component.empty().append("You can't open a shulker box in hand while ").append(lent)
			.append(": what you are carrying isn't yours to pack away").withStyle(net.minecraft.ChatFormatting.RED), true);
		return true;
	}

	/**
	 * Whether a right-click here opens the box: one sitting in a pack or a chest. Not one shown as
	 * what a recipe would make, which is not there yet, nor one laid in a grid, which goes back to
	 * the pack as its screen closes.
	 */
	public static boolean opensFrom(Slot slot, Player player) {
		return switch (slot.getSection()) {
			case CONTAINER, INVENTORY, HOTBAR, EQUIPMENT -> isShulker(slot.getItem()) && slot.mayPickup(player);
			default -> false;
		};
	}

	/** The open box this menu shows, or null. Its squares come first, on either screen. */
	public static @Nullable ShulkerContents shownIn(AbstractContainerMenu menu) {
		return !menu.slots.isEmpty() && menu.slots.getFirst().container instanceof ShulkerContents contents ? contents : null;
	}

	/**
	 * Show this box's contents on the shulker box screen.
	 *
	 * <p>A real container menu rather than a drawn one, which is the whole reason this works on a
	 * client that has never heard of the mod: what the player gets is the screen they already know,
	 * with the box's own items in it, and every click is a click vanilla already knows how to send.
	 * A shulker box's rather than a chest's, whose squares take a shulker box without asking.
	 */
	public static void open(ServerPlayer player, ItemStack box, Container holder, int square) {
		ShulkerContents contents = contentsOf(player.level().getServer(), box, holder, square);
		if (!contents.stillValid(player)) return;
		Component title = box.getHoverName();

		// chest-utils, where it is installed, for the sort and tidy buttons a container screen
		// full of somebody's overflow wants more than most.
		if (justfatlard.shulker_browser.integration.ChestUtilsScreen.show(player, contents, title, 3)) {
			return;
		}

		player.openMenu(new SimpleMenuProvider(
			(syncId, inventory, opener) -> new ShulkerBoxMenu(syncId, inventory, contents), title));
	}

	/** One view of a box however many people are looking into it, so what one takes is gone for the rest. */
	private static ShulkerContents contentsOf(MinecraftServer server, ItemStack box, Container holder, int square) {
		for (ServerPlayer other : server.getPlayerList().getPlayers()) {
			ShulkerContents open = shownIn(other.containerMenu);
			if (open != null && open.box() == box && open.isThere()) return open;
		}
		return new ShulkerContents(box, holder, square);
	}

	/** Shuts the screen of every box no longer where it was opened. Asked here since not every menu asks its container. */
	static void shutTheGone(MinecraftServer server) {
		for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
			ShulkerContents open = shownIn(player.containerMenu);
			if (open != null && !open.stillValid(player)) player.closeContainer();
		}
	}
}
