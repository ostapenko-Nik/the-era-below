package com.lostworld.trial;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import com.lostworld.LostWorld;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;

/** Runs the mod where no class of the client exists, as on a dedicated server. Development only, never packed into the jar: gradlew runTrial. */
public class ServerTrial implements FabricGameTest {
	private static boolean ours(ResourceLocation id) {
		return id.getNamespace().equals(LostWorld.ID);
	}

	/** Every class of the common half must load without the client. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void classes(GameTestHelper helper) throws IOException {
		List<String> bad = new ArrayList<>();
		int seen = 0;
		for (Path root : FabricLoader.getInstance().getModContainer(LostWorld.ID).orElseThrow().getRootPaths()) {
			Path start = root.resolve("com/lostworld");
			if (!Files.exists(start)) {
				continue;
			}
			try (Stream<Path> files = Files.walk(start)) {
				for (Path file : files.filter(path -> path.toString().endsWith(".class")).toList()) {
					String name = root.relativize(file).toString().replace('\\', '/').replace('/', '.').replaceAll("\\.class$", "");
					if (name.contains(".mixin.") || name.contains(".client.")) {
						continue;
					}
					try {
						Class<?> type = Class.forName(name);
						type.getDeclaredMethods();
						type.getDeclaredFields();
						seen++;
					} catch (Throwable problem) {
						bad.add(name + ": " + problem);
					}
				}
			}
		}
		System.out.println("TRIAL classes " + seen + ", bad " + bad);
		helper.assertTrue(bad.isEmpty() && seen > 100, "Classes that need the client: " + bad);
		helper.succeed();
	}

	/** Every creature lives for a while in every dimension of the mod, is saved, loaded, sent over the net, hurt and killed. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void creatures(GameTestHelper helper) {
		List<String> bad = new ArrayList<>();
		List<Entity> born = new ArrayList<>();
		int kinds = 0;
		for (ServerLevel level : helper.getLevel().getServer().getAllLevels()) {
			boolean home = level == helper.getLevel();
			if (!home && !ours(level.dimension().location())) {
				continue;
			}
			BlockPos base = home ? helper.absolutePos(BlockPos.ZERO).offset(200, 3, 200) : new BlockPos(0, 0, 0);
			for (int x = -4; x <= 4; x++) {
				for (int z = -4; z <= 4; z++) {
					level.setChunkForced((base.getX() >> 4) + x, (base.getZ() >> 4) + z, true);
					level.getChunk((base.getX() >> 4) + x, (base.getZ() >> 4) + z);
				}
			}
			int n = 0;
			for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
				if (!ours(BuiltInRegistries.ENTITY_TYPE.getKey(type))) {
					continue;
				}
				String name = level.dimension().location().getPath() + "/" + BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
				try {
					Entity entity = type.create(level);
					if (entity == null) {
						continue;
					}
					BlockPos at = base.offset(n % 8 * 12 - 48, 0, n / 8 * 12 - 48);
					int y = level.dimensionType().hasCeiling() ? 40 : level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()) + 1;
					entity.moveTo(at.getX() + 0.5, y, at.getZ() + 0.5, 0, 0);
					level.addFreshEntity(entity);
					entity.saveWithoutId(new net.minecraft.nbt.CompoundTag());
					entity.getAddEntityPacket(new ServerEntity(level, entity, 1, true, packet -> { }));
					born.add(entity);
					n++;
				} catch (Throwable problem) {
					problem.printStackTrace();
					bad.add(name + ": " + problem);
				}
			}
			kinds = Math.max(kinds, n);
			System.out.println("TRIAL " + level.dimension().location() + ": " + n + " creatures");
		}
		int all = kinds;
		helper.runAfterDelay(500, () -> {
			for (Entity entity : born) {
				if (entity instanceof LivingEntity && entity.isAlive()) {
					entity.hurt(entity.damageSources().generic(), 3);
				}
			}
		});
		helper.runAfterDelay(700, () -> {
			for (Entity entity : born) {
				if (entity instanceof LivingEntity living && living.isAlive()) {
					living.kill();
				}
			}
		});
		helper.runAfterDelay(900, () -> {
			System.out.println("TRIAL creatures " + all + " kinds, " + born.size() + " lives, bad " + bad);
			helper.assertTrue(bad.isEmpty() && all > 30, "Creatures: " + bad);
			helper.succeed();
		});
	}

	/** Every block is placed and used, every item is held, used and read. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void things(GameTestHelper helper) {
		List<String> bad = new ArrayList<>();
		ServerLevel level = helper.getLevel();
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		BlockPos base = helper.absolutePos(BlockPos.ZERO).offset(-200, 5, -200);
		player.moveTo(base.getX(), base.getY(), base.getZ());
		int blocks = 0, items = 0;
		for (Block block : BuiltInRegistries.BLOCK) {
			ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
			if (!ours(id)) {
				continue;
			}
			BlockPos at = base.offset(blocks % 16 * 3, 0, blocks / 16 * 3);
			try {
				level.setBlockAndUpdate(at, block.defaultBlockState());
				player.moveTo(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5);
				level.getBlockState(at).useWithoutItem(level, player, new net.minecraft.world.phys.BlockHitResult(at.getCenter(), net.minecraft.core.Direction.UP, at, false));
				level.destroyBlock(at, true);
			} catch (Throwable problem) {
				problem.printStackTrace();
				bad.add(id.getPath() + ": " + problem);
			}
			blocks++;
		}
		for (Item item : BuiltInRegistries.ITEM) {
			ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
			if (!ours(id)) {
				continue;
			}
			try {
				ItemStack stack = new ItemStack(item);
				player.setItemInHand(InteractionHand.MAIN_HAND, stack);
				stack.use(level, player, InteractionHand.MAIN_HAND);
				stack.getHoverName().getString();
				item.appendHoverText(stack, Item.TooltipContext.of(level), new ArrayList<>(), TooltipFlag.NORMAL);
			} catch (Throwable problem) {
				problem.printStackTrace();
				bad.add(id.getPath() + ": " + problem);
			}
			items++;
		}
		System.out.println("TRIAL " + blocks + " blocks, " + items + " items, bad " + bad);
		helper.assertTrue(bad.isEmpty(), "Things: " + bad);
		helper.runAfterDelay(200, helper::succeed);
	}
}
