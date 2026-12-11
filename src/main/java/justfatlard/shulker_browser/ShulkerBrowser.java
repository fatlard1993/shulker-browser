package justfatlard.shulker_browser;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ShulkerBoxBlock;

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
	 * Show this box's contents on an ordinary chest screen.
	 *
	 * <p>A real container menu rather than a drawn one, which is the whole reason this works on a
	 * client that has never heard of the mod: what the player gets is the chest screen they
	 * already know, with the shulker's own items in it, and every click is a click vanilla
	 * already knows how to send.
	 */
	public static void open(ServerPlayer player, ItemStack box) {
		ShulkerContents contents = new ShulkerContents(box);
		Component title = box.getHoverName();

		// chest-utils, where it is installed, for the sort and tidy buttons a container screen
		// full of somebody's overflow wants more than most.
		if (justfatlard.shulker_browser.integration.ChestUtilsScreen.show(player, contents, title, 3)) {
			return;
		}

		player.openMenu(new SimpleMenuProvider(
			(syncId, inventory, opener) -> ChestMenu.threeRows(syncId, inventory, contents), title));
	}
}
