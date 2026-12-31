package com.lostworld.entity;

import java.util.List;

import com.lostworld.Deep;
import com.lostworld.Homestead;
import com.lostworld.LostWorld;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A shell of orichalcum and glass drawn by tame beasts of the sea. They are its passengers as far as the game is concerned, so they come along wherever it goes. */
public class TideChariot extends Bathyscaphe {
	public static final int HULL = 320;
	private static final double MIDDLE = 1.15;
	private Vec3 before;
	private int rammed;

	public TideChariot(EntityType<? extends TideChariot> type, Level level) {
		super(type, level);
	}

	@Override
	public int hull() {
		return HULL;
	}

	@Override
	protected ItemStack packed() {
		return new ItemStack(Deep.CHARIOT_ITEM);
	}

	public List<SeaBeast> team() {
		return getPassengers().stream().filter(SeaBeast.class::isInstance).map(SeaBeast.class::cast).toList();
	}

	private List<Entity> crew() {
		return getPassengers().stream().filter(Player.class::isInstance).toList();
	}

	@Override
	protected boolean manned() {
		return !crew().isEmpty();
	}

	@Override
	public LivingEntity getControllingPassenger() {
		List<Entity> crew = crew();
		return crew.isEmpty() ? null : (Player) crew.getFirst();
	}

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return passenger instanceof Player ? crew().size() < 2 : passenger instanceof SeaBeast beast && beast.ownerId() != null && team().size() < 2;
	}

	/** Blocks from the middle of a beast to where the traces are fastened behind it. */
	private static double behind(SeaBeast beast) {
		return (beast.getType() == Deep.BASILOSAURUS ? 11.8 : beast.getType() == LostWorld.ARCHELON ? 4.8 : 5.4) * beast.getScale();
	}

	private static double aside(SeaBeast beast) {
		return (beast.getType() == LostWorld.ARCHELON ? 3.7 : 2.4) * beast.getScale();
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
		float tip = getXRot() * Mth.DEG_TO_RAD;
		if (passenger instanceof SeaBeast beast) {
			List<SeaBeast> team = team();
			double side = team.size() < 2 ? 0 : team.indexOf(beast) == 0 ? aside(beast) : -aside(beast);
			Vec3 ahead = new Vec3(side, 0, 3 + behind(beast)).xRot(-tip).yRot(-getYRot() * Mth.DEG_TO_RAD);
			// A little lower than the glass, so that the pilot sees over their backs.
			return ahead.add(0, MIDDLE - 1.4 - beast.getBbHeight() * 0.5, 0);
		}
		boolean pilot = crew().indexOf(passenger) <= 0;
		double up = 0.2 * Mth.cos(tip) + 0.1 * Mth.sin(tip);
		double back = 0.1 * Mth.sin(tip) - 0.1 * Mth.cos(tip);
		return new Vec3(pilot ? 0.4 : -0.4, MIDDLE + up - 1.02, back).yRot(-getYRot() * Mth.DEG_TO_RAD);
	}

	@Override
	protected void positionRider(Entity passenger, MoveFunction function) {
		super.positionRider(passenger, function);
		if (passenger instanceof SeaBeast beast) {
			beast.setYRot(getYRot());
			beast.setXRot(getXRot());
			beast.yBodyRot = beast.yHeadRot = getYRot();
			beast.setDeltaMovement(Vec3.ZERO);
			if (level().isClientSide) {
				beast.walkAnimation.update(Math.min(1.4F, pace * 2.6F + 0.12F), 0.4F);
			}
		}
	}

	@Override
	protected double push() {
		double push = 0.014;
		for (SeaBeast beast : team()) {
			push += beast.getType() == Deep.BASILOSAURUS ? 0.036 : beast.getType() == LostWorld.ARCHELON ? 0.018 : 0.027;
		}
		return push;
	}

	/** Where a beast would swim into a wall the whole team slows down. */
	@Override
	public void move(net.minecraft.world.entity.MoverType type, Vec3 way) {
		if (type == net.minecraft.world.entity.MoverType.SELF && isControlledByLocalInstance() && way.lengthSqr() > 1e-4) {
			Vec3 ahead = Vec3.directionFromRotation(getXRot(), getYRot());
			double on = way.dot(ahead);
			if (on > 0) {
				for (SeaBeast beast : team()) {
					// One that is in the rock already, behind a ring perhaps, may get out of it.
					if (!gated(beast) && level().noBlockCollision(beast, beast.getBoundingBox().deflate(0.5)) && !level().noBlockCollision(beast, beast.getBoundingBox().deflate(0.5).move(way.scale(2)))) {
						way = way.subtract(ahead.scale(on));
						setDeltaMovement(getDeltaMovement().subtract(ahead.scale(getDeltaMovement().dot(ahead))));
						break;
					}
				}
			}
		}
		super.move(type, way);
	}

	/** Whether a ring lies between the shell and this beast: it swims on through while the shell follows. */
	private boolean gated(SeaBeast beast) {
		Vec3 from = position().add(0, MIDDLE, 0);
		Vec3 way = beast.position().add(0, beast.getBbHeight() * 0.5, 0).subtract(from);
		int steps = Mth.ceil(way.length());
		for (int i = 0; i <= steps; i++) {
			if (level().getBlockState(net.minecraft.core.BlockPos.containing(from.add(way.scale((double) i / Math.max(1, steps))))).is(Deep.RIFT_GATE)) {
				return true;
			}
		}
		return false;
	}

	/** The shell of a turtle in front takes half of it. */
	@Override
	public void struck(float amount) {
		super.struck(team().stream().anyMatch(beast -> beast.getType() == LostWorld.ARCHELON) ? amount * 0.5F : amount);
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (held.is(Items.LEAD)) {
			if (level() instanceof ServerLevel) {
				harness(player, held);
			}
			return InteractionResult.sidedSuccess(level().isClientSide);
		}
		if (held.is(Items.SHEARS) && !team().isEmpty()) {
			if (!level().isClientSide) {
				release();
			}
			return InteractionResult.sidedSuccess(level().isClientSide);
		}
		return super.interact(player, hand);
	}

	/** The closest tame swimmer of this player goes before the shell. */
	private void harness(Player player, ItemStack lead) {
		SeaBeast best = null;
		for (SeaBeast beast : level().getEntitiesOfClass(SeaBeast.class, getBoundingBox().inflate(20), one -> one.isAlive() && player.getUUID().equals(one.ownerId()) && !one.isPassenger() && !one.isVehicle() && !one.bond().young())) {
			if (best == null || beast.distanceToSqr(this) < best.distanceToSqr(this)) {
				best = beast;
			}
		}
		if (best == null || !canAddPassenger(best)) {
			player.displayClientMessage(Component.translatable(best == null ? "gui.lostworld.chariot.nobody" : "gui.lostworld.chariot.full"), true);
			return;
		}
		best.bond().rise();
		best.dropLeash(true, !player.isCreative());
		if (best.startRiding(this, true)) {
			lead.consume(1, player);
			playSound(SoundEvents.LEASH_KNOT_PLACE, 1, 1);
			player.displayClientMessage(Component.translatable("gui.lostworld.chariot.ready", best.getDisplayName()), true);
			if (team().size() == 2 && player instanceof ServerPlayer server) {
				Homestead.award(server, "tide_team", "done");
			}
		}
	}

	private void release() {
		for (SeaBeast beast : team()) {
			beast.stopRiding();
			spawnAtLocation(Items.LEAD);
		}
		playSound(SoundEvents.SHEEP_SHEAR, 1, 1);
	}

	@Override
	protected void pack(int damage) {
		release();
		super.pack(damage);
	}

	/** A beast let go stays where it swam. */
	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		return passenger instanceof SeaBeast ? passenger.position() : super.getDismountLocationForPassenger(passenger);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		double pace = before == null ? 0 : position().subtract(before).length();
		before = position();
		if (rammed > 0) {
			rammed--;
		} else if (pace > 0.42 && getControllingPassenger() instanceof Player pilot) {
			ram(level, pilot, pace);
		}
	}

	/** Heads down, straight through. */
	private void ram(ServerLevel level, Player pilot, double pace) {
		for (SeaBeast beast : team()) {
			AABB snout = beast.getBoundingBox().inflate(0.8).move(Vec3.directionFromRotation(getXRot(), getYRot()).scale(3 * beast.getScale()));
			for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, snout, one -> one.isAlive() && one.getRootVehicle() != this && !(one instanceof Player) && !(one instanceof Dinosaur dino && dino.ownerId() != null))) {
				if (one.hurt(damageSources().mobAttack(beast), (float) (8 + pace * 14))) {
					Vec3 push = Vec3.directionFromRotation(0, getYRot());
					one.knockback(1.4, -push.x, -push.z);
					level.sendParticles(ParticleTypes.CRIT, one.getX(), one.getY() + one.getBbHeight() * 0.5, one.getZ(), 16, 0.6, 0.6, 0.6, 0.3);
					playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, 0.6F);
					rammed = 25;
				}
			}
		}
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		return getBoundingBox().inflate(3);
	}
}
