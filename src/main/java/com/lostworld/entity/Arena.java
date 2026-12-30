package com.lostworld.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.lostworld.Homestead;
import com.lostworld.LostWorld;
import com.lostworld.item.BredEggItem;
import com.lostworld.item.Clutch;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.phys.AABB;

/**
 * Fights around a gong. Nobody dies in them: whoever falls below a fifth of its health has lost. Two owners who strike the same
 * gong let their animals meet; a single one is sent a challenger that grows with every victory.
 */
public final class Arena {
	public static final int BEST = 10;
	private static final double RING = 22;
	private static final float BEATEN = 0.2F;
	private static final int LONGEST = 20 * 120;
	/** How long a gong waits for a second owner. */
	private static final int WAIT = 100;
	private static final List<Bout> BOUTS = new ArrayList<>();
	private static final List<EntityType<? extends Dinosaur>> SMALL = List.of(LostWorld.TROODON, LostWorld.GUANLONG, LostWorld.PACHYCEPHALOSAURUS, LostWorld.DILOPHOSAURUS, LostWorld.CRYOLOPHOSAURUS, LostWorld.KENTROSAURUS, LostWorld.DAKOTARAPTOR, com.lostworld.Eras.SMILODON, com.lostworld.Eras.CAVE_LION);
	private static final List<EntityType<? extends Dinosaur>> LARGE = List.of(LostWorld.BARYONYX, LostWorld.IGUANODON, LostWorld.STEGOSAURUS, LostWorld.TRICERATOPS, LostWorld.ANKYLOSAURUS, LostWorld.TYRANNOSAUR, LostWorld.MAMMOTH, com.lostworld.Eras.WOOLLY_RHINO, com.lostworld.Eras.GIANT_SLOTH);

	/** One fight. Without a second fighter it is still waiting for one. */
	static final class Bout {
		final ServerLevel level;
		final BlockPos gong;
		final Dinosaur first;
		final boolean firstStayed;
		Dinosaur second;
		boolean hired;
		int time;

		Bout(ServerLevel level, BlockPos gong, Dinosaur first) {
			this.level = level;
			this.gong = gong;
			this.first = first;
			this.firstStayed = first.bond().stays();
		}

		Dinosaur against(Dinosaur one) {
			return one == first ? second : first;
		}
	}

	private Arena() {
	}

	private static Dinosaur fighter(ServerLevel level, BlockPos gong, ServerPlayer player) {
		return level.getEntitiesOfClass(Dinosaur.class, new AABB(gong).inflate(14, 6, 14), one -> one.isAlive() && player.getUUID().equals(one.ownerId()) && one.walks() && !one.bond().young() && !one.isVehicle() && one.bout == null)
			.stream().min(Comparator.comparingDouble(one -> one.distanceToSqr(gong.getCenter()))).orElse(null);
	}

	public static void call(ServerLevel level, BlockPos gong, ServerPlayer player) {
		Bout here = BOUTS.stream().filter(one -> one.level == level && one.gong.equals(gong)).findFirst().orElse(null);
		if (here != null && here.second != null) {
			player.displayClientMessage(Component.translatable("gui.lostworld.arena.busy"), true);
			return;
		}
		if (here != null && player.getUUID().equals(here.first.ownerId())) {
			// Does not want to wait for anybody.
			here.time = WAIT;
			return;
		}
		Dinosaur dino = fighter(level, gong, player);
		if (dino == null) {
			player.displayClientMessage(Component.translatable("gui.lostworld.arena.nobody"), true);
			return;
		}
		if (dino.getHealth() < dino.getMaxHealth() * 0.6F) {
			player.displayClientMessage(Component.translatable("gui.lostworld.arena.hurt", dino.getDisplayName()), true);
			return;
		}
		if (here != null) {
			here.second = dino;
			begin(here);
			return;
		}
		Bout bout = new Bout(level, gong, dino);
		dino.bout = bout;
		BOUTS.add(bout);
		player.displayClientMessage(Component.translatable("gui.lostworld.arena.called", dino.getDisplayName()), true);
	}

	private static void begin(Bout bout) {
		bout.time = 0;
		for (Dinosaur one : new Dinosaur[] {bout.first, bout.second}) {
			one.bout = bout;
			one.bond().rise();
			one.setTarget(bout.against(one));
		}
		bout.first.act(Dinosaur.Action.ROAR);
		say(bout, Component.translatable("gui.lostworld.arena.begins", bout.first.getDisplayName(), bout.second.getDisplayName()));
	}

	/** Somebody steps out of the smoke, a match for the animal that waits. */
	private static boolean hire(Bout bout) {
		Dinosaur mine = bout.first;
		int rank = mine.bond().rank();
		List<EntityType<? extends Dinosaur>> kinds = mine.getBbWidth() > 2.3F ? LARGE : SMALL;
		Dinosaur other = kinds.get(mine.getRandom().nextInt(kinds.size())).create(bout.level);
		if (other == null) {
			return false;
		}
		double turn = mine.getRandom().nextDouble() * Math.PI * 2;
		other.setPos(bout.gong.getX() + 0.5 + Math.cos(turn) * 11, bout.gong.getY(), bout.gong.getZ() + 0.5 + Math.sin(turn) * 11);
		if (!other.relocate(0) || other.distanceToSqr(bout.gong.getCenter()) > RING * RING) {
			return false;
		}
		other.setGenes(Genes.gifted(mine.getRandom(), rank / 2));
		double match = 0.55 + 0.08 * rank;
		base(other, Attributes.MAX_HEALTH, mine.getMaxHealth() * match);
		base(other, Attributes.ATTACK_DAMAGE, mine.getAttributeValue(Attributes.ATTACK_DAMAGE) * match);
		other.setHealth(other.getMaxHealth());
		other.setCustomName(Component.translatable("gui.lostworld.arena.challenger", other.getType().getDescription(), rank + 1));
		other.addTag(Homestead.CHALLENGER);
		other.setPersistenceRequired();
		bout.level.addFreshEntity(other);
		bout.level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, other.getX(), other.getY() + 1, other.getZ(), 40, 1.5, 1, 1.5, 0.02);
		bout.second = other;
		bout.hired = true;
		return true;
	}

	private static void base(Dinosaur one, net.minecraft.core.Holder<Attribute> what, double wanted) {
		double now = one.getAttributeValue(what);
		one.getAttribute(what).setBaseValue(one.getAttributeBaseValue(what) * wanted / Math.max(0.1, now));
	}

	public static void tick() {
		for (int i = BOUTS.size() - 1; i >= 0; i--) {
			Bout bout = BOUTS.get(i);
			bout.time++;
			if (!bout.first.isAlive() || bout.first.isRemoved()) {
				end(bout, bout.second);
			} else if (bout.second == null) {
				if (bout.time > WAIT) {
					if (hire(bout)) {
						begin(bout);
					} else {
						say(bout, Component.translatable("gui.lostworld.arena.no_room"));
						end(bout, null);
					}
				}
			} else if (!bout.second.isAlive() || bout.second.isRemoved()) {
				end(bout, bout.first);
			} else if (share(bout.first) <= BEATEN + 0.005F || away(bout, bout.first)) {
				end(bout, bout.second);
			} else if (share(bout.second) <= BEATEN + 0.005F || away(bout, bout.second)) {
				end(bout, bout.first);
			} else if (bout.time > LONGEST) {
				end(bout, share(bout.first) >= share(bout.second) ? bout.first : bout.second);
			} else if (bout.time % 10 == 0) {
				bout.first.setTarget(bout.second);
				bout.second.setTarget(bout.first);
			}
		}
	}

	private static float share(Dinosaur one) {
		return one.getHealth() / one.getMaxHealth();
	}

	private static boolean away(Bout bout, Dinosaur one) {
		return one.distanceToSqr(bout.gong.getCenter()) > RING * RING * 2.5;
	}

	private static void end(Bout bout, Dinosaur winner) {
		BOUTS.remove(bout);
		for (Dinosaur one : new Dinosaur[] {bout.first, bout.second}) {
			if (one != null) {
				one.bout = null;
				if (bout.against(one) != null) {
					one.shakeHands(bout.against(one));
				}
				one.setTarget(null);
				one.setLastHurtByMob(null);
				one.getNavigation().stop();
			}
		}
		if (bout.hired) {
			bout.level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, bout.second.getX(), bout.second.getY() + 1, bout.second.getZ(), 40, 1.5, 1, 1.5, 0.02);
			bout.second.discard();
		} else if (bout.firstStayed && bout.first.isAlive()) {
			bout.first.bond().wait(true);
		}
		if (winner == null || bout.second == null) {
			return;
		}
		say(bout, Component.translatable("gui.lostworld.arena.won", winner.getDisplayName()));
		bout.level.playSound(null, bout.gong, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 1, 1);
		if (winner.isAlive() && !winner.isRemoved()) {
			winner.act(Dinosaur.Action.ROAR);
			if (winner.ownerId() != null) {
				int rank = winner.bond().rank();
				winner.bond().won(bout.hired);
				if (bout.hired) {
					reward(bout, winner, rank);
				}
			}
		}
	}

	private static void reward(Bout bout, Dinosaur winner, int rank) {
		String prize = rank < 3 ? "bronze" : rank < 6 ? "silver" : "gold";
		var table = bout.level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, LostWorld.id("arena/" + prize)));
		List<ItemStack> prizes = new ArrayList<>(table.getRandomItems(new LootParams.Builder(bout.level).create(LootContextParamSets.EMPTY)));
		if (rank == BEST - 1 || rank >= 6 && winner.getRandom().nextInt(6) == 0) {
			EntityType<? extends Dinosaur> kind = Dinosaur.anyKind(winner.getRandom());
			prizes.add(BredEggItem.of(new Clutch(BuiltInRegistries.ENTITY_TYPE.getKey(kind), Genes.gifted(winner.getRandom(), 4).pack(), "", "")));
		}
		for (ItemStack stack : prizes) {
			net.minecraft.world.level.block.Block.popResource(bout.level, bout.gong.above(), stack);
		}
		if (winner.bond().owner() instanceof ServerPlayer player) {
			player.giveExperiencePoints(15 + rank * 12);
			Homestead.award(player, "arena", "done");
			if (winner.bond().rank() >= BEST) {
				Homestead.award(player, "champion", "done");
			}
		}
	}

	private static void say(Bout bout, Component text) {
		for (ServerPlayer player : bout.level.players()) {
			if (player.distanceToSqr(bout.gong.getCenter()) < 48 * 48) {
				player.displayClientMessage(text, false);
			}
		}
	}

	public static void forget() {
		BOUTS.clear();
	}
}
