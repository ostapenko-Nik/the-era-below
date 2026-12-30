package com.lostworld.shots;

import java.util.List;
import java.util.Set;

import com.lostworld.Homestead;
import com.lostworld.LostWorld;
import com.lostworld.block.NestEntity;
import com.lostworld.block.TroughEntity;
import com.lostworld.entity.Arena;
import com.lostworld.entity.Dinosaur;
import com.lostworld.entity.Genes;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Plays for breeding, the trough and the ring. */
final class Legacy {
	static final Set<String> PLAYS = Set.of("coats", "homestead", "ring");
	private static Vec3 middle;
	private static Dinosaur mother;
	private static Dinosaur father;
	private static volatile Dinosaur young;
	private static BlockPos nest;
	private static boolean fighting;
	private static int over;
	private static boolean met;

	private Legacy() {
	}

	private static void say(String text, Object... args) {
		System.out.println("SHOT PLAY " + String.format(java.util.Locale.ROOT, text, args));
	}

	private static Genes gene(int coat, Genes.Mutation mutation) {
		return new Genes(4, 4, 4, 0, coat, mutation, Genes.Temper.SWIFT, 2);
	}

	static void set(ServerLevel level, ServerPlayer player, String scene, Vec3 at) {
		middle = at;
		young = null;
		over = 0;
		fighting = false;
		switch (scene) {
			case "coats" -> {
				player.setGameMode(GameType.SPECTATOR);
				for (int i = 0; i < 12; i++) {
					Dinosaur one = Depths.tame(level, player, i % 2 == 0 ? "dakotaraptor" : "stegosaurus", at.add(-15 + (i % 6) * 6, 0, 10 - (i / 6) * 9), 200, 0, true, false);
					one.setGenes(i < 8 ? gene(i, Genes.Mutation.NONE) : gene(0, Genes.Mutation.values()[i - 7]));
				}
				Depths.look(player, level, at.add(0, 9, -13), at.add(0, 1, 4));
			}
			case "homestead" -> {
				player.setGameMode(GameType.CREATIVE);
				nest = BlockPos.containing(at.add(0, 0, 6));
				level.setBlockAndUpdate(nest, Homestead.NEST.defaultBlockState());
				level.setBlockAndUpdate(nest.offset(3, 0, 0), Homestead.TROUGH.defaultBlockState());
				level.setBlockAndUpdate(nest.offset(-3, 0, 0), Homestead.GONG.defaultBlockState());
				mother = Depths.tame(level, player, "dakotaraptor", at.add(-3, 0, 9), 200, 0, false, false);
				father = Depths.tame(level, player, "dakotaraptor", at.add(3, 0, 9), 160, 0, false, false);
				mother.setGenes(gene(1, Genes.Mutation.NONE));
				father.setGenes(gene(1, Genes.Mutation.LUMINOUS));
				Depths.look(player, level, at.add(0, 2.6, 0), at.add(0, 0.8, 7));
			}
			default -> {
				player.setGameMode(GameType.CREATIVE);
				nest = BlockPos.containing(at.add(0, 0, 6));
				level.setBlockAndUpdate(nest, Homestead.GONG.defaultBlockState());
				mother = Depths.tame(level, player, "triceratops", at.add(4, 0, 9), 200, 0, false, false);
				Depths.look(player, level, at.add(0, 6, -9), at.add(0, 0.8, 7));
			}
		}
	}

	static boolean tick(Minecraft client, MinecraftServer server, String scene, String name, int t) {
		ServerLevel level = server.overworld();
		if (scene.equals("coats")) {
			if (t == 60) {
				Depths.photo(client, name + "_day");
			}
			return t > 70;
		}
		ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
		if (scene.equals("ring")) {
			if (t == 40 || over == 1 && !fighting) {
				fighting = true;
				server.execute(() -> {
					mother.setHealth(mother.getMaxHealth());
					Arena.call(level, nest, player);
				});
			}
			if (t % 40 == 0) {
				server.execute(() -> {
					List<Dinosaur> all = level.getEntitiesOfClass(Dinosaur.class, new AABB(nest).inflate(40), one -> one != mother && one.getTags().contains(Homestead.CHALLENGER));
					say("ring t%d mine %.0f/%.0f rank %d against %s drops %s", t, mother.getHealth(), mother.getMaxHealth(), mother.bond().rank(),
						all.stream().map(one -> one.getDisplayName().getString() + " " + (int) one.getHealth() + "/" + (int) one.getMaxHealth()).toList(),
						level.getEntitiesOfClass(ItemEntity.class, new AABB(nest).inflate(3)).stream().map(one -> one.getItem().toString()).toList());
					if (met && mother.getTarget() == null) {
						over = 3;
						say("duel over: %s", level.getEntitiesOfClass(Dinosaur.class, new AABB(nest).inflate(40), one -> one.ownerId() != null).stream().map(one -> one.getType().toShortString() + " " + one.getHealth() + " rank " + one.bond().rank()).toList());
					}
					if (fighting && t > 200 && all.isEmpty() && mother.getTarget() == null) {
						fighting = false;
						over++;
					}
				});
			}
			if (t == 200 || t == 240) {
				Depths.photo(client, name + "_" + t);
			}
			if (over == 2 && t > 100 && !met) {
				met = true;
				// Two owners at one gong: the second is played by a stand-in.
				server.execute(() -> {
					ServerPlayer guest = net.fabricmc.fabric.api.entity.FakePlayer.get(level);
					guest.setPos(nest.getX(), nest.getY(), nest.getZ());
					Dinosaur other = Depths.tame(level, guest, "ankylosaurus", nest.getCenter().add(-5, 0, 3), 0, 0, false, false);
					mother.setHealth(mother.getMaxHealth());
					Arena.call(level, nest, player);
					Arena.call(level, nest, guest);
					say("duel target %s and %s", mother.getTarget(), other.getTarget());
					mother.hurt(level.damageSources().playerAttack(player), 30);
					say("a blow from outside: %.0f of %.0f", mother.getHealth(), mother.getMaxHealth());
				});
			}
			return over >= 3 || t > 4000;
		}
		if (t == 60) {
			Depths.photo(client, name + "_before");
			server.execute(() -> {
				mother.bond().feed();
				father.bond().feed();
			});
		}
		if (t == 240) {
			Depths.photo(client, name + "_egg");
			server.execute(() -> {
				NestEntity box = (NestEntity) level.getBlockEntity(nest);
				say("nest %s warm %s", box.clutch(), box.warm());
				box.hurry();
			});
		}
		if (t == 290) {
			server.execute(() -> {
				young = level.getEntitiesOfClass(Dinosaur.class, new AABB(nest).inflate(20), one -> one != mother && one != father).stream().findFirst().orElse(null);
				say("young %s genes %s hatched %s parents %s + %s", young, young == null ? null : young.genes(), young != null && young.bond().hatched(), young == null ? "" : young.bond().father(), young == null ? "" : young.bond().mother());
				TroughEntity trough = (TroughEntity) level.getBlockEntity(nest.offset(3, 0, 0));
				trough.setItem(0, new ItemStack(LostWorld.DINO_MEAT, 20));
			});
			Depths.photo(client, name + "_young");
		}
		if (t == 420) {
			server.execute(() -> say("trough %s", level.getBlockState(nest.offset(3, 0, 0)) + " " + ((TroughEntity) level.getBlockEntity(nest.offset(3, 0, 0))).getItem(0)));
			Depths.photo(client, name + "_trough");
			if (young != null && client.level.getEntity(young.getId()) instanceof Dinosaur one) {
				client.options.hideGui = false;
				Dinosaur.petScreen.accept(one);
			}
		}
		if (t == 430 && client.screen != null) {
			Depths.photo(client, name + "_screen");
			client.screen.children().stream().filter(one -> one instanceof Button).map(one -> (Button) one).reduce((a, b) -> b).ifPresent(Button::onPress);
		}
		if (t == 440) {
			Depths.photo(client, name + "_family");
			client.setScreen(null);
			// The end of childhood.
			server.execute(() -> {
				for (int i = 0; young != null && i < 14; i++) {
					young.bond().feed();
				}
				say("grown young %s temper %s health %.0f", young != null && !young.bond().young(), young == null ? null : young.genes().temper(), young == null ? 0 : young.getMaxHealth());
			});
		}
		return t > 460;
	}
}
