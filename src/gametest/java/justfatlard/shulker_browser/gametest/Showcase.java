package justfatlard.shulker_browser.gametest;

import java.util.ArrayList;
import java.util.List;

import justfatlard.pandorical.gametest.Pictures;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.phys.Vec3;

/**
 * The picture for the readme: a shulker box in the pack right-clicked open, its contents on a chest
 * screen above the pack it never left.
 */
public final class Showcase implements FabricClientGameTest {
	private static final long SEED = 20261218L;
	/** The inventory menu's slot for the first hotbar square. */
	private static final int HOTBAR_FIRST = 36;

	@Override
	public void runTest(ClientGameTestContext context) {
		// Only a picture comes of this, so without -Ppictures its world is not built at all.
		if (!Pictures.wanted()) return;
		try (TestSingleplayerContext world = Pictures.world(context, SEED)) {
			TestServerContext server = world.getServer();
			TestServerConnection connection = world.getConnection();
			Pictures.stage(context, server, Pictures.MORNING);
			server.runCommand("gamemode survival @a");
			Vec3 spawn = server.computeOnServer(s -> connection.getServerPlayer().position());
			Pictures.look(server, spawn, spawn.add(0, 1.62, 6));
			Pictures.settle(context, connection);

			server.runOnServer(s -> {
				ServerPlayer player = connection.getServerPlayer();
				var pack = player.getInventory();
				pack.setItem(0, box(Items.SHULKER_BOX, "Mining trip",
					stack(Items.TORCH, 64), stack(Items.TORCH, 64), stack(Items.COOKED_BEEF, 32), stack(Items.IRON_PICKAXE, 1),
					stack(Items.IRON_PICKAXE, 1), stack(Items.WATER_BUCKET, 1), stack(Items.LADDER, 48), stack(Items.COBBLESTONE, 64),
					stack(Items.RAW_IRON, 37), stack(Items.COAL, 52), stack(Items.REDSTONE, 23), stack(Items.LAPIS_LAZULI, 18),
					stack(Items.DIAMOND, 5), stack(Items.RAW_GOLD, 12), stack(Items.OAK_PLANKS, 40), stack(Items.CRAFTING_TABLE, 1),
					stack(Items.FURNACE, 2), stack(Items.BREAD, 16)));
				pack.setItem(1, box(Items.DYED_SHULKER_BOX.pick(DyeColor.BLUE), null, stack(Items.OAK_LOG, 64)));
				pack.setItem(2, box(Items.DYED_SHULKER_BOX.pick(DyeColor.LIME), null, stack(Items.WHEAT_SEEDS, 64)));
				pack.setItem(3, stack(Items.DIAMOND_SWORD, 1));
				pack.setItem(4, stack(Items.BREAD, 12));
				pack.setItem(9, box(Items.DYED_SHULKER_BOX.pick(DyeColor.RED), null, stack(Items.REDSTONE, 64)));
				pack.setItem(10, stack(Items.STONE_BRICKS, 64));
				pack.setItem(11, stack(Items.GLASS, 41));
				player.inventoryMenu.clicked(HOTBAR_FIRST, 1, ContainerInput.PICKUP, player);
			});
			context.waitFor(client -> client.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>
				&& !(client.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen));
			context.waitTicks(10);
			Pictures.shootScreen(context, connection, "browsing");
		}
	}

	private static ItemStack stack(Item item, int count) {
		return new ItemStack(item, count);
	}

	/** A box packed with {@code contents}, named if {@code name} is not null. */
	private static ItemStack box(Item colour, String name, ItemStack... contents) {
		ItemStack box = new ItemStack(colour);
		List<ItemStack> items = new ArrayList<>(List.of(contents));
		box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
		if (name != null) box.set(DataComponents.CUSTOM_NAME, Component.literal(name));
		return box;
	}
}
