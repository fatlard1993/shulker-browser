package justfatlard.shulker_browser;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * A shulker box's contents, as a container you can actually work in.
 *
 * <p>The box is an item and its contents are a component on that item, which is a picture of an
 * inventory rather than an inventory: nothing can be put into it or taken out of it in place. This
 * unpacks that picture into a real container, lets a menu use it, and paints it back onto the item
 * every time something moves.
 *
 * <p>Written back on every change rather than on close, because a screen can end without closing -
 * a disconnect, a crash, a server going down - and a shulker that quietly forgot the last thing
 * you put in it is worse than one you could not open at all.
 */
public final class ShulkerContents extends SimpleContainer {
	/** A shulker box holds a chest's worth, which is what the menu below it assumes too. */
	public static final int SLOTS = 27;

	private final ItemStack box;

	/** The pack or chest the box sits in, and which of its squares. */
	private final Container holder;
	private final int square;

	public ShulkerContents(ItemStack box, Container holder, int square) {
		super(SLOTS);
		this.box = box;
		this.holder = holder;
		this.square = square;
		box.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(getItems());
	}

	public ItemStack box() {
		return this.box;
	}

	/**
	 * Whether the box is still where it was opened. The game moves an item by copying it, so a box
	 * picked up, dropped or sorted elsewhere is another object, and this one is what it was before:
	 * anything written to it is lost, and anything taken out of it is in the other as well.
	 */
	public boolean isThere() {
		return !this.box.isEmpty() && this.holder.getItem(this.square) == this.box;
	}

	@Override
	public boolean stillValid(Player player) {
		return isThere() && this.holder.stillValid(player);
	}

	@Override
	public ItemStack getItem(int slot) {
		return isThere() ? super.getItem(slot) : ItemStack.EMPTY;
	}

	@Override
	public ItemStack removeItem(int slot, int count) {
		return isThere() ? super.removeItem(slot, count) : ItemStack.EMPTY;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		return isThere() ? super.removeItemNoUpdate(slot) : ItemStack.EMPTY;
	}

	@Override
	public void setChanged() {
		super.setChanged();
		if (!isThere()) return;
		this.box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(getItems()));
		// The chest it sits in is saved only if it is told something in it changed.
		this.holder.setChanged();
	}

	/**
	 * Whether this box is allowed to hold that.
	 *
	 * <p>No shulker inside a shulker, which is vanilla's rule and worth keeping: a box that holds
	 * boxes is a bag of holding, and the reason vanilla says no is that the contents of the inner
	 * one stop being visible to anything that looks at the outer one.
	 */
	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return isThere() && (stack.isEmpty() || stack.getItem().canFitInsideContainerItems());
	}
}
