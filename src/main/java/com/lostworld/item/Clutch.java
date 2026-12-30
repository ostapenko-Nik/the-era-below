package com.lostworld.item;

import com.lostworld.entity.Dinosaur;
import com.lostworld.entity.Genes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

/** What is inside an egg: which animal, what it will be born with, and who its parents were. */
public record Clutch(ResourceLocation species, int genes, String father, String mother) {
	public static final Codec<Clutch> CODEC = RecordCodecBuilder.create(it -> it.group(
		ResourceLocation.CODEC.fieldOf("species").forGetter(Clutch::species), Codec.INT.fieldOf("genes").forGetter(Clutch::genes),
		Codec.STRING.optionalFieldOf("father", "").forGetter(Clutch::father), Codec.STRING.optionalFieldOf("mother", "").forGetter(Clutch::mother)).apply(it, Clutch::new));
	public static final StreamCodec<RegistryFriendlyByteBuf, Clutch> STREAM = StreamCodec.composite(
		ResourceLocation.STREAM_CODEC, Clutch::species, ByteBufCodecs.INT, Clutch::genes, ByteBufCodecs.STRING_UTF8, Clutch::father, ByteBufCodecs.STRING_UTF8, Clutch::mother, Clutch::new);

	public Genes read() {
		return Genes.of(genes);
	}

	public EntityType<?> type() {
		return BuiltInRegistries.ENTITY_TYPE.get(species);
	}

	/** The animal itself, not yet in the world; null if the egg names something that is no dinosaur. */
	public Dinosaur create(net.minecraft.server.level.ServerLevel level) {
		return type().create(level) instanceof Dinosaur dino ? dino : null;
	}
}
