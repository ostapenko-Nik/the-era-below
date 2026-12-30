package com.lostworld.entity;

import java.util.List;
import java.util.Map;
import java.util.Set;

import com.lostworld.Eras;
import com.lostworld.LostWorld;
import com.lostworld.entity.Dinosaur.Action;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * The law of the wild for one animal: whom it hunts, whom it challenges, when it stands its ground and when it runs. Strength is
 * weighed on both sides together with the herd, and every victory makes the winner bigger, so the strongest is plain to see.
 */
public final class Rivalry {
	/** Wins needed for each rank. */
	private static final int[] RANKS = {1, 3, 6, 10};
	private static final int LEADER = 3;
	private static final double SIGHT = 38;
	private static final double HERD = 18;
	/** A duel among equals ends here; nobody has to die. */
	private static final float YIELD = 0.45F;
	private static final float SPENT = 0.3F;
	private static final ResourceLocation GROWTH = LostWorld.id("growth");

	private static final Map<EntityType<?>, Set<EntityType<?>>> PREY = Map.ofEntries(
		Map.entry(LostWorld.TYRANNOSAUR, Set.of(LostWorld.PACHYCEPHALOSAURUS, LostWorld.TRICERATOPS, LostWorld.ANKYLOSAURUS, LostWorld.DILOPHOSAURUS, LostWorld.STEGOSAURUS, LostWorld.KENTROSAURUS, LostWorld.IGUANODON)),
		Map.entry(LostWorld.BARYONYX, Set.of(LostWorld.PACHYCEPHALOSAURUS, LostWorld.DILOPHOSAURUS, LostWorld.GUANLONG)),
		Map.entry(LostWorld.DILOPHOSAURUS, Set.of(LostWorld.PACHYCEPHALOSAURUS, LostWorld.TRICERATOPS, LostWorld.ANKYLOSAURUS, LostWorld.KENTROSAURUS)),
		Map.entry(LostWorld.DAKOTARAPTOR, Set.of(LostWorld.IGUANODON, LostWorld.PACHYCEPHALOSAURUS, LostWorld.KENTROSAURUS, LostWorld.TROODON)),
		Map.entry(LostWorld.GUANLONG, Set.of(LostWorld.TROODON, LostWorld.ARCHAEOPTERYX, LostWorld.PACHYCEPHALOSAURUS)),
		Map.entry(LostWorld.TROODON, Set.of(LostWorld.ARCHAEOPTERYX)),
		Map.entry(LostWorld.CRYOLOPHOSAURUS, Set.of(LostWorld.LEAELLYNASAURA, LostWorld.PACHYCEPHALOSAURUS, LostWorld.IGUANODON)),
		Map.entry(Eras.SMILODON, Set.of(Eras.WOOLLY_RHINO, Eras.GIANT_SLOTH)),
		Map.entry(Eras.CAVE_LION, Set.of(Eras.WOOLLY_RHINO, Eras.GIANT_SLOTH, LostWorld.MAMMOTH)),
		Map.entry(LostWorld.ASHFANG, Set.of(LostWorld.TYRANNOSAUR, LostWorld.BARYONYX, LostWorld.TRICERATOPS, LostWorld.ANKYLOSAURUS, LostWorld.PACHYCEPHALOSAURUS, LostWorld.DILOPHOSAURUS, LostWorld.DAKOTARAPTOR, LostWorld.IGUANODON, LostWorld.STEGOSAURUS)));
	/** These bring prey down together. */
	private static final Set<EntityType<?>> PACKS = Set.of(LostWorld.DILOPHOSAURUS, LostWorld.DAKOTARAPTOR, LostWorld.TROODON, LostWorld.GUANLONG, Eras.CAVE_LION);
	/** Other species driven off the land. Everything but the bosses also duels its own kind. */
	private static final Map<EntityType<?>, Set<EntityType<?>>> RIVALS = Map.ofEntries(
		Map.entry(LostWorld.TYRANNOSAUR, Set.of(LostWorld.BARYONYX)),
		Map.entry(LostWorld.BARYONYX, Set.of(LostWorld.TYRANNOSAUR)),
		Map.entry(LostWorld.TRICERATOPS, Set.of(LostWorld.TYRANNOSAUR, LostWorld.BARYONYX)),
		Map.entry(LostWorld.ANKYLOSAURUS, Set.of(LostWorld.DILOPHOSAURUS, LostWorld.BARYONYX)),
		Map.entry(LostWorld.BRACHIOSAURUS, Set.of(LostWorld.TYRANNOSAUR)),
		Map.entry(LostWorld.DIPLODOCUS, Set.of(LostWorld.TYRANNOSAUR)),
		Map.entry(LostWorld.STEGOSAURUS, Set.of(LostWorld.TYRANNOSAUR, LostWorld.DAKOTARAPTOR)),
		Map.entry(LostWorld.KENTROSAURUS, Set.of(LostWorld.DILOPHOSAURUS, LostWorld.DAKOTARAPTOR)),
		Map.entry(LostWorld.DAKOTARAPTOR, Set.of(LostWorld.DILOPHOSAURUS)),
		Map.entry(Eras.SMILODON, Set.of(Eras.CAVE_LION)),
		Map.entry(Eras.WOOLLY_RHINO, Set.of(Eras.SMILODON, Eras.CAVE_LION)));

	private final Dinosaur self;
	private int wins;
	/** Ticks until it looks for the next fight. */
	private int calm;
	private int chase;
	private int fleeing;
	private int cornered;
	private Dinosaur foe;
	/** The one it has just beaten, and until when it leaves it alone. */
	private Dinosaur beaten;
	private int mercy;
	private Vec3 meal;
	private int mealTime;

	Rivalry(Dinosaur self) {
		this.self = self;
		this.calm = 300 + self.getRandom().nextInt(900);
	}

	public int wins() {
		return wins;
	}

	public int rank() {
		int rank = 0;
		while (rank < RANKS.length && wins >= RANKS[rank]) {
			rank++;
		}
		return rank;
	}

	boolean fleeing() {
		return fleeing > 0 && foe != null && foe.isAlive();
	}

	/** True for whoever it runs from or has already defeated. */
	boolean settled(LivingEntity other) {
		return fleeing() && other == foe || mercy > 0 && other == beaten;
	}

	/** Eating, hunting or running. */
	boolean busy() {
		return meal != null || fleeing();
	}

	/** Put to flight by a roar. */
	void scare(Dinosaur by, int ticks) {
		if (!(self instanceof Boss)) {
			flee(by, ticks);
		}
	}

	/** Blood in the air: meat eaters that are free come for their share of the carcass, the small ones first in line behind the killer. */
	void smell() {
		for (Dinosaur other : self.level().getEntitiesOfClass(Dinosaur.class, self.getBoundingBox().inflate(48, 14, 48), one -> one != self && one.isAlive() && one.ownerId() == null && !(one instanceof Boss) && PREY.containsKey(one.getType()))) {
			Rivalry his = other.rivalry();
			if (other.getTarget() == null && his.meal == null && !his.fleeing() && health(other) < 1.01F && !other.frozen() && !other.snared() && self.getRandom().nextInt(3) > 0) {
				if (other.action() == Action.SLEEP) {
					other.act(Action.NONE);
				}
				his.meal = self.position();
				his.mealTime = -60 - self.getRandom().nextInt(60);
				his.calm = Math.max(his.calm, 400);
			}
		}
	}

	Dinosaur foe() {
		return foe;
	}

	/** Fresh legs outrun a hunter, tired ones do not. */
	double pace() {
		return fleeing > 180 ? 1.45 : 1.2;
	}

	/** Nowhere left to run: it turns around and fights to the end. */
	void corner() {
		Dinosaur last = foe;
		fleeing = 0;
		cornered = 300;
		if (last != null && last.isAlive()) {
			self.setTarget(last);
		}
	}

	private boolean active() {
		return self.bout == null && self.ownerId() == null && self.walks() && !(self instanceof Boss) || self.getType() == LostWorld.ASHFANG;
	}

	private static float health(Dinosaur one) {
		return one.getHealth() / one.getMaxHealth();
	}

	private static double power(Dinosaur one) {
		return Math.sqrt(one.getHealth() * one.getAttributeValue(Attributes.ATTACK_DAMAGE));
	}

	private List<Dinosaur> herd() {
		return self.level().getEntitiesOfClass(Dinosaur.class, self.getBoundingBox().inflate(HERD, 8, HERD),
			one -> one != self && one.getType() == self.getType() && one.isAlive() && !one.frozen() && !one.rivalry().fleeing());
	}

	/** Own strength plus a share of what the herd adds. */
	private double side(double share) {
		return power(self) + herd().stream().limit(4).mapToDouble(Rivalry::power).sum() * share;
	}

	private boolean duel(Dinosaur other) {
		return other.getType() == self.getType();
	}

	private boolean hunts(Dinosaur other) {
		return PREY.getOrDefault(self.getType(), Set.of()).contains(other.getType());
	}

	void tick() {
		if (!active() || self.frozen() || self.snared() || self.calm() || self.action() == Action.SLEEP) {
			return;
		}
		calm--;
		cornered--;
		mercy--;
		if (fleeing > 0 && (--fleeing == 0 || foe == null || !foe.isAlive() || foe.distanceToSqr(self) > 44 * 44)) {
			fleeing = 0;
			foe = null;
		}
		if ((self.tickCount + self.getId()) % 10 != 0) {
			return;
		}
		LivingEntity target = self.getTarget();
		if (meal != null) {
			feast();
		} else if (target instanceof Dinosaur other) {
			fight(other);
		} else if (target == null && calm <= 0 && fleeing <= 0 && self.action() == Action.NONE) {
			look();
		}
	}

	/** Looks around for prey or a rival worth the risk. */
	private void look() {
		calm = 80;
		// Wounds never close, so a scarred one still goes hunting; only the badly hurt keep their heads down.
		if (health(self) < 0.5F) {
			return;
		}
		Dinosaur best = null;
		double closest = 1e9;
		// The own herd is the same whoever stands opposite. Counted once, and only if there is somebody to weigh it against.
		double own = -1;
		for (Dinosaur other : self.level().getEntitiesOfClass(Dinosaur.class, self.getBoundingBox().inflate(SIGHT, 14, SIGHT), one -> one != self && one.isAlive() && !one.frozen() && !(one instanceof Boss) && !one.isVehicle())) {
			if (!self.canAttack(other)) {
				continue;
			}
			boolean prey = hunts(other);
			boolean rival = RIVALS.getOrDefault(self.getType(), Set.of()).contains(other.getType());
			// A challenge to one's own kind is rare, and only made to a healthy, idle equal.
			boolean equal = duel(other) && !(self instanceof Boss) && self.getRandom().nextInt(4) == 0 && other.getTarget() == null && health(other) > 0.7F && !other.rivalry().fleeing();
			if (!prey && !rival && !equal) {
				continue;
			}
			double distance = self.distanceTo(other) * (prey ? 0.6 : 1);
			if (distance >= closest) {
				continue;
			}
			own = own < 0 ? side(1) : own;
			// Hunters pick off one animal, so its herd counts for less than it would in open battle.
			if (!equal && own < other.rivalry().side(0.3) * (prey ? 0.7 : 0.9)) {
				continue;
			}
			if (self.getSensing().hasLineOfSight(other)) {
				closest = distance;
				best = other;
			}
		}
		if (best == null) {
			return;
		}
		chase = 0;
		self.setTarget(best);
		if (hunts(best)) {
			for (Dinosaur mate : herd()) {
				if (PACKS.contains(self.getType()) && mate.getTarget() == null) {
					mate.setTarget(best);
				}
			}
		} else {
			// Rivals announce themselves; prey is stalked in silence.
			self.getNavigation().stop();
			self.getLookControl().setLookAt(best);
			self.act(Action.ROAR);
			best.rivalry().menaced(self);
		}
	}

	private void fight(Dinosaur other) {
		double distance = self.distanceTo(other);
		boolean engaged = distance < self.getBbWidth() + other.getBbWidth() + 4;
		chase = engaged ? 0 : chase + 10;
		if (!other.isAlive()) {
			self.setTarget(null);
			return;
		}
		if (duel(other) && health(other) < YIELD) {
			other.rivalry().flee(self, 160);
			spare(other);
			triumph(null);
			return;
		}
		if (other.rivalry().fleeing() && other.rivalry().foe() == self && !hunts(other) && distance > 16) {
			// Driven off. That is all a defender or a rival wants.
			spare(other);
			triumph(null);
			return;
		}
		if (chase > (hunts(other) ? 460 : 260) || distance > 60) {
			self.setTarget(null);
			calm = 400 + self.getRandom().nextInt(400);
			return;
		}
		if (cornered <= 0 && !(self instanceof Boss) && health(self) < SPENT && health(other) > SPENT && other.getTarget() == self) {
			flee(other, 260);
			return;
		}
		if (distance < 15) {
			other.rivalry().menaced(self);
		}
	}

	private void spare(Dinosaur other) {
		beaten = other;
		mercy = 1200;
		self.setLastHurtByMob(null);
		self.setTarget(null);
	}

	/** Somebody comes at this animal: stand together or run together. */
	private void menaced(Dinosaur by) {
		if (!active() || self instanceof Boss || self.frozen() || cornered > 0 || fleeing()) {
			return;
		}
		boolean fighting = self.getTarget() == by;
		if (duel(by)) {
			if (self.getTarget() == null) {
				self.setTarget(by);
				self.act(Action.ROAR);
			}
			return;
		}
		if (self.getTarget() != null && !fighting) {
			return;
		}
		boolean weaker = side(1) < by.rivalry().side(1) * (fighting ? 0.45 : 0.8);
		List<Dinosaur> herd = herd();
		if (weaker) {
			flee(by, 340);
			herd.forEach(mate -> mate.rivalry().flee(by, 260));
		} else if (!fighting) {
			self.setTarget(by);
			for (Dinosaur mate : herd) {
				if (mate.getTarget() == null) {
					mate.setTarget(by);
				}
			}
		}
	}

	private void flee(Dinosaur from, int ticks) {
		if (cornered > 0) {
			return;
		}
		if (self.action() == Action.GRAZE || self.action() == Action.SLEEP || self.action() == Action.DRINK) {
			self.act(Action.NONE);
		}
		meal = null;
		self.setTarget(null);
		self.setLastHurtByMob(null);
		foe = from;
		fleeing = ticks;
		calm = Math.max(calm, 1200);
		self.getNavigation().stop();
	}

	/** Called when it has killed something. */
	void killed(LivingEntity victim) {
		if (active() && victim instanceof Dinosaur) {
			self.setTarget(null);
			triumph(PREY.containsKey(self.getType()) ? victim.position() : null);
		}
	}

	/** The winner roars over the loser, grows, and eats if there is something to eat. */
	private void triumph(Vec3 carcass) {
		wins++;
		grow();
		self.getNavigation().stop();
		self.act(Action.ROAR);
		boolean hunter = PREY.containsKey(self.getType());
		calm = hunter ? 1000 + self.getRandom().nextInt(1600) : 2400 + self.getRandom().nextInt(3600);
		if (carcass != null) {
			meal = carcass;
			mealTime = 0;
			for (Dinosaur mate : herd()) {
				if (mate.distanceToSqr(carcass) < 20 * 20 && !(mate.getTarget() instanceof Dinosaur live && live.isAlive())) {
					mate.setTarget(null);
					mate.rivalry().meal = carcass;
					mate.rivalry().mealTime = 0;
					mate.rivalry().calm = Math.max(mate.rivalry().calm, 1000);
				}
			}
		}
	}

	private void feast() {
		mealTime += 10;
		if (mealTime < 0) {
			return;
		}
		if (self.getTarget() != null || mealTime > 400) {
			meal = null;
			return;
		}
		if (self.action() == Action.ROAR) {
			return;
		}
		double reach = self.getBbWidth() * 0.5 + 3;
		if (self.action() != Action.GRAZE) {
			if (self.position().subtract(meal).horizontalDistanceSqr() > reach * reach) {
				self.getNavigation().moveTo(meal.x, meal.y, meal.z, 1);
				return;
			}
			self.getNavigation().stop();
			self.act(Action.GRAZE);
		}
		Vec3 way = meal.subtract(self.position());
		if (way.horizontalDistanceSqr() > 0.5) {
			float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
			self.setYRot(Mth.rotLerp(0.4F, self.getYRot(), yaw));
			self.yBodyRot = self.getYRot();
		}
		if (self.level() instanceof ServerLevel server) {
			server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(LostWorld.DINO_MEAT)), meal.x, meal.y + 0.8, meal.z, 9, 0.5, 0.3, 0.5, 0.08);
		}
		self.playSound(net.minecraft.sounds.SoundEvents.GENERIC_EAT, 1.2F, 0.6F);
		if (self.tickCount - self.actionStart >= Action.GRAZE.length - 12) {
			meal = null;
			if (self.getRandom().nextInt(3) > 0) {
				self.spawnAtLocation(Items.BONE);
			}
		}
	}

	// ---- growing on victories ----------------------------------------------------------------------------------

	private void grow() {
		int rank = rank();
		if (rank == 0 || self instanceof Boss) {
			return;
		}
		raise(Attributes.SCALE, 0.05 * rank);
		raise(Attributes.MAX_HEALTH, 0.12 * rank);
		raise(Attributes.ATTACK_DAMAGE, 0.08 * rank);
		if (rank >= LEADER && !self.hasCustomName()) {
			self.setCustomName(Component.translatable("entity.lostworld.leader", self.getType().getDescription()));
		}
	}

	private void raise(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> what, double by) {
		AttributeInstance instance = self.getAttribute(what);
		if (instance != null) {
			instance.addOrReplacePermanentModifier(new AttributeModifier(GROWTH, by, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
		}
	}

	void save(CompoundTag tag) {
		tag.putInt("Wins", wins);
	}

	void load(CompoundTag tag) {
		wins = tag.getInt("Wins");
	}
}
