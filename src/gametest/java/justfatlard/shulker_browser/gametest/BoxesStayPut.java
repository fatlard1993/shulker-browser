package justfatlard.shulker_browser.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/**
 * An open box keeps what is in it, whatever is done around its screen, for one person or two, and the
 * chest it sits in knows it has something to save.
 */
public final class BoxesStayPut implements FabricClientGameTest {
	private static final int DIAMONDS = 5;
	/** The inventory menu's first hotbar square, and the same one under an open box. */
	private static final int HOTBAR = 36, HOTBAR_BELOW = 54;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			TestServerConnection connection = world.getConnection();
			connection.waitForChunksRender();
			server.runOnServer(s -> connection.getServerPlayer().setGameMode(GameType.SURVIVAL));

			opened(server, connection, player -> {
				player.containerMenu.clicked(HOTBAR_BELOW, 0, ContainerInput.PICKUP, player);
				takeFirst(player);
			});
			has(context, server, connection, "the box picked up while open");

			opened(server, connection, player -> {
				player.containerMenu.clicked(HOTBAR_BELOW + 3, 0, ContainerInput.SWAP, player);
				takeFirst(player);
			});
			has(context, server, connection, "the box sent to another square by a number key while open");

			opened(server, connection, player -> {
				player.drop(true);
				takeFirst(player);
			});
			has(context, server, connection, "the box dropped while open");
			server.runOnServer(s -> check(connection.getServerPlayer().containerMenu == connection.getServerPlayer().inventoryMenu,
				"the screen of a box dropped while open is still up"));

			opened(server, connection, player -> {
				player.getInventory().setItem(1, box());
				player.containerMenu.clicked(HOTBAR_BELOW + 1, 0, ContainerInput.QUICK_MOVE, player);
				check(player.getInventory().getItem(1).is(Items.SHULKER_BOX), "a box went into a box by shift-click");
				player.containerMenu.clicked(HOTBAR_BELOW + 1, 0, ContainerInput.PICKUP, player);
				player.containerMenu.clicked(9, 0, ContainerInput.PICKUP, player);
				check(player.containerMenu.getCarried().is(Items.SHULKER_BOX), "a box went into a box by hand");
				player.containerMenu.setCarried(ItemStack.EMPTY);
			});
			has(context, server, connection, "a second box offered to it");

			// A dyed copy, shown and not yet made.
			server.runOnServer(s -> {
				ServerPlayer player = reset(connection);
				player.inventoryMenu.getSlot(1).set(box());
				player.inventoryMenu.getSlot(2).set(new ItemStack(Items.DYE.pick(net.minecraft.world.item.DyeColor.RED)));
				check(player.inventoryMenu.getSlot(0).hasItem(), "the grid shows no dyed box: the scene is wrong");
				player.inventoryMenu.clicked(0, 1, ContainerInput.PICKUP, player);
			});
			context.waitTicks(5);
			server.runOnServer(s -> {
				ServerPlayer player = connection.getServerPlayer();
				if (player.containerMenu != player.inventoryMenu) takeFirst(player);
			});
			has(context, server, connection, "a dyed copy of it clicked in the crafting grid");

			twoAtOnce(context, server, connection);
		}
		context.waitTicks(10);
	}

	private static void twoAtOnce(ClientGameTestContext context, TestServerContext server, TestServerConnection connection) {
		BlockPos[] at = new BlockPos[1];
		ServerPlayer[] other = new ServerPlayer[1];
		server.runOnServer(s -> {
			ServerPlayer player = reset(connection);
			ServerLevel level = player.level();
			at[0] = player.blockPosition().above(2);
			level.setBlockAndUpdate(at[0], Blocks.CHEST.defaultBlockState());
			Container chest = (Container) level.getBlockEntity(at[0]);
			chest.setItem(0, box());
			other[0] = join(level, player);
			for (ServerPlayer each : List.of(player, other[0])) {
				ChestMenu menu = ChestMenu.threeRows(1, each.getInventory(), chest);
				menu.clicked(0, 1, ContainerInput.PICKUP, each);
			}
		});
		context.waitTicks(5);
		server.runOnServer(s -> {
			ServerPlayer player = connection.getServerPlayer();
			ServerLevel level = player.level();
			for (ServerPlayer each : List.of(player, other[0])) check(each.containerMenu != each.inventoryMenu, each.getPlainTextName() + " has no box open: the scene is wrong");
			level.getChunkAt(at[0]).tryMarkSaved();
			check(!level.getChunkAt(at[0]).isUnsaved(), "the chunk still has something to save: the scene is wrong");
			takeFirst(player);
			boolean told = level.getChunkAt(at[0]).isUnsaved();
			takeFirst(other[0]);
			int out = player.getInventory().countItem(Items.DIAMOND) + other[0].getInventory().countItem(Items.DIAMOND);
			int in = inside(((Container) level.getBlockEntity(at[0])).getItem(0));
			other[0].connection.onDisconnect(new DisconnectionDetails(Component.literal("the test is over")));
			check(out + in == DIAMONDS, "two people at one box: " + out + " diamonds taken out and " + in + " left in it, of " + DIAMONDS);
			check(told, "the chest a box sits in was not told it changed");
		});
	}

	/** Somebody else on the server, with no game behind them. */
	private static ServerPlayer join(ServerLevel level, ServerPlayer beside) {
		GameProfile profile = new GameProfile(UUID.randomUUID(), "looks-in-too");
		ServerPlayer player = new ServerPlayer(level.getServer(), level, profile, ClientInformation.createDefault());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		level.getServer().getPlayerList().placeNewPlayer(connection, player, CommonListenerCookie.createInitial(profile, false));
		player.setGameMode(GameType.SURVIVAL);
		player.teleportTo(level, beside.getX(), beside.getY(), beside.getZ(), java.util.Set.of(), 0, 0, true);
		return player;
	}

	/** A box of five diamonds in the first hotbar square, opened, then this done. */
	private static void opened(TestServerContext server, TestServerConnection connection, Consumer<ServerPlayer> then) {
		server.runOnServer(s -> {
			ServerPlayer player = reset(connection);
			player.getInventory().setItem(0, box());
			player.inventoryMenu.clicked(HOTBAR, 1, ContainerInput.PICKUP, player);
		});
		server.waitFor(s -> connection.getServerPlayer().containerMenu != connection.getServerPlayer().inventoryMenu, 40);
		server.runOnServer(s -> then.accept(connection.getServerPlayer()));
	}

	private static ServerPlayer reset(TestServerConnection connection) {
		ServerPlayer player = connection.getServerPlayer();
		player.closeContainer();
		player.inventoryMenu.setCarried(ItemStack.EMPTY);
		player.getInventory().clearContent();
		player.getInventory().setSelectedSlot(0);
		player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(16)).forEach(ItemEntity::discard);
		return player;
	}

	private static void takeFirst(ServerPlayer player) {
		player.containerMenu.clicked(0, 0, ContainerInput.QUICK_MOVE, player);
	}

	/** Five diamonds in all, a moment later with every screen shut: loose, in boxes, in the pack and on the ground. */
	private static void has(ClientGameTestContext context, TestServerContext server, TestServerConnection connection, String after) {
		context.waitTicks(3);
		server.runOnServer(s -> {
			ServerPlayer player = connection.getServerPlayer();
			int found = 0;
			if (player.containerMenu != player.inventoryMenu) found += count(player.containerMenu.getCarried());
			found += count(player.inventoryMenu.getCarried());
			for (int slot = 1; slot < 5; slot++) found += count(player.inventoryMenu.getSlot(slot).getItem());
			for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) found += count(player.getInventory().getItem(slot));
			for (ItemEntity lying : player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(16))) found += count(lying.getItem());
			check(found == DIAMONDS, after + ": " + found + " diamonds, not " + DIAMONDS);
		});
		server.runOnServer(s -> {
			if (!after.startsWith("the box dropped")) reset(connection);
		});
	}

	private static int count(ItemStack stack) {
		return stack.is(Items.DIAMOND) ? stack.getCount() : inside(stack);
	}

	private static int inside(ItemStack box) {
		return box.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream()
			.filter(item -> item.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum();
	}

	private static ItemStack box() {
		ItemStack box = new ItemStack(Items.SHULKER_BOX);
		box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND, DIAMONDS))));
		return box;
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError(what);
	}
}
