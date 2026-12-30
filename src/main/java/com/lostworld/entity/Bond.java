package com.lostworld.entity;

import java.util.UUID;

import com.lostworld.LostWorld;
import com.lostworld.item.ArmorSets;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Containers;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * What ties an animal to a player: whose it is, whether it waits, how far it has grown, how much it trusts its owner and what it
 * wears. Trust comes from food, time spent together and fights won side by side, and opens up saddle, bags, barding and its skill.
 */
public final class Bond {
	public static final int GROWN = 24000;
	public static final int SADDLE = 1;
	public static final int BAGS = 2;
	public static final int ARMOR = 4;
	/** Trust asked for by each piece of gear, and for a skill at full strength. */
	public static final int SADDLE_TRUST = 30;
	public static final int BAGS_TRUST = 50;
	public static final int ARMOR_TRUST = 70;
	public static final int SKILL_TRUST = 80;
	private static final int MEALS = 3;

	private final Dinosaur self;
	private boolean stay;
	private int age = GROWN;
	private int trust;
	private int gear;
	/** Ticks until food earns trust again. */
	private int full;
	private int rest;
	private int ramming;
	private int meals;
	private SimpleContainer bags;
	private boolean told;
	/** Ticks left in which it looks for a mate after a meal, and until it can have young again. */
	private int courting;
	private int breeding;
	/** How it was raised: fights won, meals, walks at its owner's side, quiet time at home. */
	private final int[] raised = new int[4];
	private String father = "";
	private String mother = "";
	/** Victories over challengers at the gong, up to {@link Arena#BEST}. */
	private int rank;
	private boolean born;

	Bond(Dinosaur self) {
		this.self = self;
	}

	// ---- packed for the client: gear, stay, ready, trust, growth ------------------------------------------------

	private void tell() {
		self.setPet(gear | (stay ? 8 : 0) | (rest <= 0 ? 16 : 0) | trust << 8 | age * 100 / GROWN << 16);
	}

	public boolean wears(int piece) {
		return (self.pet() & piece) != 0;
	}

	public boolean stays() {
		return (self.pet() & 8) != 0;
	}

	public boolean ready() {
		return (self.pet() & 16) != 0;
	}

	public int trust() {
		return self.pet() >> 8 & 127;
	}

	/** 0 to 100. */
	public int growth() {
		return self.ownerId() == null ? 100 : self.pet() >> 16 & 127;
	}

	public LivingEntity owner() {
		UUID id = self.ownerId();
		return id == null ? null : self.level().getPlayerByUUID(id);
	}

	public boolean young() {
		return self.level().isClientSide ? growth() < 100 : age < GROWN;
	}

	/** Never harms its owner, other players or the owner's other animals. */
	boolean spares(LivingEntity other) {
		UUID id = self.ownerId();
		return id != null && (other instanceof Player || other instanceof Dinosaur dino && id.equals(dino.ownerId()));
	}

	void hatch(Player player, String father, String mother) {
		self.setOwner(player.getUUID());
		this.father = father;
		this.mother = mother;
		born = true;
		tellLine();
		age = 0;
		trust = 10;
		grow();
		tell();
		self.setHealth(self.getMaxHealth());
	}

	/** A wild one that has been won over. */
	void adopt(Player player, int start) {
		self.setOwner(player.getUUID());
		self.setPersistenceRequired();
		self.setTarget(null);
		trust = Math.max(trust, start);
		if (self.breeds() && self.genes().temper() == Genes.Temper.NONE) {
			self.setGenes((Genes.known(self.genes().pack()) ? self.genes() : Genes.wild(self.getRandom())).with(Genes.Temper.values()[1 + self.getRandom().nextInt(4)]));
		}
		tell();
		if (self.level() instanceof ServerLevel server) {
			server.sendParticles(ParticleTypes.HEART, self.getX(), self.getY() + self.getBbHeight(), self.getZ(), 12, 0.9, 0.5, 0.9, 0);
		}
	}

	private void grow() {
		double young = Math.max(0, 1 - (double) age / GROWN);
		set(Attributes.SCALE, "young", -0.68 * young);
		set(Attributes.MAX_HEALTH, "young", -0.4 * young);
		set(Attributes.ATTACK_DAMAGE, "young", -0.6 * young);
	}

	private void set(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> what, String name, double by) {
		AttributeInstance instance = self.getAttribute(what);
		if (instance != null) {
			if (by == 0) {
				instance.removeModifier(LostWorld.id(name));
			} else {
				instance.addOrReplacePermanentModifier(new AttributeModifier(LostWorld.id(name), by, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			}
		}
	}

	private void wear(int piece, boolean on) {
		gear = on ? gear | piece : gear & ~piece;
		AttributeInstance armor = self.getAttribute(Attributes.ARMOR);
		if (armor != null) {
			armor.removeModifier(LostWorld.id("barding"));
			if ((gear & ARMOR) != 0) {
				armor.addPermanentModifier(new AttributeModifier(LostWorld.id("barding"), 14, AttributeModifier.Operation.ADD_VALUE));
			}
		}
		tell();
	}

	/** An owner in the Rider set brings out the best in the animal under them. */
	double rider() {
		return self.getFirstPassenger() instanceof Player player && ArmorSets.RIDER.worn(player) ? 1.35 : 1;
	}

	private void trust(int by) {
		if (by > 0 && owner() instanceof Player player && ArmorSets.RIDER.worn(player)) {
			by *= 2;
		}
		int before = trust;
		trust = Math.clamp(trust + by, 0, 100);
		tell();
		if (owner() instanceof Player player) {
			for (int step : new int[] {SADDLE_TRUST, BAGS_TRUST, ARMOR_TRUST, SKILL_TRUST}) {
				if (before < step && trust >= step && Seat.of(self.getType()) != null) {
					player.displayClientMessage(Component.translatable("entity.lostworld.trust." + step, self.getDisplayName()), false);
					self.playSound(SoundEvents.PLAYER_LEVELUP, 0.6F, 1.3F);
				}
			}
		}
	}

	/** Hurt by its own owner. */
	void betrayed() {
		trust(-15);
	}

	void sharedKill() {
		trust(2);
		raised[0] += 4;
	}

	// ---- family ------------------------------------------------------------------------------------------------

	private void tellLine() {
		self.setLine(father + "\u001f" + mother + "\u001f" + rank + "\u001f" + (born ? 1 : 0));
	}

	public String father() {
		return part(0);
	}

	public String mother() {
		return part(1);
	}

	/** Out of an egg and into its owner's hands, not won over in the wild. */
	public boolean hatched() {
		return part(3).equals("1");
	}

	public int rank() {
		return self.level().isClientSide ? part(2).isEmpty() ? 0 : Integer.parseInt(part(2)) : rank;
	}

	private String part(int which) {
		String[] parts = self.line().split("\u001f", -1);
		return which < parts.length ? parts[which] : "";
	}

	/** A victory in the ring; only challengers of the gong count for the rank. */
	void won(boolean ranked) {
		if (ranked && rank < Arena.BEST) {
			rank++;
			tellLine();
		}
		trust(3);
		raised[0] += 2;
	}

	void wait(boolean on) {
		stay = on;
		tell();
	}

	/** Grown, trusting, fed a moment ago and rested since the last egg. */
	public boolean courts() {
		return self.ownerId() != null && courting > 0 && breeding <= 0 && age >= GROWN && trust >= ARMOR_TRUST && self.breeds() && self.bout == null && !self.isVehicle();
	}

	/** Two become three. Dinosaurs lay an egg, a mammoth has its calf at once. */
	public void pair(Dinosaur other, com.lostworld.block.NestEntity nest) {
		Bond his = other.bond();
		com.lostworld.item.Clutch clutch = new com.lostworld.item.Clutch(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(self.getType()),
			Genes.child(self.genes(), other.genes(), self.getRandom()).pack(), self.getDisplayName().getString(), other.getDisplayName().getString());
		courting = his.courting = 0;
		breeding = his.breeding = GROWN;
		if (self.getType() == LostWorld.MAMMOTH && owner() instanceof Player player && self.level() instanceof ServerLevel server) {
			Dinosaur.hatch(server, nest.getBlockPos().above(), player, clutch);
		} else {
			nest.lay(clutch, self.ownerId());
		}
		self.playSound(SoundEvents.SNIFFER_EGG_PLOP, 1, 0.8F);
	}

	/** Would take something from a trough. */
	public boolean hungry() {
		return self.ownerId() != null && !(self instanceof Pteranodon) && self.bout == null && (young() ? full <= 0 : self.getHealth() < self.getMaxHealth() || trust < 100 && full <= 0);
	}

	/** One meal, from the hand or from a trough. */
	public void feed() {
		age = Math.min(GROWN, age + (young() ? GROWN / 12 : 0));
		if (age >= GROWN) {
			courting = 1200;
		}
		ripen();
		grow();
		self.heal(10);
		raised[1]++;
		if (full <= 0) {
			trust(self.genes().temper() == Genes.Temper.GENTLE ? 9 : 6);
			full = 400;
		}
		tell();
		((ServerLevel) self.level()).sendParticles(ParticleTypes.HEART, self.getX(), self.getY() + self.getBbHeight(), self.getZ(), 5, 0.5, 0.3, 0.5, 0);
		self.playSound(SoundEvents.GENERIC_EAT, 1, 0.8F);
	}

	/** Childhood is over: what filled most of it stays with the animal for good. */
	private void ripen() {
		if (age < GROWN || !born || !self.breeds() || self.genes().temper() != Genes.Temper.NONE) {
			return;
		}
		int most = self.getRandom().nextInt(4);
		for (int i = 0; i < 4; i++) {
			most = raised[i] > raised[most] ? i : most;
		}
		Genes.Temper temper = Genes.Temper.values()[1 + most];
		self.setGenes(self.genes().with(temper));
		if (owner() instanceof Player player) {
			player.displayClientMessage(Component.translatable("entity.lostworld.grown", self.getDisplayName(), Component.translatable("gui.lostworld.line.temper." + temper.id())), false);
		}
	}

	void tick() {
		if (self.ownerId() == null) {
			return;
		}
		if (!told) {
			told = true;
			tell();
			tellLine();
		}
		courting = Math.max(0, courting - 1);
		breeding = Math.max(0, breeding - 1);
		if (age < GROWN && (++age % 200 == 0 || age == GROWN)) {
			ripen();
			grow();
			tell();
		}
		full = Math.max(0, full - 1);
		if (rest > 0 && --rest == 0) {
			tell();
		}
		if (ramming > 0) {
			ramming--;
			Skill.ram(self);
		}
		if (self.tickCount % 10 != 0 || !(owner() instanceof Player owner)) {
			return;
		}
		double close = owner.distanceToSqr(self);
		if (self.tickCount % 1200 == 0 && close < 32 * 32) {
			if (!stay) {
				trust(1);
			}
			raised[stay ? 3 : 2]++;
		}
		if (self.tickCount % 100 == 0 && self.genes().temper() == Genes.Temper.GENTLE && self.breeds()) {
			self.heal(1);
		}
		if (self instanceof Pteranodon) {
			return;
		}
		Skill skill = Skill.of(self.getType());
		if (skill != null && trust >= SKILL_TRUST && close < 32 * 32) {
			skill.passive(self, owner);
		}
		if (self.getTarget() == null && !stay && !self.isVehicle()) {
			// Stands by its owner: against whoever hurt them, and whoever they strike.
			LivingEntity foe = owner.tickCount - owner.getLastHurtByMobTimestamp() < 100 ? owner.getLastHurtByMob()
				: owner.tickCount - owner.getLastHurtMobTimestamp() < 100 ? owner.getLastHurtMob() : null;
			if (foe != null && foe.isAlive() && foe != self && foe.distanceToSqr(self) < 30 * 30 && self.canAttack(foe)) {
				self.setTarget(foe);
			}
		}
	}

	/** Stops waiting. */
	void rise() {
		if (stay) {
			stay = false;
			tell();
			self.settled();
		}
	}

	// ---- orders ------------------------------------------------------------------------------------------------

	void obey(ServerPlayer player, int order) {
		switch (order) {
			case PetOrder.STAY -> {
				stay = !stay;
				tell();
				self.getNavigation().stop();
				self.setTarget(null);
				self.settled();
				player.displayClientMessage(Component.translatable("entity.lostworld." + (stay ? "stays" : self instanceof Pteranodon ? "roams" : "follows"), self.getDisplayName()), true);
			}
			case PetOrder.BAGS -> {
				if ((gear & BAGS) != 0) {
					SimpleContainer store = bags();
					player.openMenu(new SimpleMenuProvider((id, inventory, who) -> store.getContainerSize() > 27 ? ChestMenu.sixRows(id, inventory, store) : ChestMenu.threeRows(id, inventory, store), self.getDisplayName()));
				}
			}
			case PetOrder.STRIP -> {
				self.ejectPassengers();
				unload(player);
			}
			case PetOrder.STRIKE -> {
				if (self.getFirstPassenger() == player && self.action() == Dinosaur.Action.NONE) {
					self.act(self.getRandom().nextInt(3) == 0 ? self.traits().second() : self.traits().strike());
				}
			}
			default -> {
			}
		}
	}

	private SimpleContainer bags() {
		if (bags == null) {
			bags = new SimpleContainer(self.getType() == LostWorld.IGUANODON || self.getType() == LostWorld.ARCHELON ? 54 : 27) {
				@Override
				public boolean stillValid(Player player) {
					return self.isAlive() && (gear & BAGS) != 0 && player.distanceToSqr(self) < 14 * 14;
				}
			};
		}
		return bags;
	}

	/** Puts something into the bags; returns what did not fit. */
	ItemStack stow(ItemStack stack) {
		return (gear & BAGS) == 0 ? stack : bags().addItem(stack);
	}

	/** Takes everything off. Without a player it falls to the ground. */
	void unload(Player player) {
		for (int piece : new int[] {SADDLE, BAGS, ARMOR}) {
			if ((gear & piece) != 0) {
				ItemStack stack = new ItemStack(item(piece));
				if (player == null || !player.getInventory().add(stack)) {
					Containers.dropItemStack(self.level(), self.getX(), self.getY() + 1, self.getZ(), stack);
				}
				if (piece == BAGS && bags != null) {
					Containers.dropContents(self.level(), self.blockPosition().above(), bags);
				}
				wear(piece, false);
			}
		}
	}

	private static Item item(int piece) {
		return piece == SADDLE ? LostWorld.BEAST_SADDLE : piece == BAGS ? LostWorld.PACK_BAGS : LostWorld.BARDING;
	}

	/** Lets the rider's jump key set off what this animal is good at. */
	void skill(float power) {
		Skill skill = Skill.of(self.getType());
		if (skill == null || rest > 0 || !(self.getFirstPassenger() instanceof Player player)) {
			return;
		}
		rest = skill.rest;
		if (skill == Skill.RAM) {
			ramming = 20;
		}
		skill.use(self, player, power * (trust >= SKILL_TRUST ? 1 : 0.6F));
		tell();
	}

	private InteractionResult done() {
		return InteractionResult.sidedSuccess(self.level().isClientSide);
	}

	InteractionResult interact(Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (self.ownerId() == null) {
			return self.snared() || self.calm() ? tempt(player, stack) : InteractionResult.PASS;
		}
		if (!self.ownerId().equals(player.getUUID())) {
			return InteractionResult.PASS;
		}
		boolean server = !self.level().isClientSide;
		if (self.eats(stack)) {
			if (server) {
				if (full > 0 && !young() && self.getHealth() >= self.getMaxHealth()) {
					player.displayClientMessage(Component.translatable("entity.lostworld.full", self.getDisplayName()), true);
					return done();
				}
				stack.consume(1, player);
				feed();
			}
			return done();
		}
		int piece = stack.is(LostWorld.BEAST_SADDLE) ? SADDLE : stack.is(LostWorld.PACK_BAGS) ? BAGS : stack.is(LostWorld.BARDING) ? ARMOR : 0;
		if (piece != 0 && !wears(piece)) {
			if (server) {
				int need = piece == SADDLE ? SADDLE_TRUST : piece == BAGS ? BAGS_TRUST : ARMOR_TRUST;
				if (Seat.of(self.getType()) == null || self instanceof Pteranodon) {
					player.displayClientMessage(Component.translatable("entity.lostworld.no_gear", self.getDisplayName()), true);
				} else if (young()) {
					player.displayClientMessage(Component.translatable("entity.lostworld.too_young", self.getDisplayName()), true);
				} else if (trust < need) {
					player.displayClientMessage(Component.translatable("entity.lostworld.no_trust", self.getDisplayName(), trust, need), true);
				} else {
					stack.consume(1, player);
					wear(piece, true);
					self.playSound(SoundEvents.HORSE_SADDLE, 1, 0.8F);
				}
			}
			return done();
		}
		if (player.isSecondaryUseActive() && hand == InteractionHand.MAIN_HAND) {
			if (!server) {
				Dinosaur.petScreen.accept(self);
			}
			return done();
		}
		if (hand == InteractionHand.MAIN_HAND && wears(SADDLE) && !young() && !self.isVehicle() && !(self instanceof Pteranodon)) {
			if (server) {
				self.getNavigation().stop();
				self.setTarget(null);
				self.act(Dinosaur.Action.NONE);
				player.setYRot(self.getYRot());
				player.startRiding(self);
			}
			return done();
		}
		return InteractionResult.PASS;
	}

	/** Caught in a trap or freshly thawed, a wild animal takes food from the hand; three meals win it over. */
	private InteractionResult tempt(Player player, ItemStack stack) {
		if (!self.eats(stack)) {
			return InteractionResult.PASS;
		}
		if (self.level() instanceof ServerLevel server) {
			stack.consume(1, player);
			meals++;
			self.playSound(SoundEvents.GENERIC_EAT, 1.2F, 0.7F);
			self.setTarget(null);
			if (meals >= MEALS) {
				self.free();
				adopt(player, 15);
				player.displayClientMessage(Component.translatable("entity.lostworld.won_over", self.getDisplayName()), true);
			} else {
				server.sendParticles(ParticleTypes.HAPPY_VILLAGER, self.getX(), self.getY() + self.getBbHeight(), self.getZ(), 8, 0.6, 0.4, 0.6, 0);
				player.displayClientMessage(Component.translatable("entity.lostworld.meals", self.getDisplayName(), meals, MEALS), true);
			}
		}
		return done();
	}

	void save(CompoundTag tag, HolderLookup.Provider registries) {
		if (self.ownerId() == null) {
			return;
		}
		tag.putUUID("Owner", self.ownerId());
		tag.putBoolean("Stay", stay);
		tag.putInt("BondAge", age);
		tag.putInt("Trust", trust);
		tag.putInt("Gear", gear);
		tag.putInt("Breeding", breeding);
		tag.putIntArray("Raised", raised);
		tag.putString("Father", father);
		tag.putString("Mother", mother);
		tag.putInt("Rank", rank);
		tag.putBoolean("Born", born);
		if (bags != null) {
			ContainerHelper.saveAllItems(tag, bags.getItems(), registries);
		}
	}

	void load(CompoundTag tag, HolderLookup.Provider registries) {
		if (!tag.hasUUID("Owner")) {
			return;
		}
		self.setOwner(tag.getUUID("Owner"));
		stay = tag.getBoolean("Stay");
		age = tag.getInt("BondAge");
		// Animals raised before trust existed have earned some.
		trust = tag.contains("Trust") ? tag.getInt("Trust") : 40;
		gear = tag.getInt("Gear");
		breeding = tag.getInt("Breeding");
		int[] past = tag.getIntArray("Raised");
		System.arraycopy(past, 0, raised, 0, Math.min(past.length, raised.length));
		father = tag.getString("Father");
		mother = tag.getString("Mother");
		rank = tag.getInt("Rank");
		born = tag.getBoolean("Born");
		if ((gear & BAGS) != 0) {
			NonNullList<ItemStack> items = NonNullList.withSize(bags().getContainerSize(), ItemStack.EMPTY);
			ContainerHelper.loadAllItems(tag, items, registries);
			for (int i = 0; i < items.size(); i++) {
				bags.setItem(i, items.get(i));
			}
		}
		tell();
	}
}
