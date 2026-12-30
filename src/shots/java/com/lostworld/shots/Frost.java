package com.lostworld.shots;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.lostworld.Glacier;
import com.lostworld.LostWorld;
import com.lostworld.block.GlacierBrazierBlock;
import com.lostworld.block.SignTileBlock;
import com.lostworld.client.FateScreen;
import com.lostworld.entity.Dinosaur;
import com.lostworld.entity.Rimecrest;
import com.lostworld.world.Cavern;
import com.lostworld.world.Fate;
import com.lostworld.world.FateNote;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Plays for the temple under the glacier, its keeper and what comes after. */
final class Frost {
	static final Set<String> PLAYS = Set.of("temple", "rimecrest", "thaw", "polar");
	private static Vec3 field;
	private static BlockPos base;
	private static BlockPos vale;
	private static int over;

	private Frost() {
	}

	private static void say(String text, Object... args) {
		System.out.println("SHOT PLAY " + String.format(java.util.Locale.ROOT, text, args));
	}

	private static BlockPos at(int a, int h, int c) {
		return base.offset(a, h, c);
	}

	private static BlockPos middle(Cavern cavern) {
		return new BlockPos(Math.floorDiv(cavern.centerX, 512) * 512 + 256, 64, Math.floorDiv(cavern.centerZ, 512) * 512 + 256);
	}

	static void set(ServerLevel level, ServerPlayer player, Cavern cavern, String scene, Vec3 middle) {
		field = middle;
		base = middle(cavern);
		over = 0;
		vale = null;
		player.setGameMode(GameType.CREATIVE);
		player.getAbilities().flying = true;
		player.onUpdateAbilities();
		level.setDayTime(6000);
		if (scene.equals("rimecrest")) {
			gate(level, player);
			Depths.look(player, level.getServer().getLevel(Glacier.LEVEL), Vec3.atCenterOf(at(0, 3, -86)), Vec3.atCenterOf(at(0, 6, -105)));
		} else {
			Depths.look(player, level, middle.add(0, 3, 9), middle.add(0, 2, 0));
		}
	}

	/** A piece of ice wall and the key held against it. */
	private static void gate(ServerLevel level, ServerPlayer player) {
		BlockPos foot = BlockPos.containing(field).offset(0, 1, 0);
		for (int a = -2; a <= 2; a++) {
			for (int h = -1; h < 5; h++) {
				level.setBlockAndUpdate(foot.offset(a, h, 0), LostWorld.ANCIENT_ICE.defaultBlockState());
				for (int k = 1; k < 5; k++) {
					level.setBlockAndUpdate(foot.offset(a, h, k), h < 0 ? LostWorld.ANCIENT_ICE.defaultBlockState() : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
				}
			}
		}
		ItemStack key = new ItemStack(Glacier.KEY);
		player.setItemInHand(InteractionHand.MAIN_HAND, key);
		Object result = key.useOn(new net.minecraft.world.item.context.UseOnContext(level, player, InteractionHand.MAIN_HAND, key, new BlockHitResult(Vec3.atCenterOf(foot.above()), Direction.SOUTH, foot.above(), false)));
		say("key %s, gate there %s", result, level.getBlockState(foot).is(Glacier.GATE));
	}

	private static void go(ServerPlayer player, ServerLevel level, double a, double h, double c, double ta, double th, double tc) {
		Depths.look(player, level, Vec3.atBottomCenterOf(base).add(a, h, c), Vec3.atBottomCenterOf(base).add(ta, th, tc));
	}

	private static void use(ServerLevel level, ServerPlayer player, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		state.useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
	}

	static boolean tick(Minecraft client, MinecraftServer server, String scene, String name, int t) {
		ServerLevel world = server.overworld();
		ServerLevel temple = server.getLevel(Glacier.LEVEL);
		return switch (scene) {
			case "temple" -> temple(client, server, world, temple, name, t);
			case "rimecrest" -> fight(client, server, world, temple, name, t);
			default -> after(client, server, world, scene, name, t);
		};
	}

	private static void hover(Minecraft client) {
		client.player.getAbilities().flying = true;
		client.player.setDeltaMovement(Vec3.ZERO);
	}

	private static boolean temple(Minecraft client, MinecraftServer server, ServerLevel world, ServerLevel temple, String name, int t) {
		ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
		if (t < 560 || t > 640) {
			hover(client);
		}
		if (t == 20) {
			server.execute(() -> gate(world, player));
		} else if (t == 60) {
			Depths.photo(client, name + "_gate");
		} else if (t == 70) {
			server.execute(() -> player.teleportTo(world, field.x, field.y + 1.2, field.z, 180, 0));
		} else if (t == 200) {
			server.execute(() -> say("after the gate: %s at %s, base %s", player.level().dimension().location(), player.blockPosition(), base));
			Depths.photo(client, name + "_arrive");
		}
		double[][] views = {{0, 3, -3, 0, 3, 7}, {0, 4.5, -10, 0, 3, -36}, {0, 6, -39, 0, 0, -52}, {0, 4, -65, 0, 1.5, -80}, {0, 5, -86, 0, 6, -105}, {15, 13, -96, 0, 5, -106}, {0, 3, -129, 0, 2, -132}};
		String[] names = {"back", "breath", "steps", "fires", "arena", "arena2", "heart"};
		for (int i = 0; i < views.length; i++) {
			double[] v = views[i];
			if (t == 210 + i * 45) {
				server.execute(() -> go(player, temple, v[0], v[1], v[2], v[3], v[4], v[5]));
			} else if (t == 250 + i * 45) {
				Depths.photo(client, name + "_" + names[i]);
			}
		}
		if (t == 540) {
			server.execute(() -> {
				// Every tile once: only the right ones hold.
				int open = 0;
				int held = 0;
				for (int row = 0; row < 9; row++) {
					for (int side = 0; side < 4; side++) {
						BlockPos pos = at(-4 + side * 2, 0, -42 - row * 2);
						temple.getBlockState(pos).getBlock().stepOn(temple, pos, temple.getBlockState(pos), player);
						if (temple.getBlockState(pos).getValue(SignTileBlock.OPEN)) {
							open++;
						} else {
							held++;
						}
					}
				}
				say("tiles open %d, held %d", open, held);
				List<BlockPos> bowls = new ArrayList<>(List.of(at(0, 0, 0), at(0, 0, 0), at(0, 0, 0), at(0, 0, 0)));
				for (int[] p : new int[][] {{-4, -68}, {4, -68}, {4, -75}, {-4, -75}}) {
					bowls.set(temple.getBlockState(at(p[0], 2, p[1])).getValue(GlacierBrazierBlock.TURN), at(p[0], 2, p[1]));
				}
				use(temple, player, bowls.get(0));
				use(temple, player, bowls.get(2));
				say("wrong order: first still lit %s", temple.getBlockState(bowls.get(0)).getValue(GlacierBrazierBlock.LIT));
				bowls.forEach(one -> use(temple, player, one));
				say("right order: seal there %s", temple.getBlockState(at(0, 2, -81)).is(Glacier.SEAL));
				go(player, temple, 0, 2, -70, 0, 1.5, -71);
				use(temple, player, at(0, 1, -71));
			});
		} else if (t == 555) {
			Depths.photo(client, name + "_tablet");
			client.setScreen(null);
		} else if (t == 558) {
			server.execute(() -> {
				player.setGameMode(GameType.SURVIVAL);
				player.getAbilities().flying = false;
				player.onUpdateAbilities();
				go(player, temple, 0, 2.7, -26, 0, 3, -36);
			});
		} else if (t > 560 && t < 800 && t % 20 == 0) {
			if (t % 40 == 0) {
				Depths.photo(client, name + "_wind" + t);
			}
			server.execute(() -> say("wind t%d z %.1f y %.1f frozen %d health %.1f", temple.getGameTime() % 144, player.getZ() - base.getZ(), player.getY() - 64, player.getTicksFrozen(), player.getHealth()));
		}
		return t > 805;
	}

	private static boolean fight(Minecraft client, MinecraftServer server, ServerLevel world, ServerLevel temple, String name, int t) {
		ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
		if (t == 30) {
			hover(client);
			Depths.photo(client, name + "_asleep");
			server.execute(() -> {
				player.setGameMode(GameType.SURVIVAL);
				player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 9999, 3));
				player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 9999, 3));
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(LostWorld.ABYSS_CLEAVER));
				go(player, temple, 6, 2.7, -92, 0, 6, -105);
			});
		}
		if (t > 60 && t % 5 == 0 && over == 0) {
			server.execute(() -> {
				List<Rimecrest> all = temple.getEntitiesOfClass(Rimecrest.class, new AABB(at(0, 5, -105)).inflate(40), one -> one.isAlive());
				if (all.isEmpty()) {
					over = t;
					say("fight over at %d, heart sealed %s", t, temple.getBlockState(at(0, 2, -128)).is(Glacier.SEAL));
					return;
				}
				Rimecrest boss = all.getFirst();
				if (boss.armored() && t % 100 == 0) {
					// Lead it to the next brazier.
					int k = t / 100 % 4;
					go(player, temple, (k % 2 == 0 ? -13 : 13), 2.7, -105 + (k < 2 ? -13 : 13), 0, 5, -105);
				} else if (!boss.armored() && t % 10 == 0) {
					boss.hurt(temple.damageSources().playerAttack(player), 11);
				}
				if (boss.armored()) {
					for (int k = 0; k < 4; k++) {
						BlockPos bowl = at(k % 2 == 0 ? -10 : 10, 1, -105 + (k < 2 ? -10 : 10));
						if (bowl.distToCenterSqr(boss.position()) < 49 && !temple.getBlockState(bowl).getValue(GlacierBrazierBlock.LIT) && boss.tickCount % 40 < 5) {
							use(temple, player, bowl);
						}
					}
				}
				player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, boss.position().add(0, 6, 0));
				if (t % 100 == 0) {
					say("t%d health %.0f armour %s action %s at %.0f %.0f %.0f, player %.0f", t, boss.getHealth(), boss.armored(), boss.action(), boss.getX() - base.getX(), boss.getY() - 64, boss.getZ() - base.getZ(), player.getHealth());
				}
			});
		}
		if (t > 60 && t < 1000 && t % 60 == 0 && over == 0) {
			Depths.photo(client, name + "_" + t);
		}
		if (over > 0) {
			if (t == over + 40) {
				server.execute(() -> go(player, temple, 0, 2.7, -129, 0, 2, -132));
			} else if (t == over + 80) {
				Depths.photo(client, name + "_heart");
				server.execute(() -> use(temple, player, at(0, 2, -132)));
			} else if (t == over + 100) {
				say("screen %s", client.screen instanceof FateScreen);
				Depths.photo(client, name + "_choice");
			} else if (t == over + 110) {
				client.setScreen(null);
				server.execute(() -> {
					Fate.choose(player, new FateNote(at(0, 2, -132), true));
					say("chosen, ember in the bag %s", player.getInventory().contains(new ItemStack(Glacier.LIVING_EMBER)));
				});
			} else if (t == over + 140) {
				Depths.photo(client, name + "_burning");
			}
			return t > over + 150;
		}
		return t > 4000;
	}

	private static boolean after(Minecraft client, MinecraftServer server, ServerLevel world, String scene, String name, int t) {
		ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
		hover(client);
		if (t == 20) {
			server.execute(() -> {
				vale = Fate.force(world, field.x, field.z, scene.equals("thaw"));
				say("vale %s", vale);
				if (scene.equals("thaw")) {
					Depths.look(player, world, Vec3.atCenterOf(vale).add(-32, 24, 0), Vec3.atCenterOf(vale).add(0, 22, 0));
				} else {
					Cavern cavern = ((com.lostworld.world.CavernHost) world.getChunkSource().getGenerator().getBiomeSource()).lostworld$getLocator().near((int) field.x, (int) field.z, 0);
					Cavern.Column c = cavern.column(cavern.centerX + 90, cavern.centerZ + 40);
					vale = new BlockPos(cavern.centerX + 90, c.roof, cavern.centerZ + 40);
					Depths.look(player, world, Vec3.atCenterOf(vale).add(0, 26, 0), Vec3.atCenterOf(vale).add(40, 0, 0));
				}
			});
		}
		if (vale != null && scene.equals("thaw") && (t == 120 || t == 260 || t == 420)) {
			Depths.photo(client, name + "_" + t);
			server.execute(() -> say("tick %.1f ms", server.getAverageTickTimeNanos() / 1e6));
		}
		if (t == 430) {
			server.execute(() -> server.tickRateManager().requestGameToSprint(4000));
		}
		if (t > 430 && t % 100 == 0) {
			server.execute(() -> {
				java.util.Map<String, Integer> who = new java.util.TreeMap<>();
				world.getEntitiesOfClass(Dinosaur.class, new AABB(vale).inflate(110, 130, 110)).forEach(one -> who.merge(one.getType().toShortString(), 1, Integer::sum));
				java.util.Map<String, Integer> bad = new java.util.TreeMap<>();
				world.getEntitiesOfClass(Monster.class, new AABB(vale).inflate(60)).forEach(one -> bad.merge(one.getType().toShortString() + "@" + world.getBiome(one.blockPosition()).unwrapKey().map(k -> k.location().getPath()).orElse("?") + (one.getY() > 40 ? "+" : "-"), 1, Integer::sum));
				say("%s day %d", bad, world.getDayTime());
				say("t%d biome %s who %s monsters %d", t, world.getBiome(vale.above(3)).unwrapKey().map(k -> k.location().getPath()).orElse("?"), who, world.getEntitiesOfClass(Monster.class, new AABB(vale).inflate(60)).size());
			});
		}
		double[][] views = {{-24, 6, 10, 10, 8, -4}, {0, 4, 0, 6, 60, 6}, {-30, 34, 6, 20, 20, 0}, {33, 0, 0, -20, 0, 6}, {-52, 10, -40, 0, -40, 0}};
		if (scene.equals("thaw")) {
			for (int i = 0; i < views.length; i++) {
				double[] v = views[i];
				int k = i;
				if (t == 1020 + i * 60) {
					server.execute(() -> {
						int edge = vale.getY() + 40;
						while (edge < 200 && !world.getBlockState(new BlockPos(vale.getX() + 32, edge, vale.getZ())).is(net.minecraft.tags.BlockTags.DIRT)) {
							edge++;
						}
						say("lowest terrace %d, vale %s", edge, vale);
						double lift = k == 3 ? edge - vale.getY() + 5 : k == 4 ? edge - vale.getY() + 45 : 0;
						Depths.look(player, world, Vec3.atCenterOf(vale).add(v[0], v[1] + lift, v[2]), Vec3.atCenterOf(vale).add(v[3], v[4] + lift, v[5]));
					});
				} else if (t == 1070 + i * 60) {
					Depths.photo(client, name + "_view" + i);
				}
			}
		} else if (t == 660) {
			server.execute(() -> world.getEntitiesOfClass(Dinosaur.class, new AABB(vale).inflate(110, 130, 110), one -> one.getType() == LostWorld.CRYOLOPHOSAURUS || one.getType() == LostWorld.LEAELLYNASAURA).stream().findFirst()
				.ifPresent(one -> Depths.look(player, world, one.position().add(6, 4, 6), one.position().add(0, 2, 0))));
		} else if (t == 720) {
			Depths.photo(client, name);
		}
		return t > (scene.equals("thaw") ? 1340 : 760);
	}
}
