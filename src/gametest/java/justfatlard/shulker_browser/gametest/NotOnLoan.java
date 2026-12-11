package justfatlard.shulker_browser.gametest;

import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicBoolean;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * No box opens from a pack on loan (an arena's loadout, a lesson's props), and one opens again once
 * the loan is over. Only where Pandorical is loaded, as in a run beside other mods: it is Pandorical
 * that says a pack is on loan, and this mod reaches it by name, so the test lends by name too.
 */
public final class NotOnLoan implements FabricClientGameTest {
	private static final int HOTBAR_FIRST = 36;
	private static final AtomicBoolean LENT = new AtomicBoolean();
	private static final AtomicBoolean REGISTERED = new AtomicBoolean();

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!FabricLoader.getInstance().isModLoaded("pandorical")) return;
		if (!"full".equals(System.getProperty("pandorical.test.level"))) return;
		if (REGISTERED.compareAndSet(false, true)) lend();
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			TestServerConnection connection = world.getConnection();
			connection.waitForChunksRender();
			try {
				LENT.set(true);
				server.runOnServer(s -> {
					ServerPlayer player = connection.getServerPlayer();
					player.getInventory().setItem(0, new ItemStack(Items.SHULKER_BOX));
					player.inventoryMenu.clicked(HOTBAR_FIRST, 1, ContainerInput.PICKUP, player);
				});
				context.waitTicks(10);
				check(server.computeOnServer(s -> connection.getServerPlayer().containerMenu == connection.getServerPlayer().inventoryMenu),
					"a box opened from a pack on loan");
				LENT.set(false);
				server.runOnServer(s -> {
					ServerPlayer player = connection.getServerPlayer();
					player.inventoryMenu.clicked(HOTBAR_FIRST, 1, ContainerInput.PICKUP, player);
				});
				server.waitFor(s -> connection.getServerPlayer().containerMenu != connection.getServerPlayer().inventoryMenu, 40);
			} finally {
				LENT.set(false);
			}
		}
		context.waitTicks(10);
	}

	/** A lender that lends while {@link #LENT} is set, put to Pandorical's loans by name. */
	private static void lend() {
		try {
			Class<?> lenderType = Class.forName("justfatlard.pandorical.api.LoanApi$Lender");
			Object lender = Proxy.newProxyInstance(lenderType.getClassLoader(), new Class<?>[] {lenderType}, (proxy, method, args) ->
				switch (method.getName()) {
					case "lent" -> LENT.get() ? Component.literal("playing a test game") : null;
					case "hashCode" -> System.identityHashCode(proxy);
					case "equals" -> proxy == args[0];
					default -> "test lender";
				});
			Object loans = Class.forName("justfatlard.pandorical.api.PandoricalApi").getMethod("loans").invoke(null);
			Class.forName("justfatlard.pandorical.api.LoanApi").getMethod("register", lenderType).invoke(loans, lender);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("could not lend through Pandorical's loans", e);
		}
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError(what);
	}
}
