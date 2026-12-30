package com.lostworld.shots;

import java.util.List;
import java.util.Set;

import com.lostworld.Expedition;
import com.lostworld.LostWorld;
import com.lostworld.block.CablePylonBlock;
import com.lostworld.entity.Bathyscaphe;
import com.lostworld.entity.CableCabin;
import com.lostworld.entity.Settler;
import com.lostworld.world.CableWays;
import com.lostworld.world.Cavern;
import com.lostworld.world.Landmark;
import com.lostworld.world.SeaShape;
import com.lostworld.world.Station;
import com.lostworld.world.StationOrder;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Plays for the polar station, the cable way and the bathyscaphe. */
final class Camping {
	static final Set<String> PLAYS = Set.of("station", "cable", "craft", "camps", "yards", "heads", "chart", "spill", "riddlea", "riddleb", "seams");
	private static Vec3 field;
	private static BlockPos base;
	private static BlockPos one;
	private static BlockPos two;
	private static int phase;
	private static int since;
	private static int needs;
	private static BlockPos board;

	private Camping() {
	}

	private static void say(String text, Object... args) {
		System.out.println("SHOT PLAY " + String.format(java.util.Locale.ROOT, text, args));
	}

	static void set(ServerLevel level, ServerPlayer player, Cavern cavern, String scene, Vec3 middle) {
		field = middle;
		phase = 0;
		since = 0;
		player.setGameMode(GameType.CREATIVE);
		player.getAbilities().flying = true;
		player.onUpdateAbilities();
		level.setDayTime(3000);
		if (scene.equals("station")) {
			Cavern.Point p = Landmark.STATION.in(cavern);
			Depths.look(player, level, new Vec3(p.x() + 2, 110, p.z()), new Vec3(p.x(), 80, p.z() - 6));
		} else if (Set.of("heads", "yards", "spill").contains(scene)) {
			Depths.look(player, level, middle.add(0, 3, 8), middle);
		} else if (scene.equals("cable")) {
			Cavern.Point p = Landmark.CHASM.in(cavern);
			Depths.look(player, level, new Vec3(p.x(), cavern.column((int) p.x(), (int) p.z()).floor + 60, p.z()), new Vec3(p.x() + 20, 0, p.z()));
		} else {
			ServerLevel sea = level.getServer().getLevel(LostWorld.SEA_LEVEL);
			SeaShape.Place nest = Depths.shape(sea).nest(0, 0);
			Depths.look(player, sea, new Vec3(nest.x() + 100, SeaShape.LEVEL + 2, nest.z()), new Vec3(nest.x(), SeaShape.LEVEL, nest.z()));
			base = BlockPos.containing(nest.x() + 100, SeaShape.LEVEL, nest.z());
		}
	}

	static boolean tick(Minecraft client, MinecraftServer server, String scene, String name, int t) {
		ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
		if (!client.player.isPassenger()) {
			client.player.getAbilities().flying = true;
			client.player.setDeltaMovement(Vec3.ZERO);
		}
		return switch (scene) {
			case "station" -> station(client, server, player, name, t);
			case "cable" -> cable(client, server, player, name, t);
			case "camps" -> camps(client, server, player, name, t);
			case "yards" -> yards(client, server, player, name, t);
			case "heads" -> heads(client, server, player, name, t);
			case "chart" -> chart(client, server, player, name, t);
			case "spill" -> spill(client, server, player, name, t);
			case "seams" -> seams(client, server, player, name, t);
			case "riddlea", "riddleb" -> riddle(server, player, scene.endsWith("b"), t);
			default -> craft(client, server, player, name, t);
		};
	}

	private static boolean station(Minecraft client, MinecraftServer server, ServerPlayer player, String name, int t) {
		ServerLevel level = server.overworld();
		if (t == 80) {
			server.execute(() -> {
				base = Station.force(level, player.getX(), player.getZ());
				int boards = 0;
				for (BlockPos pos : BlockPos.betweenClosed(base.offset(-8, 0, -8), base.offset(8, 4, 8))) {
					boards += level.getBlockState(pos).is(Expedition.BOARD) ? 1 : 0;
				}
				say("base %s ground %s boards %d", base, level.getBlockState(base), boards);
				view(player, level, 26, 16, 26, 0, 2, 0);
			});
		} else if (t == 110) {
			Depths.photo(client, name + "_before");
		} else if (needs > 0 && t == needs + 6) {
			Depths.photo(client, name + "_needs");
			server.execute(() -> {
				// Pay for the next stage the honest way.
				for (net.minecraft.nbt.Tag each : Station.note(level, base).getList("Needs", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
					var one = (net.minecraft.nbt.CompoundTag) each;
					var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(one.getString("Icon")));
					for (int left = one.getInt("Need") + 3; left > 0; left -= item.getDefaultMaxStackSize()) {
						player.getInventory().add(new net.minecraft.world.item.ItemStack(item, Math.min(left, item.getDefaultMaxStackSize())));
					}
				}
				Station.order(player, new StationOrder(board, -1, StationOrder.GIVE));
				say("after giving: building %s, left in the bag %s", Station.note(level, base).getBoolean("Building"), player.getInventory().items.stream().filter(s -> !s.isEmpty()).toList());
				player.getInventory().clearContent();
			});
		} else if (needs > 0 && t == needs + 12) {
			client.setScreen(null);
			server.execute(() -> view(player, level, 24, 18, -34, 0, 3, -12));
		} else if (t > 120 && phase < 4 && t % 40 == 0) {
			server.execute(() -> {
				List<Settler> all = level.getEntitiesOfClass(Settler.class, new AABB(base).inflate(60));
				if (all.size() > phase) {
					say("t%d stage %d done: %s", t, all.size(), all.stream().map(one -> one.role() + "@" + one.blockPosition().subtract(base).toShortString()).toList());
					phase = all.size();
					if (phase == 1) {
						needs = t;
						player.setGameMode(GameType.SURVIVAL);
						read(player, level);
						player.setGameMode(GameType.CREATIVE);
					} else if (phase < 4) {
						Station.force(level, base.getX(), base.getZ());
						view(player, level, phase == 1 ? 24 : phase == 2 ? -34 : 26, 18, phase == 1 ? -34 : phase == 2 ? -16 : 40, phase == 2 ? -12 : 0, 3, phase == 1 ? -12 : phase == 2 ? 0 : 14);
					} else {
						since = t;
					}
				}
			});
			if (t % 200 == 0) {
				Depths.photo(client, name + "_work" + t);
			}
		}
		if (since == 0) {
			return t > 4000;
		}
		int s = t - since;
		double[][] eyes = {{34, 26, 0, -4, 2, 0}, {-46, 24, 34, -8, 4, 4}, {4, 2.4, 3, -4, 1.6, -2}, {4, 2.4, -17, -5, 1.8, -21}, {5, 2.8, 23, -5, 1.6, 17}, {-23, 12.6, 3, -17, 11.4, -2}, {9, 2.6, -12, 6, 2, 20}};
		for (int i = 0; i < eyes.length; i++) {
			double[] v = eyes[i];
			if (s == 20 + i * 50) {
				server.execute(() -> view(player, level, v[0], v[1], v[2], v[3], v[4], v[5]));
			} else if (s == 62 + i * 50) {
				Depths.photo(client, name + "_view" + i);
			}
		}
		if (s == 400) {
			server.execute(() -> {
				Settler who = level.getEntitiesOfClass(Settler.class, new AABB(base).inflate(60), one -> one.role() == 1).getFirst();
				Vec3 at = who.position().add(who.getLookAngle().multiply(1, 0, 1).normalize().scale(2.4)).add(0, 1.6, 0);
				Depths.look(player, level, at, who.getEyePosition());
				who.lookAt(player, 90, 90);
				who.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND);
			});
		} else if (s == 430) {
			Depths.photo(client, name + "_talk");
			server.execute(() -> {
				Settler who = level.getEntitiesOfClass(Settler.class, new AABB(base).inflate(60), one -> one.role() == 3).getFirst();
				player.teleportTo(who.getX() + 1.5, who.getY(), who.getZ());
				player.getInventory().add(new net.minecraft.world.item.ItemStack(Expedition.MARK, 40));
				Station.order(player, new StationOrder(BlockPos.ZERO, who.getId(), StationOrder.TRADE));
			});
		} else if (s == 460) {
			Depths.photo(client, name + "_trade");
			server.execute(() -> {
				player.closeContainer();
				for (BlockPos pos : BlockPos.betweenClosed(base.offset(-8, 0, -8), base.offset(8, 4, 8))) {
					if (level.getBlockState(pos).is(Expedition.BOARD)) {
						player.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
						Station.read(player, pos.immutable());
						return;
					}
				}
				BlockPos put = base.above();
				level.setBlockAndUpdate(put, Expedition.BOARD.defaultBlockState());
				player.teleportTo(put.getX() + 1.5, put.getY(), put.getZ() + 0.5);
				Station.read(player, put);
			});
		} else if (s == 480) {
			server.execute(() -> {
				for (Settler who : level.getEntitiesOfClass(Settler.class, new AABB(base).inflate(60))) {
					var task = Station.note(level, base).getList("Tasks", net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(who.role());
					if (task.getInt("Kind") == 0) {
						player.getInventory().clearContent();
						var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(task.getString("What")));
						player.getInventory().add(new net.minecraft.world.item.ItemStack(item, task.getInt("Need") + 2));
						Vec3 old = player.position();
						player.teleportTo(who.getX() + 1, who.getY(), who.getZ());
						Station.order(player, new StationOrder(BlockPos.ZERO, who.getId(), StationOrder.CLAIM));
						say("errand of %d: bag %s renown %d", who.role(), player.getInventory().items.stream().filter(x -> !x.isEmpty()).toList(), Station.note(level, base).getInt("Renown"));
						player.teleportTo(old.x, old.y, old.z);
					}
				}
			});
		} else if (s == 478) {
			Depths.photo(client, name + "_board");
		} else if (s == 490) {
			client.setScreen(null);
			server.execute(() -> {
				level.setDayTime(14000);
				view(player, level, 4.4, 2.6, 0, 3, 1.4, -3);
			});
		} else if (s == 900) {
			Depths.photo(client, name + "_night");
			server.execute(() -> say("asleep %s", level.getEntitiesOfClass(Settler.class, new AABB(base).inflate(60)).stream().map(one -> one.role() + ":" + one.isSleeping() + "@" + one.blockPosition().subtract(base).toShortString()).toList()));
		}
		return s > 910;
	}

	private static void read(ServerPlayer player, ServerLevel level) {
		for (BlockPos pos : BlockPos.betweenClosed(base.offset(-8, 0, -8), base.offset(8, 4, 8))) {
			if (level.getBlockState(pos).is(Expedition.BOARD)) {
				player.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
				board = pos.immutable();
				Station.read(player, board);
				return;
			}
		}
	}

	private static void view(ServerPlayer player, ServerLevel level, double a, double h, double c, double ta, double th, double tc) {
		int q = Station.quarterOf(level, base);
		Depths.look(player, level, spin(q, a, h, c), spin(q, ta, th, tc));
	}

	private static Vec3 spin(int q, double a, double h, double c) {
		Vec3 b = Vec3.atBottomCenterOf(base);
		return switch (q) {
			case 0 -> b.add(a, h, c);
			case 1 -> b.add(-c, h, a);
			case 2 -> b.add(-a, h, -c);
			default -> b.add(c, h, -a);
		};
	}

	private static void pylon(ServerLevel level, BlockPos foot, Direction to) {
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				level.setBlockAndUpdate(foot.offset(x, -1, z), Blocks.SPRUCE_PLANKS.defaultBlockState());
			}
		}
		for (int i = 0; i < 3; i++) {
			level.setBlockAndUpdate(foot.above(i), Expedition.PYLON.defaultBlockState().setValue(CablePylonBlock.FACING, to).setValue(CablePylonBlock.PART, i));
		}
	}

	private static boolean cable(Minecraft client, MinecraftServer server, ServerPlayer player, String name, int t) {
		ServerLevel level = server.overworld();
		if (t == 60) {
			server.execute(() -> {
				BlockPos here = player.blockPosition();
				one = here.offset(-26, 0, 0);
				two = here.offset(30, 7, 6);
				pylon(level, one, Direction.EAST);
				pylon(level, two, Direction.WEST);
				BlockPos low = one.offset(3, -30, 0);
				var trouble = CableWays.join(level, one, two);
				say("join %s", trouble == null ? "ok" : trouble.getString());
				Depths.look(player, level, Vec3.atCenterOf(one).add(8, 7, 14), Vec3.atCenterOf(one).add(14, 1, 0));
			});
		} else if (t == 110) {
			Depths.photo(client, name + "_line");
			server.execute(() -> {
				CableCabin cabin = level.getEntitiesOfClass(CableCabin.class, new AABB(one).inflate(8)).getFirst();
				say("cabin at %s", cabin.position().subtract(Vec3.atBottomCenterOf(one)));
				player.startRiding(cabin);
				Depths.tame(level, player, "troodon", Vec3.atCenterOf(one), 0, 0, true, false);
			});
		} else if (t == 150) {
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		} else if (t == 200 || t == 240) {
			Depths.photo(client, name + "_ride" + t);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		} else if (t == 520) {
			server.execute(() -> {
				say("arrived: riding %s, off %s", player.isPassenger(), player.position().subtract(Vec3.atBottomCenterOf(two)));
				player.stopRiding();
				say("stands at %s on %s", player.position().subtract(Vec3.atBottomCenterOf(two)), level.getBlockState(player.blockPosition().below()));
				CableWays.call(player, one);
			});
		} else if (t == 860) {
			server.execute(() -> {
				say("called back: %d cabins near the first", level.getEntitiesOfClass(CableCabin.class, new AABB(one).inflate(4)).size());
				// A lift: the second one straight below the first.
				BlockPos top = two.above(12).offset(0, 0, 12);
				BlockPos foot = top.below(26);
				for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-4, 0, -2), top.offset(1, 4, 2))) {
					level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
				}
				pylon(level, top, Direction.WEST);
				pylon(level, foot, Direction.WEST);
				for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-3, -1, -1), top.offset(-1, 1, 1))) {
					level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
				}
				var trouble = CableWays.join(level, foot, top);
				say("lift %s", trouble == null ? "ok" : trouble.getString());
				level.getEntitiesOfClass(CableCabin.class, new AABB(foot).inflate(5)).stream().findFirst().ifPresent(player::startRiding);
				one = foot;
				two = top;
			});
		} else if (t == 945) {
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		} else if (t == 960) {
			Depths.photo(client, name + "_lift");
			client.options.setCameraType(CameraType.FIRST_PERSON);
		} else if (t == 1100) {
			server.execute(() -> {
				say("lift: %.1f above the foot", player.getY() - one.getY());
				level.destroyBlock(two.above(2), false);
			});
		} else if (t == 1140) {
			server.execute(() -> say("after breaking: riding %s, cabins %d, foot there %s", player.isPassenger(), level.getEntitiesOfClass(CableCabin.class, new AABB(two).inflate(6)).size(), level.getBlockState(two).is(Expedition.PYLON)));
		}
		return t > 1150;
	}

	private static final int[][] SEAMS = {{-960, 1880, 14}, {-720, 1240, -14}, {-720, 1240, -30}};

	/** Compares what stands in the world with what the cavern says now. */
	private static boolean seams(Minecraft client, MinecraftServer server, ServerPlayer player, String name, int t) {
		int n = t / 160;
		if (n >= SEAMS.length) {
			return true;
		}
		ServerLevel level = server.overworld();
		int[] at = SEAMS[n];
		if (t % 160 == 1) {
			server.execute(() -> Depths.look(player, level, new Vec3(at[0] + at[2], 0, at[1]), new Vec3(at[0], 0, at[1] + 4)));
		} else if (t % 160 == 120) {
			Depths.photo(client, name + n);
			server.execute(() -> {
				Cavern cavern = com.lostworld.world.Season.cavern(level, at[0], at[1]);
				StringBuilder row = new StringBuilder();
				for (int x = at[0] - 20; x < at[0] + 20; x++) {
					Cavern.Column c = cavern.column(x, at[1]);
					row.append(x == at[0] ? "| " : "").append(c.floor).append('/').append(c.ceil).append(level.getBlockState(new BlockPos(x, 30, at[1])).isAir() ? "o" : "#").append(' ');
				}
				say("seam %d: %s", n, row);
				int wrong = 0;
				StringBuilder where = new StringBuilder();
				for (int cx = (at[0] >> 4) - 6; cx <= (at[0] >> 4) + 6; cx++) {
					for (int cz = (at[1] >> 4) - 6; cz <= (at[1] >> 4) + 6; cz++) {
						int miss = 0;
						for (int i = 0; i < 256; i += 5) {
							int x = (cx << 4) + (i & 15);
							int z = (cz << 4) + (i >> 4);
							Cavern.Column c = cavern.column(x, z);
							for (int y = -40; y < 60; y += 9) {
								boolean open = c.open() && y > c.floor + 1 && y < c.ceil - 1;
								miss += open == level.getBlockState(new BlockPos(x, y, z)).is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD) ? 1 : 0;
							}
						}
						if (miss > 60) {
							where.append(cx).append(',').append(cz).append(':').append(miss).append(' ');
						}
					}
				}
				say("chunks unlike the plan: %s", where);
			});
		}
		return false;
	}

	/** Visits four cities; the second time, after the world was closed, it sets the levers by hand as the eyes say. */
	/** Castaways: one camp after another from above. */
	private static boolean camps(Minecraft client, MinecraftServer server, ServerPlayer player, String name, int t) {
		ServerLevel sea = server.getLevel(LostWorld.SEA_LEVEL);
		int n = (t - 1) / 130;
		int s = t % 130;
		if (s == 1) {
			server.execute(() -> {
				SeaShape shape = Depths.shape(sea);
				int seen = 0;
				for (int i = 0; i < 900; i++) {
					SeaShape.Place place = shape.camp(i % 30 - 15, i / 30 - 15);
					if (place != null && seen++ == n) {
						Vec3 at = new Vec3(place.x() + 0.5, sea.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, place.x(), place.z()), place.z() + 0.5);
						int floor = shape.column(place.x(), place.z()).floor + 1;
						Depths.look(player, sea, new Vec3(at.x + 9, floor + 9, at.z + 9), new Vec3(at.x, floor + 1, at.z));
						say("camp %d at %d %d %d", n, place.x(), floor, place.z());
						return;
					}
				}
			});
		} else if (s == 120) {
			Depths.photo(client, name + "_" + n);
		}
		return n > 9;
	}

	/** The same in the cavern, drawn onto a field in all styles. */
	private static boolean yards(Minecraft client, MinecraftServer server, ServerPlayer player, String name, int t) {
		int n = (t - 1) / 60;
		int s = t % 60;
		ServerLevel level = server.overworld();
		if (s == 1) {
			server.execute(() -> {
				BlockPos at = BlockPos.containing(field).offset(n % 4 * 22, 45, n / 4 * 22);
				com.lostworld.world.CampShow.show(level, at, n);
				Depths.look(player, level, Vec3.atCenterOf(at).add(9, 9, 9), Vec3.atCenterOf(at));
			});
		} else if (s == 50) {
			Depths.photo(client, name + "_" + n);
		}
		return n > 11;
	}

	private static boolean heads(Minecraft client, MinecraftServer server, ServerPlayer player, String name, int t) {
		ServerLevel level = server.overworld();
		BlockPos at = BlockPos.containing(field).offset(0, 30, 0);
		if (t == 5) {
			server.execute(() -> {
				for (BlockPos pos : BlockPos.betweenClosed(at.offset(-10, -1, -2), at.offset(10, 6, 9))) {
					level.setBlockAndUpdate(pos, pos.getY() < at.getY() ? Blocks.SPRUCE_PLANKS.defaultBlockState() : pos.getZ() == at.getZ() - 2 ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : Blocks.AIR.defaultBlockState());
				}
				int i = 0;
				for (var type : com.lostworld.entity.Traits.all()) {
					for (int k = 0; k < 2; k++) {
						BlockPos spot = k == 0 ? at.offset(i % 9 * 2 - 8, 1 + i / 9, -1) : at.offset(i % 9 * 2 - 8, 0, 1 + i / 9 * 2);
						if (k == 0) {
							spot = at.offset(i % 11 * 2 - 10, i / 11 * 2, -1);
						}
						level.setBlockAndUpdate(spot, LostWorld.TROPHY_BLOCK.defaultBlockState().setValue(com.lostworld.block.TrophyBlock.FACING, Direction.SOUTH).setValue(com.lostworld.block.TrophyBlock.STANDING, k == 1));
						var exhibit = (com.lostworld.block.Exhibit) level.getBlockEntity(spot);
						exhibit.species = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type);
						exhibit.changed();
					}
					if (i < 27) {
						player.getInventory().setItem(i < 9 ? i : i + 9, com.lostworld.item.SpeciesItem.of(LostWorld.TROPHY, type));
					}
					i++;
				}
				say("trophies %d", i);
				Depths.look(player, level, Vec3.atCenterOf(at).add(-3, 3, 9), Vec3.atCenterOf(at).add(-3, 1.5, -1));
			});
		} else if (t == 60 || t == 90 || t == 120 || t == 150) {
			Depths.photo(client, name + "_" + t);
		} else if (t == 70 || t == 100) {
			server.execute(() -> Depths.look(player, level, Vec3.atCenterOf(at).add(t == 70 ? -6 : 5, t == 70 ? 2 : 1.6, t == 70 ? 3 : 7.5), Vec3.atCenterOf(at).add(t == 70 ? -6 : 5, t == 70 ? 1.5 : 0, t == 70 ? -1 : 2)));
		} else if (t == 108) {
			server.execute(() -> {
				// A voice for every one of them, by redstone and by hand.
				BlockPos spot = at.offset(4, 0, 5);
				level.setBlockAndUpdate(spot.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
				var use = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(spot.west(2)), Direction.UP, spot.west(2), false);
				say("turned %s", level.getBlockState(spot.west(2)).useWithoutItem(level, player, use));
				say("turn %d powered %s", ((com.lostworld.block.Exhibit) level.getBlockEntity(spot.west(2))).turn, level.getBlockState(spot).getValue(com.lostworld.block.TrophyBlock.POWERED));
			});
		} else if (t == 130) {
			client.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(client.player));
		} else if (t == 152) {
			client.setScreen(null);
		}
		return t > 160;
	}

	private static boolean chart(Minecraft client, MinecraftServer server, ServerPlayer player, String name, int t) {
		if (t == 60) {
			server.execute(() -> {
				player.stopRiding();
				player.getInventory().selected = 0;
				player.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(LostWorld.SEA_CHART));
			});
			client.player.getInventory().selected = 0;
			client.player.setXRot(20);
			client.options.hideGui = false;
		} else if (t == 110) {
			Depths.photo(client, name);
			server.execute(() -> say("chart drawn: %s", player.getMainHandItem().has(net.minecraft.core.component.DataComponents.MAP_ID)));
		}
		if (t == 124) {
			client.options.hideGui = true;
		}
		return t > 125;
	}

	/** Water poured over the invisible lights of the cavern has to fall through them. */
	private static boolean spill(Minecraft client, MinecraftServer server, ServerPlayer player, String name, int t) {
		ServerLevel level = server.overworld();
		BlockPos at = BlockPos.containing(field).offset(0, 12, -4);
		if (t == 5) {
			server.execute(() -> {
				for (BlockPos pos : BlockPos.betweenClosed(at.offset(-6, -4, -6), at.offset(6, -4, 6))) {
					level.setBlockAndUpdate(pos, Blocks.LIGHT.defaultBlockState());
				}
				level.setBlockAndUpdate(at, Blocks.WATER.defaultBlockState());
				say("biome %s", level.getBiome(at).unwrapKey());
			});
		} else if (t == 160) {
			server.execute(() -> {
				int wet = 0;
				for (BlockPos pos : BlockPos.betweenClosed(at.offset(-6, -3, -6), at.offset(6, -3, 6))) {
					wet += level.getFluidState(pos).isEmpty() ? 0 : 1;
				}
				say("wet above the lights %d, below them %s", wet, level.getFluidState(at.below(5)).isEmpty() ? "dry" : "water");
			});
			Depths.photo(client, name);
		}
		return t > 175;
	}

	private static boolean riddle(MinecraftServer server, ServerPlayer player, boolean solve, int t) {
		ServerLevel sea = server.getLevel(LostWorld.SEA_LEVEL);
		int n = t / 200;
		if (n > 3) {
			return true;
		}
		int s = t % 200;
		SeaShape.Place city = Depths.shape(sea).city(n % 2 * 3000 - 1500, n / 2 * 3000 - 1500);
		BlockPos o = new BlockPos(city.x(), SeaShape.CITY_FLOOR, city.z());
		if (s == 1) {
			server.execute(() -> {
				player.setGameMode(GameType.SURVIVAL);
				player.setInvulnerable(true);
				player.teleportTo(sea, o.getX() + 0.5, o.getY() + 1, o.getZ() + 2.5, 180, 0);
			});
		} else if (s == 120 && solve) {
			server.execute(() -> {
				StringBuilder eyes = new StringBuilder();
				for (int i = 0; i < 5; i++) {
					var eye = sea.getBlockState(o.offset(-6 + 3 * i, 5, 8));
					boolean lit = eye.is(LostWorld.STONE_EYE) && eye.getValue(com.lostworld.block.StoneEyeBlock.LIT);
					eyes.append(lit ? 1 : 0);
					BlockPos at = o.offset(-6 + 3 * i, 2, 0);
					player.teleportTo(at.getX() + 0.5, o.getY() + 1, at.getZ() + 1.8);
					if (lit) {
						player.gameMode.useItemOn(player, sea, net.minecraft.world.item.ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
					}
				}
				var lock = sea.getBlockEntity(o.offset(0, 5, -6));
				say("city %d at %s eyes %s lock %s", n, o.toShortString(), eyes, lock == null ? "none" : lock.saveWithoutMetadata(sea.registryAccess()));
			});
		} else if (s == 120) {
			// One wrong and one right, to hear what the lock says.
			Minecraft.getInstance().options.hideGui = false;
			server.execute(() -> {
				BlockPos at = o.offset(-6, 2, 0);
				player.teleportTo(at.getX() + 0.5, o.getY() + 1, at.getZ() + 1.8);
				player.gameMode.useItemOn(player, sea, net.minecraft.world.item.ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
			});
		} else if (s == 140 && !solve) {
			Depths.photo(Minecraft.getInstance(), "hint_" + n);
		} else if (s == 180) {
			server.execute(() -> {
				StringBuilder levers = new StringBuilder();
				for (int i = 0; i < 5; i++) {
					levers.append(sea.getBlockState(o.offset(-6 + 3 * i, 2, 0)).toString().contains("powered=true") ? 1 : 0);
				}
				say("city %d gate %s levers %s", n, sea.getBlockState(o.offset(0, 2, -6)), levers);
			});
		}
		return false;
	}

	private static boolean craft(Minecraft client, MinecraftServer server, ServerPlayer player, String name, int t) {
		ServerLevel sea = server.getLevel(LostWorld.SEA_LEVEL);
		if (t == 40) {
			server.execute(() -> {
				player.setGameMode(GameType.SURVIVAL);
				player.setInvulnerable(false);
				Bathyscaphe craft = new Bathyscaphe(Expedition.BATHYSCAPHE, sea);
				craft.moveTo(base.getX(), base.getY() - 1.5, base.getZ(), 0, 0);
				sea.addFreshEntity(craft);
				player.startRiding(craft);
				client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			});
		} else if (t == 90) {
			Depths.photo(client, name + "_top");
		}
		if (t > 90 && t < 700) {
			client.options.keyUp.setDown(true);
			client.options.keySprint.setDown(true);
			client.player.setXRot(t < 200 ? 35 : t < 330 ? 5 : -4);
			client.player.setYRot(client.player.getYRot() + (t > 330 && t < 400 ? 1.5F : 0));
		}
		if (t == 320 || t == 520) {
			client.options.setCameraType(t == 320 ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_FRONT);
		}
		if (t == 300 || t == 360 || t == 500 || t == 540 || t == 690) {
			Depths.photo(client, name + "_" + t);
		}
		if (t % 10 == 0) {
			server.execute(() -> sea.getEntitiesOfClass(com.lostworld.entity.Dinosaur.class, player.getBoundingBox().inflate(80)).forEach(net.minecraft.world.entity.Entity::discard));
		}
		if (t % 100 == 0 && t > 40) {
			server.execute(() -> say("t%d y %.1f moved %.1f air %d health %.0f biome %s hull %d", t, player.getY(), Math.hypot(player.getX() - base.getX(), player.getZ() - base.getZ()), player.getAirSupply(), player.getHealth(),
				sea.getBiome(player.blockPosition()).unwrapKey().map(k -> k.location().getPath()).orElse("?"), player.getVehicle() instanceof Bathyscaphe c ? c.damage() : -1));
		}
		if (t == 700) {
			client.options.keyUp.setDown(false);
			client.options.keySprint.setDown(false);
			server.execute(() -> {
				player.hurt(sea.damageSources().mobAttack(player), 9);
				say("struck: health %.0f hull %d", player.getHealth(), player.getVehicle() instanceof Bathyscaphe c ? c.damage() : -1);
				int lights = 0;
				BlockPos here = player.blockPosition();
				player.stopRiding();
				for (Bathyscaphe c : sea.getEntitiesOfClass(Bathyscaphe.class, new AABB(here).inflate(10))) {
					c.hurt(sea.damageSources().playerAttack(player), 1);
				}
				for (BlockPos pos : BlockPos.betweenClosed(here.offset(-20, -20, -20), here.offset(20, 20, 20))) {
					lights += sea.getBlockState(pos).is(Blocks.LIGHT) ? 1 : 0;
				}
				say("lights left %d, items %d", lights, sea.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(here).inflate(10)).size());
			});
		}
		return t > 720;
	}
}
