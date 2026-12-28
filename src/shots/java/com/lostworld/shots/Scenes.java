package com.lostworld.shots;

import java.util.List;
import java.util.Locale;

import com.lostworld.LostWorld;
import com.lostworld.entity.Ashfang;
import com.lostworld.entity.Dinosaur;
import com.lostworld.entity.Pteranodon;
import com.lostworld.entity.RisingChest;
import com.lostworld.entity.RopeAnchor;
import com.lostworld.item.AbyssCleaverItem;
import com.lostworld.world.Cavern;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;

/** Short plays with real key presses and clicks, to see the hooks, the flight and the hoard at work. */
final class Scenes {
	private static volatile Dinosaur actor;
	private static volatile Vec3 middle;

	private Scenes() {
	}

	static void set(ServerLevel level, ServerPlayer player, Cavern cavern, String scene) {
		player.setGameMode(GameType.CREATIVE);
		player.getAbilities().flying = false;
		player.onUpdateAbilities();
		player.getInventory().clearContent();
		player.getInventory().setItem(0, new ItemStack(scene.equals("rope") ? LostWorld.ROPE_HOOK : LostWorld.GRAPPLE));
		player.getInventory().setItem(1, new ItemStack(LostWorld.DINO_MEAT, 16));
		if (scene.equals("boss")) {
			Cavern.Point p = com.lostworld.world.Landmark.ARENA.in(cavern);
			middle = new Vec3(p.x(), Cavern.ARENA_FLOOR + 1, p.z());
			look(player, middle.add(0, 1, 17), middle);
			return;
		}
		// Open ground on the plains.
		double[] s = cavern.springs().get(1);
		int x = (int) s[0];
		int z = (int) s[1] + 26;
		int y = cavern.column(x, z).floor + 1;
		for (BlockPos pos : BlockPos.betweenClosed(x - 14, y, z - 14, x + 14, y + 26, z + 14)) {
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
		}
		for (BlockPos pos : BlockPos.betweenClosed(x - 14, y - 1, z - 14, x + 14, y - 1, z + 14)) {
			level.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
		}
		middle = new Vec3(x + 0.5, y, z + 0.5);
		// The sheets of light that every other place in the cavern has.
		for (int h = 3; h <= 21; h += 6) {
			for (BlockPos pos : BlockPos.betweenClosed(x - 14, y + h, z - 14, x + 14, y + h, z + 14)) {
				if ((pos.getX() + pos.getZ() & 3) == 0) {
					level.setBlock(pos, Blocks.LIGHT.defaultBlockState(), 2);
				}
			}
		}
		if (scene.equals("armor")) {
			java.util.Random random = new java.util.Random(7);
			for (BlockPos pos : BlockPos.betweenClosed(x - 14, y, z - 14, x + 14, y, z + 14)) {
				double r = random.nextDouble();
				if (Math.abs(pos.getX() - x) + Math.abs(pos.getZ() - z) > 3 && r < 0.4) {
					level.setBlock(pos, (r < 0.2 ? Blocks.FERN : r < 0.36 ? Blocks.SHORT_GRASS : LostWorld.DAWN_BLOOM).defaultBlockState(), 2);
				}
			}
		}
		if (scene.equals("rope")) {
			for (BlockPos pos : BlockPos.betweenClosed(x - 3, y + 24, z + 6, x + 3, y + 25, z + 12)) {
				level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
			}
			look(player, middle, middle.add(0, 22.4, 9));
		} else if (scene.equals("armor")) {
			look(player, middle, middle.add(0, 1, 9));
			player.getInventory().armor.set(3, new ItemStack(LostWorld.PATHFINDER_HELMET));
			player.getInventory().armor.set(2, new ItemStack(LostWorld.PATHFINDER_CHESTPLATE));
			player.getInventory().armor.set(1, new ItemStack(LostWorld.PATHFINDER_LEGGINGS));
			player.getInventory().armor.set(0, new ItemStack(LostWorld.PATHFINDER_BOOTS));
		} else if (scene.equals("ride")) {
			look(player, middle, middle.add(0, 0, 9));
		} else {
			look(player, middle.add(5, 0, 5), middle);
			level.setBlockAndUpdate(BlockPos.containing(middle).below(), Blocks.MAGMA_BLOCK.defaultBlockState());
			level.setBlockAndUpdate(BlockPos.containing(middle), LostWorld.DINO_EGG.defaultBlockState());
		}
	}

	static double[] field() {
		return new double[] {middle.x, middle.y, middle.z};
	}

	private static void look(ServerPlayer player, Vec3 at, Vec3 to) {
		Vec3 way = to.subtract(at.add(0, 1.62, 0));
		player.teleportTo(player.serverLevel(), at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90, (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
	}

	private static void say(String text, Object... args) {
		System.out.println("SHOT PLAY " + String.format(Locale.ROOT, text, args));
	}

	private static void photo(Minecraft client, String name) {
		Screenshot.grab(client.gameDirectory, name + ".png", client.getMainRenderTarget(), text -> { });
	}

	static boolean tick(Minecraft client, MinecraftServer server, String scene, String name, int t) {
		boolean end = switch (scene) {
			case "rope" -> rope(client, name, t);
			case "ride" -> ride(client, server, name, t);
			case "armor" -> armor(client, name, t);
			case "boss" -> boss(client, server, name, t);
			default -> egg(client, server, name, t);
		};
		if (end) {
			client.options.keyUp.setDown(false);
			client.options.keyJump.setDown(false);
			client.options.keyShift.setDown(false);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		}
		return end;
	}

	private static void click(Minecraft client) {
		client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
	}

	private static boolean rope(Minecraft client, String name, int t) {
		client.player.getInventory().selected = 0;
		if (t == 60) {
			click(client);
		}
		if (t == 70) {
			say("rope anchor %s", RopeAnchor.of(client.player));
			client.options.keyJump.setDown(true);
		}
		if (t == 100) {
			client.options.keyJump.setDown(false);
		}
		if (t > 100 && t < 240) {
			// Pushes along with the swing, as a player would.
			Vec3 v = client.player.getDeltaMovement();
			client.options.keyUp.setDown(v.z > 0);
			client.options.keyDown.setDown(v.z < 0);
		}
		if (t > 60 && t % 12 == 0) {
			Vec3 at = client.player.position().subtract(middle);
			say("rope t%d at %.1f %.1f %.1f speed %.2f", t, at.x, at.y, at.z, client.player.getDeltaMovement().length());
		}
		if (t == 150) {
			photo(client, name + "_a");
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		}
		if (t == 170) {
			photo(client, name + "_b");
		}
		if (t == 250) {
			client.options.keyDown.setDown(false);
			click(client);
		}
		if (t == 262) {
			say("rope after release %s, health %.0f", RopeAnchor.of(client.player), client.player.getHealth());
		}
		return t > 300;
	}

	private static int late;

	private static boolean ride(Minecraft client, MinecraftServer server, String name, int real) {
		if (real <= 60) {
			late = 0;
		}
		int t = real - late;
		if (t == 60) {
			server.execute(() -> {
				Pteranodon one = LostWorld.PTERANODON.create(server.overworld());
				one.moveTo(middle.x, middle.y + 14, middle.z + 26, 180, 0);
				server.overworld().addFreshEntity(one);
				actor = one;
			});
		}
		if (actor == null || t <= 63) {
			return false;
		}
		Pteranodon seen = client.level.getEntity(actor.getId()) instanceof Pteranodon p ? p : null;
		if (seen == null) {
			// The server may lag behind: wait for it.
			late++;
			return real > 900;
		}
		if (t < 80 && !seen.hooked()) {
			client.player.getInventory().selected = 0;
			client.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, seen.getBoundingBox().getCenter());
			if (t % 4 == 0) {
				click(client);
			}
		}
		if (t < 260 && t >= 80) {
			client.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, seen.getBoundingBox().getCenter());
		}
		if (t == 90) {
			photo(client, name + "_hook");
		}
		if (t == 170) {
			photo(client, name + "_caught");
		}
		if (t % 20 == 0) {
			say("ride t%d hooked %s distance %.1f height %.1f ground %s owner %s riding %s speed %.2f pitch %.0f", t, seen.hooked(), seen.distanceTo(client.player), seen.getY() - middle.y, seen.onGround(), actor.ownerId() != null, client.player.isPassenger(), seen.getDeltaMovement().length(), seen.getXRot());
		}
		if (t == 180 || t == 195 || t == 210) {
			client.player.getInventory().selected = 1;
			say("reach %s", client.player.canInteractWithEntity(seen, 0));
			say("feed %s", client.gameMode.interact(client.player, seen, InteractionHand.MAIN_HAND));
		}
		if (t == 230) {
			photo(client, name + "_tame");
			client.player.getInventory().selected = 5;
			say("mount %s", client.gameMode.interact(client.player, seen, InteractionHand.MAIN_HAND));
		}
		if (t == 262) {
			photo(client, name + "_seat");
			client.player.setXRot(-15);
			client.options.keyJump.setDown(true);
			client.options.keyUp.setDown(true);
		}
		if (t == 320) {
			client.options.keyJump.setDown(false);
			client.player.setXRot(4);
			photo(client, name + "_up");
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		}
		if (t > 320 && t < 380) {
			client.player.setYRot(client.player.getYRot() + 1.2F);
		}
		if (t == 360) {
			photo(client, name + "_third");
		}
		if (t == 420) {
			client.options.keyUp.setDown(false);
			client.options.keyShift.setDown(true);
		}
		if (t == 440) {
			client.options.keyShift.setDown(false);
			say("dismounted %s, slow falling %s", !client.player.isPassenger(), client.player.getActiveEffectsMap().keySet());
		}
		if (t > 440) {
			if (t == 442) {
				// Back to the open place, to see it walk and the armour from the front.
				server.execute(() -> {
					ServerPlayer one = server.getPlayerList().getPlayers().getFirst();
					one.teleportTo(middle.x, middle.y, middle.z - 6);
					actor.moveTo(middle.x, middle.y, middle.z + 6, 90, 0);
					((Pteranodon) actor).letGo();
				});
			}
			client.options.setCameraType(t < 500 ? CameraType.THIRD_PERSON_FRONT : t < 520 ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
			client.options.fov().set(t < 520 ? 50 : 60);
			if (t == 480 || t == 495 || t == 515) {
				photo(client, name + "_armor" + t);
			}
			client.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, seen.getBoundingBox().getCenter());
			if (t > 488 && t < 500) {
				client.player.setYRot(client.player.getYRot() + 40);
			}
			if (t % 20 == 0) {
				say("loose t%d height %.1f ground %s speed %.2f pitch %.0f action %s away %.0f", t, actor.getY() - middle.y, actor.onGround(), actor.getDeltaMovement().length(), actor.getXRot(), actor.action(), actor.distanceTo(client.player));
			}
			if (t % 100 == 0 || seen.onGround() && t > 520 && t % 13 == 0 && seen.walkAnimation.speed() > 0.2F && shots++ < 6) {
				photo(client, name + "_loose" + t);
			}
		}
		return t > 1250;
	}

	private static int shots;

	private static boolean armor(Minecraft client, String name, int real) {
		if (real <= 60) {
			late = 0;
		}
		if (real - late > 60 && real - late < 80 && (!client.player.onGround() || !client.level.hasChunkAt(client.player.blockPosition()))) {
			late++;
		}
		int t = real - late;
		client.options.setCameraType(t < 130 ? CameraType.THIRD_PERSON_FRONT : CameraType.THIRD_PERSON_BACK);
		client.options.fov().set(40);
		if (t == 95) {
			client.player.setYRot(client.player.getYRot() + 35);
		}
		client.options.keyUp.setDown(t > 150 && t < 175);
		if (t == 90 || t == 120 || t == 148 || t == 172) {
			photo(client, name + "_" + t);
		}
		if (t == 180) {
			client.options.fov().set(70);
			client.setScreen(new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(client.player, client.player.connection.enabledFeatures(), false));
		}
		if (t == 190) {
			client.setScreen(null);
		}
		return t > 195;
	}

	private static boolean boss(Minecraft client, MinecraftServer server, String name, int t) {
		if (t % 40 == 0 || t == 201) {
			server.execute(() -> {
				ServerLevel level = server.overworld();
				List<Ashfang> all = level.getEntitiesOfClass(Ashfang.class, new net.minecraft.world.phys.AABB(BlockPos.containing(middle)).inflate(120, 60, 120));
				for (Ashfang one : all) {
					say("boss t%d %.1f from the middle, health %.0f", t, one.position().subtract(middle).horizontalDistance(), one.getHealth());
				}
				if (t == 160 && !all.isEmpty()) {
					Ashfang one = all.getFirst();
					// Dragged to the edge: has to come back by itself.
					one.teleportTo(middle.x + 33, middle.y + 2, middle.z);
				}
				if (t == 400 && !all.isEmpty()) {
					all.getFirst().hurt(level.damageSources().playerAttack(server.getPlayerList().getPlayers().getFirst()), 5000);
				}
				if (t > 400) {
					for (RisingChest chest : level.getEntitiesOfClass(RisingChest.class, new net.minecraft.world.phys.AABB(BlockPos.containing(middle)).inflate(20))) {
						say("chest risen %.2f shake %.2f at %s", chest.risen(0), chest.shake(), chest.blockPosition().toShortString());
					}
				}
				if (t == 640) {
					for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(middle).offset(-9, -4, -9), BlockPos.containing(middle).offset(9, 5, 9))) {
						if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
							chest.unpackLootTable(null);
							StringBuilder text = new StringBuilder();
							for (int i = 0; i < chest.getContainerSize(); i++) {
								if (!chest.getItem(i).isEmpty()) {
									text.append(chest.getItem(i)).append(", ");
								}
							}
							say("hoard %s: %s", pos.toShortString(), text);
						}
					}
					ItemStack sword = new ItemStack(LostWorld.ABYSS_CLEAVER);
					for (int i = 1; i < 5; i++) {
						CraftingInput input = CraftingInput.of(2, 1, List.of(sword, new ItemStack(AbyssCleaverItem.price(i))));
						sword = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).map(r -> r.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
						say("forged %s level %d", sword.getHoverName().getString(), AbyssCleaverItem.level(sword));
					}
				}
			});
		}
		if (t == 100) {
			photo(client, name + "_alive");
		}
		if (t == 470) {
			photo(client, name + "_quake");
		}
		if (t == 508 || t == 540 || t == 650) {
			photo(client, name + "_" + t);
		}
		return t > 660;
	}

	private static boolean egg(Minecraft client, MinecraftServer server, String name, int t) {
		if (t == 80 || t == 100 || t == 120) {
			server.execute(() -> {
				BlockPos pos = BlockPos.containing(middle);
				server.overworld().getBlockState(pos).randomTick(server.overworld(), pos, server.overworld().random);
				say("egg %s", server.overworld().getBlockState(pos));
			});
		}
		if (t == 115) {
			photo(client, name + "_cracked");
		}
		if (t == 150) {
			photo(client, name + "_young");
		}
		if (t % 40 == 0 && t > 120) {
			server.execute(() -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				for (Dinosaur one : server.overworld().getEntitiesOfClass(Dinosaur.class, player.getBoundingBox().inflate(60), d -> d.ownerId() != null && !(d instanceof Pteranodon))) {
					var path = one.getNavigation().getPath();
					say("  tick %d ground %s action %s goals %s path %s stay %s", one.tickCount, one.onGround(), one.action(), one.goals(), path == null ? "none" : path.getNodeCount() + " " + path.canReach(), one.bond().stays());
					say("young %s scale %.2f health %.0f distance %.1f", one.getType().toShortString(), one.getScale(), one.getHealth(), one.distanceTo(player));
				}
				if (t == 160) {
					player.teleportTo(middle.x + 13, middle.y, middle.z + 13);
				}
			});
		}
		return t > 330;
	}
}
