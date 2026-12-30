package com.lostworld.entity;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

import com.lostworld.Expedition;
import com.lostworld.LostWorld;
import com.lostworld.world.Station;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;

/** One of the four who live at the station: hunter, biologist, cartographer, mechanic. Has errands to give and things to trade. */
public class Settler extends PathfinderMob implements Merchant {
	private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(Settler.class, EntityDataSerializers.INT);
	private BlockPos home = BlockPos.ZERO;
	private BlockPos bed = BlockPos.ZERO;
	private Player customer;
	private MerchantOffers offers;
	private long stocked;

	public Settler(EntityType<? extends Settler> type, Level level) {
		super(type, level);
		setPersistenceRequired();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ROLE, 0);
	}

	public int role() {
		return entityData.get(ROLE);
	}

	/** Moves in. */
	public void settle(int role, BlockPos home, BlockPos bed) {
		entityData.set(ROLE, role);
		this.home = home;
		this.bed = bed;
		restrictTo(home, 13);
	}

	@Override
	protected Component getTypeName() {
		return Component.translatable("entity.lostworld.settler." + role());
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new TalkGoal());
		goalSelector.addGoal(2, new SleepGoal());
		goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 0.9));
		goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 7, 0.03F));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8, 0.002F));
		goalSelector.addGoal(6, new RandomLookAroundGoal(this));
	}

	private final class TalkGoal extends Goal {
		TalkGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			return customer != null && customer.isAlive() && distanceToSqr(customer) < 64;
		}

		@Override
		public void start() {
			getNavigation().stop();
		}

		@Override
		public void tick() {
			getLookControl().setLookAt(customer, 30, 30);
		}
	}

	private final class SleepGoal extends Goal {
		SleepGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
		}

		private boolean night() {
			long time = level().getDayTime() % 24000;
			return time > 13200 && time < 23200;
		}

		@Override
		public boolean canUse() {
			return night() && hurtTime == 0 && level().getBlockState(bed).is(BlockTags.BEDS);
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			if (isSleeping()) {
				return;
			}
			if (bed.distToCenterSqr(position()) < 5) {
				getNavigation().stop();
				if (!level().getBlockState(bed).getValue(net.minecraft.world.level.block.BedBlock.OCCUPIED)) {
					startSleeping(bed);
				}
			} else if (getNavigation().isDone() && tickCount % 20 == 0) {
				if (!getNavigation().moveTo(bed.getX() + 0.5, bed.getY(), bed.getZ() + 0.5, 0.9) && tickCount % 200 == 0) {
					// Snowed in or shut out: nobody freezes to death here.
					teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
				}
			}
		}

		@Override
		public void stop() {
			if (isSleeping()) {
				stopSleeping();
			}
		}
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || !isAlive()) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer one) {
			if (isSleeping()) {
				one.displayClientMessage(Component.translatable("gui.lostworld.station.asleep", getDisplayName()), true);
				return InteractionResult.CONSUME;
			}
			getNavigation().stop();
			getLookControl().setLookAt(player, 30, 30);
			Station.talk(one, this);
		}
		return InteractionResult.sidedSuccess(level().isClientSide);
	}

	public void cheer() {
		if (level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1.4, getZ(), 14, 0.5, 0.5, 0.5, 0);
			playSound(SoundEvents.PLAYER_LEVELUP, 0.7F, 1.2F);
			swing(InteractionHand.MAIN_HAND, true);
		}
	}

	/** They came through worse. */
	@Override
	public boolean hurt(DamageSource source, float amount) {
		return (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.isCreativePlayer()) && super.hurt(source, amount);
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	public boolean canFreeze() {
		return false;
	}

	// ---- trade --------------------------------------------------------------------------------------------------

	public void trade(ServerPlayer player) {
		if (customer != null && customer != player && customer.isAlive() && customer.containerMenu instanceof MerchantMenu) {
			return;
		}
		long day = level().getGameTime() / 24000;
		if (offers == null || day != stocked) {
			stocked = day;
			offers = goods();
		}
		setTradingPlayer(player);
		player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new MerchantMenu(id, inventory, this), getDisplayName()))
			.ifPresent(id -> player.sendMerchantOffers(id, offers, 0, 0, false, false));
	}

	private static MerchantOffer sells(int marks, Item what, int count, int uses) {
		return new MerchantOffer(new ItemCost(Expedition.MARK, marks), new ItemStack(what, count), uses, 0, 0);
	}

	private static MerchantOffer buys(Item what, int count, int marks, int uses) {
		return new MerchantOffer(new ItemCost(what, count), Optional.empty(), new ItemStack(Expedition.MARK, marks), uses, 0, 0);
	}

	private MerchantOffers goods() {
		List<MerchantOffer> all = switch (role()) {
			case 0 -> List.of(buys(LostWorld.DINO_HIDE, 6, 1, 6), buys(Items.BONE, 16, 1, 4), buys(com.lostworld.Eras.SABRE_FANG, 1, 3, 4), sells(1, Items.ARROW, 24, 8), sells(2, LostWorld.COOKED_DINO_MEAT, 8, 6), sells(3, LostWorld.SMOKE_BOMB, 4, 5),
				sells(5, LostWorld.BEAST_TRAP.asItem(), 1, 3), sells(8, LostWorld.ROPE_HOOK, 1, 1), sells(14, LostWorld.DEPTH_HARPOON, 1, 1));
			case 1 -> List.of(buys(LostWorld.HORSETAIL.asItem(), 12, 1, 6), buys(LostWorld.DAWN_BLOOM.asItem(), 6, 1, 4), sells(2, LostWorld.LURE, 2, 6), sells(2, Items.GOLDEN_CARROT, 6, 6), sells(3, Items.GLISTERING_MELON_SLICE, 6, 4),
				sells(6, LostWorld.DINO_EGG.asItem(), 1, 2), sells(4, Items.BRUSH, 1, 2), sells(5, LostWorld.SPORE_BOMB, 4, 4));
			case 2 -> List.of(buys(Items.PAPER, 20, 1, 6), buys(Items.AMETHYST_SHARD, 8, 1, 4), sells(3, LostWorld.CAVERN_MAP, 1, 3), sells(8, LostWorld.SEA_CHART, 1, 2), sells(8, com.lostworld.Eras.ERA_MAP, 1, 2), buys(com.lostworld.Eras.AMBER, 6, 1, 6), sells(2, Items.SPYGLASS, 1, 2), sells(1, Items.LANTERN, 4, 6),
				sells(12, LostWorld.BONE_GLIDER, 1, 1), sells(1, Items.FIREWORK_ROCKET, 6, 8));
			default -> List.of(buys(Items.IRON_INGOT, 10, 1, 6), buys(Items.COPPER_INGOT, 16, 1, 6), sells(3, Expedition.PYLON.asItem(), 2, 8), sells(3, Expedition.SPOOL, 1, 8), sells(2, Items.CHAIN, 8, 6), sells(2, Items.LADDER, 32, 6),
				sells(4, Items.TNT, 4, 4), sells(20, Expedition.BATHYSCAPHE_ITEM, 1, 1));
		};
		MerchantOffers out = new MerchantOffers();
		out.addAll(all);
		return out;
	}

	@Override
	public void setTradingPlayer(Player player) {
		customer = player;
	}

	@Override
	public Player getTradingPlayer() {
		return customer;
	}

	@Override
	public MerchantOffers getOffers() {
		if (offers == null) {
			offers = goods();
		}
		return offers;
	}

	@Override
	public void overrideOffers(MerchantOffers offers) {
	}

	@Override
	public void notifyTrade(MerchantOffer offer) {
		offer.increaseUses();
		playSound(getNotifyTradeSound(), 1, 1.1F);
	}

	@Override
	public void notifyTradeUpdated(ItemStack stack) {
	}

	@Override
	public int getVillagerXp() {
		return 0;
	}

	@Override
	public void overrideXp(int xp) {
	}

	@Override
	public boolean showProgressBar() {
		return false;
	}

	@Override
	public SoundEvent getNotifyTradeSound() {
		return SoundEvents.VILLAGER_YES;
	}

	@Override
	public boolean isClientSide() {
		return level().isClientSide;
	}

	// ---- saving -------------------------------------------------------------------------------------------------

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putInt("Role", role());
		tag.putLong("Home", home.asLong());
		tag.putLong("Bed", bed.asLong());
		tag.putLong("Stocked", stocked);
		if (offers != null) {
			int[] uses = offers.stream().mapToInt(MerchantOffer::getUses).toArray();
			tag.putIntArray("Uses", uses);
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		settle(tag.getInt("Role"), BlockPos.of(tag.getLong("Home")), BlockPos.of(tag.getLong("Bed")));
		stocked = tag.getLong("Stocked");
		int[] uses = tag.getIntArray("Uses");
		if (uses.length > 0) {
			offers = goods();
			for (int i = 0; i < uses.length && i < offers.size(); i++) {
				for (int k = 0; k < uses[i]; k++) {
					offers.get(i).increaseUses();
				}
			}
		}
	}
}
