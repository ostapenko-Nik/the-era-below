package com.lostworld.entity;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.lostworld.Eras;
import com.lostworld.LostWorld;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Common base: natives of the lost world stay loaded and ignore its hazards. Every move is an {@link Action} that both sides
 * time from the same start, so a bite hurts at the moment the jaws close on screen.
 */
public abstract class Dinosaur extends PathfinderMob implements PlayerRideableJumping {
	public enum Action {
		NONE(0, 0), BITE(16, 8), TAIL(26, 13), ROAR(54, 16), STOMP(30, 16), BUTT(18, 9), CHARGE(34, 12), SPIT(26, 14), GRAB(36, 12), GRAZE(110, 0),
		/** Lying down for the night; starts over until something wakes it. */
		SLEEP(1200, 0), DRINK(100, 0), STUN(110, 0);

		public final int length;
		/** Tick at which the move takes effect. */
		public final int hit;

		Action(int length, int hit) {
			this.length = length;
			this.hit = hit;
		}
	}

	private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(Dinosaur.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> FROZEN = SynchedEntityData.defineId(Dinosaur.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(Dinosaur.class, EntityDataSerializers.OPTIONAL_UUID);
	/** What the bond has to tell the client, packed by {@link Bond}. */
	private static final EntityDataAccessor<Integer> PET = SynchedEntityData.defineId(Dinosaur.class, EntityDataSerializers.INT);
	/** What it was born with, packed by {@link Genes}. */
	private static final EntityDataAccessor<Integer> GENES = SynchedEntityData.defineId(Dinosaur.class, EntityDataSerializers.INT);
	/** Names of its parents and its rank in the arena, for the pet screen. */
	private static final EntityDataAccessor<String> LINE = SynchedEntityData.defineId(Dinosaur.class, EntityDataSerializers.STRING);
	private static final EntityDataAccessor<Boolean> ALPHA = SynchedEntityData.defineId(Dinosaur.class, EntityDataSerializers.BOOLEAN);
	private static final java.util.Set<EntityType<?>> ALPHAS = java.util.Set.of(LostWorld.TYRANNOSAUR, LostWorld.BARYONYX, LostWorld.DILOPHOSAURUS, LostWorld.PACHYCEPHALOSAURUS, LostWorld.BRACHIOSAURUS, LostWorld.TRICERATOPS,
		LostWorld.ANKYLOSAURUS, LostWorld.GUANLONG, LostWorld.DAKOTARAPTOR, LostWorld.TROODON, LostWorld.DIPLODOCUS, LostWorld.STEGOSAURUS, LostWorld.KENTROSAURUS, LostWorld.IGUANODON, LostWorld.MAMMOTH, LostWorld.PLESIOSAUR, LostWorld.ARCHELON, LostWorld.DUNKLEOSTEUS, LostWorld.CRYOLOPHOSAURUS,
		Eras.SMILODON, Eras.CAVE_LION, Eras.WOOLLY_RHINO, Eras.GIANT_SLOTH, Eras.ARTHROPLEURA);
	/** Opens the screen about a tame animal; filled in by the client. */
	public static java.util.function.Consumer<Dinosaur> petScreen = dino -> { };
	/** Feels a heavy foot come down; filled in by the client. */
	public static java.util.function.BiConsumer<Dinosaur, Float> footfall = (dino, weight) -> { };
	/** Client side: how far the walk has come since the last footfall. */
	private float strode;
	/** Client and server each count from their own tick. */
	public int actionStart = -1000;
	private int moves;
	private Vec3 lastSpot = Vec3.ZERO;
	private int stuck;
	private int buried;
	private int still;
	/** How long it has been pushing against something without getting on. */
	private int snagged;
	/** Squeezes past trunks for this many more ticks. */
	private int squeeze;
	/** The boxes of a long body; null for all the rest. */
	final HullShapes.Shape shape = Hull.shape(this);
	/** The fight in the ring it is part of; null most of its life. */
	Arena.Bout bout;
	/** Its last opponent in the ring, and until when the two leave each other alone. */
	private Dinosaur met;
	private int truce;
	private final Rivalry rivalry = new Rivalry(this);
	private final Bond bond = new Bond(this);
	/** Killed by another dinosaur: the body stays for the winner. */
	private boolean carcass;
	/** Held by a trap for this many more ticks. */
	private int snare;
	/** Woken from the ice at a fire's side, it lets itself be fed instead of attacking. */
	private int calm;
	private Vec3 called;
	private int callTime;
	/** The eggs it looks after. */
	private BlockPos nest;
	private int warned;
	private boolean unleashed;
	/** Where a scent leads, and for how long. */
	Vec3 trail;
	int trailTime;
	/** Rider's side only: a dash under way. */
	private double[] dash;
	private int dashTime;

	protected Dinosaur(EntityType<? extends Dinosaur> type, Level level) {
		super(type, level);
		moveControl = new HeavyMoveControl(this);
		// Low branches cost a detour; only when there is no other way does it push through them.
		setPathfindingMalus(PathType.DANGER_OTHER, 7);
		setPathfindingMalus(PathType.DAMAGE_OTHER, 30);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ACTION, 0);
		builder.define(FROZEN, false);
		builder.define(OWNER, Optional.empty());
		builder.define(PET, 0);
		builder.define(ALPHA, false);
		builder.define(GENES, 0);
		builder.define(LINE, "");
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (ACTION.equals(key)) {
			actionStart = tickCount;
		}
	}

	// ---- frozen in the glacier ---------------------------------------------------------------------------------

	public boolean frozen() {
		return entityData.get(FROZEN);
	}

	public void setFrozen(boolean frozen) {
		entityData.set(FROZEN, frozen);
		setNoGravity(frozen || !walks());
	}

	/** Fire beside the block of ice eats it away, a few pieces a second. */
	private void melt(ServerLevel server) {
		int left = 3;
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(getBoundingBox().inflate(3, 1, 3).getMinPosition()), BlockPos.containing(getBoundingBox().inflate(3, 2, 3).getMaxPosition()))) {
			BlockState state = server.getBlockState(pos);
			if (left > 0 && state.is(LostWorld.CLEAR_ICE) && random.nextInt(3) == 0) {
				for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
					for (int far = 1; far <= 3; far++) {
						BlockState hot = server.getBlockState(pos.relative(side, far));
						if (hot.is(net.minecraft.tags.BlockTags.FIRE) || hot.is(net.minecraft.tags.BlockTags.CAMPFIRES) && hot.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT) || hot.is(net.minecraft.world.level.block.Blocks.LAVA)) {
							server.removeBlock(pos, false);
							server.sendParticles(net.minecraft.core.particles.ParticleTypes.DRIPPING_WATER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.4, 0.4, 0.4, 0);
							left--;
							break;
						}
					}
				}
			}
		}
	}

	/** Chip away most of the ice around a frozen animal and it wakes up. */
	private void thaw(ServerLevel server) {
		AABB box = getBoundingBox();
		int ice = 0;
		int all = 0;
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
			all++;
			ice += server.getBlockState(pos).isAir() ? 0 : 1;
		}
		if (ice > all * 0.7) {
			return;
		}
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX - 1, box.minY, box.minZ - 1), BlockPos.containing(box.maxX + 1, box.maxY + 1, box.maxZ + 1))) {
			if (server.getBlockState(pos).is(LostWorld.CLEAR_ICE)) {
				server.destroyBlock(pos, false);
			}
		}
		setFrozen(false);
		playSound(SoundEvents.GLASS_BREAK, 3F, 0.6F);
		// Thawed gently by a fire it wakes up dazed and hungry; hacked out of the ice it wakes up angry.
		boolean warmth = BlockPos.betweenClosedStream(box.inflate(5, 2, 5)).anyMatch(pos -> server.getBlockState(pos).is(net.minecraft.tags.BlockTags.FIRE) || server.getBlockState(pos).is(net.minecraft.tags.BlockTags.CAMPFIRES)
			|| server.getFluidState(pos).is(net.minecraft.tags.FluidTags.LAVA));
		if (warmth) {
			calm = 2400;
			server.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, getX(), getY() + getBbHeight() * 0.7, getZ(), 20, 1.5, 1, 1.5, 0);
		} else {
			act(Action.ROAR);
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide && !Genes.known(entityData.get(GENES)) && breeds()) {
			setGenes(Genes.wild(random));
		}
		if (!level().isClientSide && bout == null && tickCount > 20 && getTags().contains(com.lostworld.Homestead.CHALLENGER)) {
			discard();
			return;
		}
		if (level() instanceof ServerLevel server && frozen() && !(this instanceof Boss) && tickCount % 20 == 10) {
			melt(server);
			thaw(server);
		}
	}

	@Override
	public boolean isImmobile() {
		return super.isImmobile() || frozen() || snared() && !level().isClientSide || switch (action()) {
			case SLEEP, DRINK, STUN -> true;
			default -> false;
		};
	}

	@Override
	public void travel(Vec3 input) {
		if (!frozen() && !resting(input)) {
			super.travel(input);
		}
	}

	/** Whoever is held up by a ledge clambers a block higher than in stride. */
	@Override
	public float maxUpStep() {
		return super.maxUpStep() + (getNavigation() instanceof DinoNavigation way && way.blocked() ? 1 : 0);
	}

	/** Stands still on firm ground. Moving a large body means a look at hundreds of blocks, so one that goes nowhere only does it now and then. */
	private boolean resting(Vec3 input) {
		return !level().isClientSide && (tickCount + getId()) % 5 != 0 && onGround() && input.lengthSqr() < 1e-8 && getDeltaMovement().horizontalDistanceSqr() < 1e-6 && getDeltaMovement().y <= 0
			&& !isInWater() && !isInLava() && !isVehicle() && !isPassenger();
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.getEntity() != null && atPeace(source.getEntity())) {
			return false;
		}
		if (bout != null && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			// In the ring only the opponent counts, and nobody is killed.
			if (source.getEntity() != bout.against(this) || source.getEntity() == null) {
				return false;
			}
			amount = Math.min(amount, Math.max(0, getHealth() - getMaxHealth() * 0.15F));
		}
		if (frozen() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) || !super.hurt(source, amount)) {
			return false;
		}
		if (!level().isClientSide) {
			if (action() == Action.GRAZE || action() == Action.SLEEP || action() == Action.DRINK) {
				act(Action.NONE);
			}
			calm = 0;
			if (source.getEntity() instanceof Player player && player.getUUID().equals(ownerId())) {
				bond.betrayed();
			}
			if (getType() == LostWorld.KENTROSAURUS && ownerId() != null && bond.trust() >= Bond.SKILL_TRUST && source.getDirectEntity() instanceof LivingEntity attacker && !bond.spares(attacker)) {
				attacker.hurt(damageSources().thorns(this), 4);
			}
		}
		return true;
	}

	@Override
	public boolean isPushable() {
		return !frozen() && super.isPushable();
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putBoolean("Frozen", frozen());
		rivalry.save(tag);
		bond.save(tag, registryAccess());
		tag.putBoolean("Alpha", alpha());
		tag.putInt("Genes", entityData.get(GENES));
		if (nest != null) {
			tag.putLong("Nest", nest.asLong());
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		rivalry.load(tag);
		bond.load(tag, registryAccess());
		entityData.set(ALPHA, tag.getBoolean("Alpha"));
		entityData.set(GENES, tag.getInt("Genes"));
		nest = tag.contains("Nest") ? BlockPos.of(tag.getLong("Nest")) : null;
		if (tag.getBoolean("Frozen")) {
			setFrozen(true);
		}
	}

	// ---- tame ones ---------------------------------------------------------------------------------------------

	// ---- alphas ------------------------------------------------------------------------------------------------

	/** The game hides whatever has its box off the screen; necks, tails and arms reach far out of it. */
	@Override
	public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
		Hull hull = Hull.of(this);
		return hull != null ? hull.bounds().inflate(1) : getBoundingBox().inflate(getBbWidth() * 1.6, 1, getBbWidth() * 1.6);
	}

	/** Every animal of flesh that walks can have young. */
	public boolean breeds() {
		return walks() && !(this instanceof Boss) && !(this instanceof Harker) && !(this instanceof SeaBeast) && !(this instanceof Trilobite);
	}

	/** Client side: where the far end of a very long body still points, now and one tick ago. */
	public float wake;
	public float wakeBefore;

	/** Has living young instead of laying eggs. */
	public boolean bears() {
		return getType() == LostWorld.MAMMOTH || getType() == Eras.SMILODON || getType() == Eras.CAVE_LION || getType() == Eras.WOOLLY_RHINO || getType() == Eras.GIANT_SLOTH;
	}

	/** Sleeps by day and goes out at night. */
	public boolean nocturnal() {
		return getType() == LostWorld.TROODON || getType() == LostWorld.DAKOTARAPTOR || getType() == LostWorld.GUANLONG;
	}

	public Genes genes() {
		return Genes.of(entityData.get(GENES));
	}

	public void setGenes(Genes genes) {
		entityData.set(GENES, genes.pack());
		genes.apply(this);
	}

	/** The fight is over, and it stays over. */
	void shakeHands(Dinosaur other) {
		met = other;
		truce = tickCount + 2400;
	}

	private boolean atPeace(net.minecraft.world.entity.Entity other) {
		return bout == null && other == met && tickCount < truce;
	}

	public String line() {
		return entityData.get(LINE);
	}

	void setLine(String line) {
		entityData.set(LINE, line);
	}

	public boolean alpha() {
		return entityData.get(ALPHA);
	}

	/** One wild animal in fourteen is born to lead: larger, stronger, in other colours and with a move of its own. */
	public void rollAlpha() {
		if (ALPHAS.contains(getType()) && random.nextInt(14) == 0) {
			crown();
		}
	}

	public void crown() {
		entityData.set(ALPHA, true);
		raise(Attributes.SCALE, 0.25);
		raise(Attributes.MAX_HEALTH, 1);
		raise(Attributes.ATTACK_DAMAGE, 0.35);
		setHealth(getMaxHealth());
		xpReward *= 4;
	}

	private void raise(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> what, double by) {
		if (getAttribute(what) != null) {
			getAttribute(what).addOrReplacePermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(LostWorld.id("alpha"), by, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
		}
	}

	@Override
	protected net.minecraft.network.chat.Component getTypeName() {
		return alpha() ? net.minecraft.network.chat.Component.translatable("entity.lostworld.alpha", super.getTypeName()) : super.getTypeName();
	}

	/** The move only alphas have: hunters call the pack together, grazers send a wave through the ground. */
	private void unleash() {
		unleashed = false;
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		if (this instanceof Hunter) {
			for (Dinosaur mate : server.getEntitiesOfClass(Dinosaur.class, getBoundingBox().inflate(48, 16, 48), one -> one != this && one.getType() == getType() && one.ownerId() == null)) {
				mate.setTarget(getTarget());
			}
			for (Player player : server.getEntitiesOfClass(Player.class, getBoundingBox().inflate(18), this::canAttack)) {
				player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS, 120));
			}
			addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 160, 1));
			return;
		}
		sweep(getBbWidth() + 7, (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.8F, 1.3, 0.75);
		for (int r = 3; r < getBbWidth() + 8; r += 2) {
			for (int i = 0; i < r * 5; i++) {
				double a = i * Math.PI * 2 / (r * 5);
				BlockPos at = BlockPos.containing(getX() + Math.cos(a) * r, getY() - 0.5, getZ() + Math.sin(a) * r);
				BlockState ground = server.getBlockState(at);
				if (!ground.isAir()) {
					server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, ground), at.getX() + 0.5, at.getY() + 1.2, at.getZ() + 0.5, 3, 0.2, 0.3, 0.2, 0.1);
				}
			}
		}
		playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 0.5F);
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
		super.dropCustomDeathLoot(level, source, byPlayer);
		if (this instanceof Boss || alpha() && ownerId() == null) {
			spawnAtLocation(com.lostworld.item.SpeciesItem.of(LostWorld.TROPHY, getType()));
		}
	}

	@Override
	protected void dropEquipment() {
		super.dropEquipment();
		bond.unload(null);
	}

	// ---- traps, lures, nests -----------------------------------------------------------------------------------

	/** In the packed state of a wild animal: it would take food from the hand now. */
	private static final int HELD = 32;

	public boolean snared() {
		return level().isClientSide ? (pet() & HELD) != 0 : snare > 0;
	}

	public boolean calm() {
		return level().isClientSide ? (pet() & HELD) != 0 : calm > 0;
	}

	/** A trap closes around a leg. False for those it cannot hold. */
	public boolean snare(int ticks) {
		if (this instanceof Boss || !walks() || ownerId() != null || getBbWidth() > 4.7F || frozen()) {
			return false;
		}
		snare = ticks;
		getNavigation().stop();
		setTarget(null);
		if (action() == Action.SLEEP || action() == Action.GRAZE) {
			act(Action.NONE);
		}
		return true;
	}

	void free() {
		snare = 0;
	}

	/** Answers a lure and comes to look. */
	public void call(Vec3 to, int ticks) {
		called = to;
		callTime = ticks;
		if (action() == Action.SLEEP) {
			act(Action.NONE);
		}
	}

	Vec3 called() {
		return called;
	}

	public void setNest(BlockPos nest) {
		this.nest = nest;
	}

	public BlockPos nest() {
		return nest;
	}

	/** Somebody has touched the eggs. */
	public static void alarm(Level level, BlockPos eggs, Player thief) {
		for (Dinosaur parent : level.getEntitiesOfClass(Dinosaur.class, new AABB(eggs).inflate(36, 16, 36), one -> one.nest != null && one.nest.closerThan(eggs, 12) && one.ownerId() == null)) {
			if (parent.action() != Action.ROAR) {
				parent.act(Action.ROAR);
			}
			parent.setTarget(thief);
		}
	}

	/** A warning first; whoever comes closer after that has chosen a fight. */
	private void guardNest() {
		if (nest == null || ownerId() != null || getTarget() != null || (tickCount + getId()) % 20 != 0 || !nest.closerToCenterThan(position(), 32)) {
			return;
		}
		Player close = level().getNearestPlayer(nest.getX(), nest.getY(), nest.getZ(), 10, true);
		if (close == null || Stealth.charmed(close) || Stealth.seen(close) == 0) {
			warned = Math.max(0, warned - 1);
			return;
		}
		double distance = Math.sqrt(close.distanceToSqr(nest.getCenter()));
		if (warned == 0) {
			getNavigation().stop();
			getLookControl().setLookAt(close);
			act(Action.ROAR);
			warned = 8;
		} else if (distance < 4.5 && warned < 6) {
			setTarget(close);
		} else {
			warned = Math.max(1, warned - 1);
		}
	}

	/** Asleep until hurt, menaced, or somebody walks up without care. */
	private void slumber() {
		boolean noisy = false;
		if (tickCount % 5 == 0) {
			for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(16), one -> !one.isSpectator() && !one.getUUID().equals(ownerId()))) {
				double distance = player.distanceTo(this) - getBbWidth() / 2;
				noisy |= distance < 1.2 || distance < Stealth.noise(player) * 0.55;
			}
			if (random.nextInt(8) == 0 && level() instanceof ServerLevel server) {
				server.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, getX() + getLookAngle().x * getBbWidth(), getY() + 1, getZ() + getLookAngle().z * getBbWidth(), 1, 0.1, 0.1, 0.1, 0.01);
			}
		}
		if (noisy || getTarget() != null || rivalry.fleeing() || isVehicle() || isInWater() || level().isNight() == nocturnal() && random.nextInt(200) == 0) {
			act(Action.NONE);
		} else if (tickCount - actionStart >= Action.SLEEP.length - 2) {
			act(Action.SLEEP);
		}
	}

	// ---- under saddle ------------------------------------------------------------------------------------------

	private Player rider() {
		return ownerId() != null && getFirstPassenger() instanceof Player player && player.getUUID().equals(ownerId()) ? player : null;
	}

	@Override
	public LivingEntity getControllingPassenger() {
		return bond.wears(Bond.SADDLE) ? rider() : null;
	}

	@Override
	protected void updateControlFlags() {
		super.updateControlFlags();
		if (rider() != null) {
			for (net.minecraft.world.entity.ai.goal.Goal.Flag flag : net.minecraft.world.entity.ai.goal.Goal.Flag.values()) {
				goalSelector.setControlFlag(flag, false);
			}
		}
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(net.minecraft.world.entity.Entity rider, net.minecraft.world.entity.EntityDimensions size, float scale) {
		Seat seat = Seat.of(getType());
		return seat == null ? super.getPassengerAttachmentPoint(rider, size, scale) : new Vec3(0, (seat.up() + 0.22 * seat.size()) * getScale(), seat.ahead() * getScale()).yRot(-getYRot() * Mth.DEG_TO_RAD);
	}

	@Override
	public boolean canSprint() {
		return true;
	}

	@Override
	protected Vec3 getRiddenInput(Player player, Vec3 input) {
		if (isImmobile()) {
			return Vec3.ZERO;
		}
		float ahead = player.zza;
		return new Vec3(player.xxa * 0.35F, 0, ahead < 0 ? ahead * 0.3F : ahead);
	}

	@Override
	protected float getRiddenSpeed(Player player) {
		return (float) (getAttributeValue(Attributes.MOVEMENT_SPEED) * (player.isSprinting() ? 1.35 : 0.9) * bond.rider());
	}

	/** Speed of the dash under way, 0 without one. Counts down. */
	protected double dash() {
		return dashTime > 0 && dashTime-- > 0 ? dash[0] : 0;
	}

	/** Heavy bodies turn slowly; a dash carries them straight on. */
	@Override
	protected void tickRidden(Player player, Vec3 input) {
		super.tickRidden(player, input);
		float most = Mth.clamp(26 / getBbWidth(), 5, 14);
		float turn = Mth.clamp(Mth.wrapDegrees(player.getYRot() - getYRot()), -most, most);
		setRot(getYRot() + turn, player.getXRot() * 0.4F);
		yRotO = yBodyRot = yHeadRot = getYRot();
		if (!isControlledByLocalInstance()) {
			return;
		}
		double dashing = dash();
		if (dashing > 0) {
			Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
			setDeltaMovement(ahead.x * dashing, dash[1] > 0 ? dash[1] : getDeltaMovement().y, ahead.z * dashing);
		}
		if (isInWater() && getFluidHeight(net.minecraft.tags.FluidTags.WATER) > getBbHeight() * 0.45) {
			// Swims with its back above the water.
			setDeltaMovement(getDeltaMovement().add(0, 0.05, 0));
			if (getType() == LostWorld.BARYONYX && player.zza > 0) {
				Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
				setDeltaMovement(getDeltaMovement().add(ahead.x * 0.035, 0, ahead.z * 0.035));
			}
		}
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		for (int i = 0; i < 8; i++) {
			double a = Math.toRadians(getYRot() + 180 * (i % 2) + i / 2 * 30);
			double r = getBbWidth() / 2 + 0.9;
			for (int y = 2; y > -4; y--) {
				BlockPos pos = BlockPos.containing(getX() + Math.cos(a) * r, getY() + y, getZ() + Math.sin(a) * r);
				if (!level().getBlockState(pos.below()).getCollisionShape(level(), pos.below()).isEmpty() && level().noCollision(passenger, passenger.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(pos.getBottomCenter()))) {
					return pos.getBottomCenter();
				}
			}
		}
		return super.getDismountLocationForPassenger(passenger);
	}

	/** Falls off its back would hurt from six blocks up, so the rider comes down with the animal. */
	@Override
	public boolean canJump() {
		return getControllingPassenger() != null && Skill.of(getType()) != null;
	}

	@Override
	public int getJumpCooldown() {
		return bond.ready() ? 0 : 1;
	}

	@Override
	public void onPlayerJump(int power) {
		Skill skill = Skill.of(getType());
		if (skill != null && bond.ready()) {
			dash = skill.dash(strength(power));
			dashTime = dash == null ? 0 : (int) dash[2];
		}
	}

	private static float strength(int power) {
		return power >= 90 ? 1 : 0.4F + 0.5F * power / 90;
	}

	@Override
	public void handleStartJump(int power) {
		bond.skill(strength(power));
	}

	@Override
	public void handleStopJump() {
	}

	/** What it is busy with, for tests. */
	public String goals() {
		return goalSelector.getAvailableGoals().stream().filter(one -> one.isRunning()).map(one -> one.getGoal().getClass().getSimpleName()).toList().toString();
	}

	public Bond bond() {
		return bond;
	}

	public UUID ownerId() {
		return entityData.get(OWNER).orElse(null);
	}

	int pet() {
		return entityData.get(PET);
	}

	void setPet(int packed) {
		entityData.set(PET, packed);
	}

	/** Told to wait or to come along. */
	void settled() {
	}

	void setOwner(UUID owner) {
		entityData.set(OWNER, Optional.ofNullable(owner));
	}

	/** A young animal comes out of an egg and takes the player for its parent. */
	public static void hatch(ServerLevel level, BlockPos pos, Player parent) {
		hatch(level, pos, parent, new com.lostworld.item.Clutch(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(anyKind(level.random)), Genes.wild(level.random).pack(), "", ""));
	}

	/** What might be in an egg found in the wild. */
	public static EntityType<? extends Dinosaur> anyKind(net.minecraft.util.RandomSource random) {
		List<EntityType<? extends Dinosaur>> kinds = List.of(LostWorld.TRICERATOPS, LostWorld.TRICERATOPS, LostWorld.STEGOSAURUS, LostWorld.STEGOSAURUS, LostWorld.KENTROSAURUS, LostWorld.ANKYLOSAURUS,
			LostWorld.IGUANODON, LostWorld.IGUANODON, LostWorld.PACHYCEPHALOSAURUS, LostWorld.PACHYCEPHALOSAURUS, LostWorld.DILOPHOSAURUS, LostWorld.GUANLONG, LostWorld.TROODON, LostWorld.TROODON,
			LostWorld.DAKOTARAPTOR, LostWorld.BARYONYX, LostWorld.TYRANNOSAUR);
		return kinds.get(random.nextInt(kinds.size()));
	}

	public static void hatch(ServerLevel level, BlockPos pos, Player parent, com.lostworld.item.Clutch clutch) {
		Dinosaur young = clutch.create(level);
		if (young == null) {
			return;
		}
		young.setGenes(clutch.read());
		young.bond.hatch(parent, clutch.father(), clutch.mother());
		if (clutch.read().generation() > 0 && parent instanceof net.minecraft.server.level.ServerPlayer player) {
			com.lostworld.Homestead.award(player, "lineage", "done");
			if (clutch.read().mutation() != Genes.Mutation.NONE) {
				com.lostworld.Homestead.award(player, "mutation", "done");
			}
			if (clutch.read().sum() >= 24) {
				com.lostworld.Homestead.award(player, "dynasty", "done");
			}
		}
		young.moveTo(pos.getX() + 0.5, pos.getY() + 0.05, pos.getZ() + 0.5, parent.getYRot() + 180, 0);
		young.setPersistenceRequired();
		level.addFreshEntity(young);
		level.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART, pos.getX() + 0.5, pos.getY() + 1.4, pos.getZ() + 0.5, 8, 0.5, 0.4, 0.5, 0);
		parent.displayClientMessage(net.minecraft.network.chat.Component.translatable("entity.lostworld.hatched", young.getType().getDescription()), true);
	}

	/** A young one is born on hot ground and lives around it. */
	@Override
	public boolean isInvulnerableTo(DamageSource source) {
		return super.isInvulnerableTo(source) || bond.young() && source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE);
	}

	/** Food for a tame animal. */
	public boolean eats(ItemStack stack) {
		return stack.is(LostWorld.CARNIVORE_FOOD);
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		InteractionResult result = bond.interact(player, hand);
		return result.consumesAction() ? result : super.mobInteract(player, hand);
	}

	/** Catches up with its owner after losing sight of them. */
	void joinAt(Vec3 spot) {
		Vec3 before = position();
		setPos(spot);
		if (!relocate(3)) {
			setPos(before);
		}
	}

	/** Wants to stand where its body does not end up inside the crown of a small tree. */
	@Override
	public float getWalkTargetValue(BlockPos pos, LevelReader level) {
		int half = Mth.ceil(getBbWidth() / 2);
		int found = 0;
		for (BlockPos at : BlockPos.betweenClosed(pos.offset(-half, 1, -half), pos.offset(half, Math.max(1, (int) getBbHeight() - 1), half))) {
			if (((at.getX() ^ at.getY() ^ at.getZ()) & 1) == 0 && level.getBlockState(at).is(LostWorld.FOLIAGE)) {
				found++;
			}
		}
		return -found;
	}

	// ---- the law of the wild -----------------------------------------------------------------------------------

	public Rivalry rivalry() {
		return rivalry;
	}

	@Override
	public void setTarget(LivingEntity target) {
		if (target != null && atPeace(target)) {
			return;
		}
		if (bout != null && bout.second != null && target != null && target != bout.against(this)) {
			return;
		}
		if (target == null || bout != null || !rivalry.settled(target) && !bond.spares(target) && calm <= 0) {
			if (target != null && action() == Action.SLEEP) {
				act(Action.NONE);
			}
			super.setTarget(target);
		}
	}

	/** Goals that remember an old target let go of it here. */
	@Override
	public boolean canAttack(LivingEntity target) {
		if (atPeace(target)) {
			return false;
		}
		if (bout != null || target instanceof Dinosaur dino && dino.bout != null) {
			return bout != null && target == bout.against(this);
		}
		return !rivalry.settled(target) && !bond.spares(target) && super.canAttack(target);
	}

	@Override
	public boolean killedEntity(ServerLevel level, LivingEntity victim) {
		rivalry.killed(victim);
		if (ownerId() != null) {
			bond.sharedKill();
		}
		return super.killedEntity(level, victim);
	}

	@Override
	public void die(DamageSource source) {
		carcass = source.getEntity() instanceof Dinosaur && !(this instanceof Boss);
		if (carcass) {
			rivalry.smell();
		}
		com.lostworld.world.Season.mourn(this, source.getEntity() instanceof Player || lastHurtByPlayerTime > 0 || source.getEntity() instanceof Dinosaur tame && tame.ownerId() != null);
		super.die(source);
	}

	@Override
	protected boolean shouldDropLoot() {
		// What wild animals kill, they eat. A player who took part still gets a share.
		return super.shouldDropLoot() && (!carcass || lastHurtByPlayerTime > 0);
	}

	@Override
	protected void tickDeath() {
		if (!carcass || deathTime < 18 || deathTime >= 260) {
			super.tickDeath();
		} else {
			deathTime++;
			if (deathTime == 260 && level() instanceof ServerLevel server) {
				server.broadcastEntityEvent(this, (byte) 60);
				remove(RemovalReason.KILLED);
			}
		}
	}

	// ---- not getting stuck -------------------------------------------------------------------------------------

	/** False for animals that fly or are rooted to one place. */
	protected boolean walks() {
		return true;
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		return new DinoNavigation(this, level, fireImmune());
	}

	/** They push through leaves, and must not choke on what they push through. */
	@Override
	public boolean isInWall() {
		return false;
	}

	/** True while trunks and branches give way to it, see BlockStateBaseMixin. */
	public boolean squeezing() {
		return squeeze > 0;
	}

	/** Wood in or right next to the body, above its feet. */
	private boolean amongTrunks(double reach) {
		AABB box = getBoundingBox();
		for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(box.minX - reach), Mth.floor(box.minY + 0.6), Mth.floor(box.minZ - reach), Mth.floor(box.maxX + reach), Mth.floor(box.maxY), Mth.floor(box.maxZ + reach))) {
			if (level().getBlockState(pos).is(net.minecraft.tags.BlockTags.LOGS)) {
				return true;
			}
		}
		return false;
	}

	/** Lets it push between the trunks that hold it. False if it is not wood that does. */
	protected boolean squeeze() {
		if (isVehicle() || !amongTrunks(0.2)) {
			return false;
		}
		squeeze = 40;
		return true;
	}

	/** Pressing against a tree for a second and a half is enough: it shoulders its way past. */
	private void unsnag() {
		if (squeeze > 0) {
			// Not before the whole body is out of the wood again.
			if (--squeeze == 0 && amongTrunks(-0.1)) {
				squeeze = 10;
			}
			return;
		}
		snagged = horizontalCollision && getNavigation().isInProgress() && getDeltaMovement().horizontalDistanceSqr() < 0.0025 ? snagged + 1 : Math.max(0, snagged - 1);
		if (snagged > 30) {
			snagged = 0;
			squeeze();
		}
	}

	/** Twice in a row inside solid blocks, or walking on the spot for a while: get out of there. */
	private void freeYourself() {
		if ((tickCount + getId()) % 40 != 0) {
			return;
		}
		buried = level().noCollision(this, getBoundingBox().deflate(0.15)) ? 0 : buried + 1;
		boolean moved = lastSpot.distanceToSqr(position()) > 2.5;
		LivingEntity target = getTarget();
		if (isVehicle() || snared() || action() == Action.SLEEP || action() == Action.DRINK || action() == Action.STUN) {
			still = buried = 0;
			return;
		}
		boolean wants = rivalry.fleeing() || getNavigation().isInProgress() || target != null && distanceTo(target) > getBbWidth() + target.getBbWidth() + 4;
		if (moved) {
			lastSpot = position();
			still = 0;
			stuck = Math.max(0, stuck - 1);
		} else if (action() != Action.GRAZE && action() != Action.ROAR) {
			// An idle animal may stand around for a good minute, one that has somewhere to go may not.
			still += wants ? 7 : 1;
		}
		boolean perched = walks() && onGround() && treeTop(getOnPos());
		if (buried == 1 && squeeze()) {
			// Grown into a tree, or born in one: out of it on its own feet.
			return;
		}
		if (buried >= 2 || walks() && !(isNoAi()) && still >= (perched ? 6 : 36)) {
			// Each failure in a row looks further away, so the top of the same rock is not chosen forever.
			relocate(buried >= 2 ? 2 : 5 + stuck * 5);
			stuck = Math.min(5, stuck + 2);
			buried = 0;
			still = 0;
		}
	}

	/** Big animals drop off ledges instead of standing on top of them for good. */
	@Override
	public int getMaxFallDistance() {
		return 3 + (int) (getBbHeight() * 0.6F);
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return distance > getMaxFallDistance() + 4 && super.causeFallDamage(distance - getMaxFallDistance(), multiplier, source);
	}

	private boolean treeTop(BlockPos pos) {
		BlockState state = level().getBlockState(pos);
		return state.is(net.minecraft.tags.BlockTags.LOGS) || state.is(net.minecraft.world.level.block.Blocks.MUSHROOM_STEM)
			|| state.is(net.minecraft.world.level.block.Blocks.RED_MUSHROOM_BLOCK) || state.is(net.minecraft.world.level.block.Blocks.BROWN_MUSHROOM_BLOCK);
	}

	/** Moves to the closest spot nearby with room for the whole body. */
	protected boolean relocate(int from) {
		double half = getBbWidth() / 2;
		for (int r = from; r <= 44; r += r < 12 ? 2 : 4) {
			int turns = Math.min(24, 6 + r);
			double start = random.nextDouble() * Math.PI * 2;
			for (int i = 0; i < turns; i++) {
				double a = start + i * Math.PI * 2 / turns;
				int x = Mth.floor(getX() + Math.cos(a) * r);
				int z = Mth.floor(getZ() + Math.sin(a) * r);
				if (!level().hasChunk(x >> 4, z >> 4)) {
					continue;
				}
				for (int y = getBlockY() + 14; y > getBlockY() - 30; y--) {
					BlockPos ground = new BlockPos(x, y - 1, z);
					if (walks() && treeTop(ground) || walks() && level().getBlockState(ground).getCollisionShape(level(), ground, CollisionContext.of(this)).isEmpty() || !level().getFluidState(ground.above()).isEmpty()) {
						continue;
					}
					AABB there = new AABB(x + 0.5 - half, y + 0.01, z + 0.5 - half, x + 0.5 + half, y + getBbHeight(), z + 0.5 + half);
					// Uneven ground: standing on the highest bump under the body is fine.
					for (int lift = 0; lift <= 2; lift++) {
						if (level().noCollision(this, there.move(0, lift, 0))) {
							moveTo(x + 0.5, y + lift, z + 0.5, getYRot(), getXRot());
							setDeltaMovement(Vec3.ZERO);
							getNavigation().stop();
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	public Action action() {
		return Action.values()[entityData.get(ACTION) & 15];
	}

	public void act(Action action) {
		// The counter makes the value change even when the same move is repeated.
		entityData.set(ACTION, ++moves << 4 | action.ordinal());
		actionStart = tickCount;
		if (action == Action.ROAR) {
			playSound(SoundEvents.RAVAGER_ROAR, 3F, getVoicePitch() * 0.8F);
		}
	}

	protected Traits traits() {
		return Traits.of(getType());
	}

	@Override
	public void aiStep() {
		// Not in customServerAiStep: that one is skipped while the animal stands still for a move, so the move would never end.
		if (!level().isClientSide && isAlive() && !isNoAi() && !frozen()) {
			advance();
		}
		super.aiStep();
		if (level().isClientSide) {
			wakeBefore = wake;
			wake = tickCount < 3 ? yBodyRot : Mth.rotLerp(0.12F, wake, yBodyRot);
		}
		if (level().isClientSide && getBbWidth() >= 3 && onGround()) {
			strode += (float) Math.hypot(getX() - xo, getZ() - zo);
			if (strode > getBbWidth() * 0.75F) {
				strode = 0;
				footfall.accept(this, Math.min(1.4F, getBbWidth() / 4.5F));
			}
		}
	}

	private void advance() {
		freeYourself();
		unsnag();
		rivalry.tick();
		bond.tick();
		guardNest();
		calm = Math.max(0, calm - 1);
		if (callTime > 0 && --callTime == 0) {
			called = null;
		}
		if (ownerId() == null && (snare > 0 || calm > 0) != ((pet() & HELD) != 0)) {
			setPet(pet() ^ HELD);
		}
		if (snare > 0) {
			snare--;
			setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
		}
		if (trailTime > 0 && --trailTime % 20 == 0 && level() instanceof ServerLevel server) {
			Skill.drawTrail(server, this);
		}
		if (action() == Action.SLEEP) {
			slumber();
		} else if (action() == Action.DRINK && tickCount % 12 == 0) {
			RoutineGoal.sip(this);
		}
		Action action = action();
		if (action == Action.NONE) {
			return;
		}
		int t = tickCount - actionStart;
		if (action.hit > 0 && t == action.hit) {
			land(action);
		}
		if (t >= action.length) {
			act(Action.NONE);
		}
	}

	/** The moment a move connects. */
	protected void land(Action action) {
		if (unleashed) {
			unleash();
		}
		LivingEntity target = getTarget();
		float damage = (float) (getAttributeValue(Attributes.ATTACK_DAMAGE) * bond.rider());
		if (rider() != null && (action == Action.BITE || action == Action.BUTT || action == Action.CHARGE)) {
			// From the saddle a blow hits everything in front of the jaws.
			Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
			AABB front = getBoundingBox().move(ahead.scale(getBbWidth() * 0.6 + 1.5)).inflate(0.6, 0.5, 0.6);
			for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, front, this::isPrey)) {
				if (victim.hurt(damageSources().mobAttack(this), damage)) {
					victim.knockback(0.8, -ahead.x, -ahead.z);
				}
			}
			return;
		}
		switch (action) {
			case BITE, BUTT, CHARGE -> {
				if (target != null && isWithinMeleeAttackRange(target) && doHurtTarget(target) && alpha() && this instanceof Hunter) {
					// Wounds torn by an alpha bleed on.
					target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WITHER, 60));
				}
			}
			case TAIL -> sweep(getBbWidth() + 3.5, damage * 0.8F, 1.4, 0.35);
			case STOMP -> {
				sweep(getBbWidth() + 3, damage, 0.7, 0.55);
				dust(getBbWidth() + 2);
			}
			default -> {
			}
		}
	}

	/** Hits everything hostile around the animal. */
	protected void sweep(double radius, float damage, double push, double lift) {
		for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius, 1.5, radius), this::isPrey)) {
			if (victim.hurt(damageSources().mobAttack(this), damage)) {
				Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1).normalize().scale(push);
				victim.setDeltaMovement(victim.getDeltaMovement().add(away.x, lift, away.z));
				victim.hurtMarked = true;
			}
		}
		playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.5F, 0.6F);
	}

	protected boolean isPrey(LivingEntity other) {
		return other != this && other.isAlive() && other.getVehicle() != this && (!(other instanceof Dinosaur dino) || other == getTarget() || dino.getTarget() == this || isVehicle()) && canAttack(other);
	}

	protected void dust(double radius) {
		if (level() instanceof ServerLevel server) {
			BlockState ground = server.getBlockState(getOnPos());
			if (!ground.isAir()) {
				server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, ground),
					getX(), getY() + 0.2, getZ(), 90, radius * 0.5, 0.1, radius * 0.5, 0.2);
			}
			playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.7F, 0.6F);
		}
	}

	@Override
	protected AABB getAttackBoundingBox() {
		double reach = traits().reach();
		return super.getAttackBoundingBox().inflate(reach, 1, reach);
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return frozen() || action() == Action.SLEEP ? null : traits().ambient();
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return traits().hurt();
	}

	@Override
	protected SoundEvent getDeathSound() {
		return traits().death();
	}

	@Override
	public float getVoicePitch() {
		return traits().pitch() * (0.95F + random.nextFloat() * 0.1F);
	}

	@Override
	public int getAmbientSoundInterval() {
		return 280;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		if (getBbWidth() < 3) {
			playSound(SoundEvents.RAVAGER_STEP, 0.12F * getBbWidth(), Math.max(0.5F, 1.2F - getBbWidth() * 0.2F));
			return;
		}
		// The ground answers to the weight of the great ones.
		playSound(com.lostworld.Sounds.GIANT_STEP, 0.22F * getBbWidth(), Math.max(0.6F, 1.3F - getBbWidth() * 0.1F));
	}

	/** Runs up, then starts a move instead of hurting at once. */
	protected static class StrikeGoal extends MeleeAttackGoal {
		private final Dinosaur dino;

		StrikeGoal(Dinosaur dino, double speed) {
			super(dino, speed, true);
			this.dino = dino;
		}

		@Override
		protected void checkAndPerformAttack(LivingEntity target) {
			if (dino.action() == Action.GRAZE) {
				dino.act(Action.NONE);
			}
			if (dino.action() == Action.NONE && canPerformAttack(target)) {
				resetAttackCooldown();
				Traits traits = dino.traits();
				if (dino.alpha() && dino.random.nextInt(5) == 0) {
					dino.act(dino instanceof Hunter ? Action.ROAR : Action.STOMP);
					dino.unleashed = true;
					return;
				}
				dino.act(dino.random.nextInt(4) == 0 ? traits.second() : traits.strike());
			}
		}
	}
}
