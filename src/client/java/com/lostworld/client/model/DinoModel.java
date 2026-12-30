package com.lostworld.client.model;

import java.util.ArrayList;
import java.util.List;

import com.lostworld.entity.Archaeopteryx;
import com.lostworld.entity.Boss;
import com.lostworld.entity.Dinosaur;
import com.lostworld.entity.Dinosaur.Action;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.util.Mth;

/**
 * Moves every animal. The generated layers only hold geometry; joints are found here by name:
 * body, neck1.., head, jaw, tail1.., leg_*1-4 (thigh, shin, foot, toes), arm_*1-2, wing_*1-3, petal1.., root*_*.
 */
public class DinoModel<T extends Dinosaur> extends HierarchicalModel<T> {
	private final ModelPart root;
	private final ModelPart body;
	private final ModelPart head;
	private final ModelPart jaw;
	private final List<ModelPart> neck;
	private final List<ModelPart> tail;
	private final List<ModelPart> petals;
	private final List<ModelPart> trunk;
	private boolean fallen;
	private final ModelPart[][] legs;
	private final ModelPart[][] arms;
	private final ModelPart[][] wings;
	private final ModelPart[][] fins;
	/** How solid the body is; 1 for everything but Ashfang in its ash storm. */
	private float solid = 1;
	private final ModelPart[][] forks;
	private final List<List<ModelPart>> roots = new ArrayList<>();
	private final boolean biped;
	/** Wings of a dragonfly, and the many feet of a millipede: right and left of each segment. */
	private final ModelPart[] veins;
	private final ModelPart[][] feet;
	/** Slow, heavy animals take long strides. */
	private final float pace;

	/** Every part, so that nobody has to walk the tree for each animal in each frame. */
	private final ModelPart[] parts;
	/** Teeth, tongue and gullet: too small to be seen from afar. */
	private final List<ModelPart> mouth = new ArrayList<>();
	/** The armour of Rimecrest. */
	private final List<ModelPart> ice = new ArrayList<>();

	public DinoModel(ModelPart root, float pace) {
		this.root = root;
		parts = root.getAllParts().toArray(ModelPart[]::new);
		this.pace = pace;
		body = root.getChild("body");
		neck = chain(body, "neck");
		ModelPart last = neck.isEmpty() ? body : neck.getLast();
		head = last.getChild("head");
		jaw = head.hasChild("jaw") ? head.getChild("jaw") : null;
		if (head.hasChild("head_mouth")) {
			mouth.add(head.getChild("head_mouth"));
		}
		if (jaw != null && jaw.hasChild("jaw_mouth")) {
			mouth.add(jaw.getChild("jaw_mouth"));
		}
		tail = chain(body, "tail");
		for (ModelPart part : parts) {
			for (String name : List.of("rime_body", "rime_neck", "rime_head", "rime_tail1", "rime_tail2", "rime_tail3")) {
				if (part.hasChild(name)) {
					ice.add(part.getChild(name));
				}
			}
		}
		trunk = chain(head, "trunk");
		petals = new ArrayList<>();
		for (int i = 1; head.hasChild("petal" + i); i++) {
			petals.add(head.getChild("petal" + i));
		}
		biped = root.hasChild("leg_r1");
		legs = biped ? new ModelPart[][] {limb(root, "leg_r", 4), limb(root, "leg_l", 4)}
			: root.hasChild("leg_fr1") ? new ModelPart[][] {limb(root, "leg_fr", 4), limb(root, "leg_fl", 4), limb(root, "leg_br", 4), limb(root, "leg_bl", 4)}
			: new ModelPart[0][];
		arms = body.hasChild("arm_r1") ? new ModelPart[][] {limb(body, "arm_r", 2), limb(body, "arm_l", 2)} : new ModelPart[0][];
		wings = body.hasChild("wing_r1") ? new ModelPart[][] {limb(body, "wing_r", 3), limb(body, "wing_l", 3)} : new ModelPart[0][];
		fins = body.hasChild("fin_fr1") ? new ModelPart[][] {limb(body, "fin_fr", 2), limb(body, "fin_fl", 2), limb(body, "fin_br", 2), limb(body, "fin_bl", 2)} : new ModelPart[0][];
		veins = body.hasChild("vein_r1") ? new ModelPart[] {body.getChild("vein_r1"), body.getChild("vein_r2"), body.getChild("vein_l1"), body.getChild("vein_l2")} : new ModelPart[0];
		feet = body.hasChild("foot_r0") ? new ModelPart[tail.size() + 1][] : new ModelPart[0][];
		for (int i = 0; i < feet.length; i++) {
			ModelPart part = i == 0 ? body : tail.get(i - 1);
			feet[i] = part.hasChild("foot_r" + i) ? new ModelPart[] {part.getChild("foot_r" + i), part.getChild("foot_l" + i)} : new ModelPart[0];
		}
		forks = !tail.isEmpty() && tail.getLast().hasChild("fork_r1") ? new ModelPart[][] {limb(tail.getLast(), "fork_r", 3), limb(tail.getLast(), "fork_l", 3)} : new ModelPart[0][];
		for (int i = 1; body.hasChild("root" + i + "_1"); i++) {
			List<ModelPart> one = new ArrayList<>();
			ModelPart part = body;
			for (int k = 1; part.hasChild("root" + i + "_" + k); k++) {
				part = part.getChild("root" + i + "_" + k);
				one.add(part);
			}
			roots.add(one);
		}
	}

	private static List<ModelPart> chain(ModelPart parent, String name) {
		List<ModelPart> out = new ArrayList<>();
		for (int i = 1; parent.hasChild(name + i); i++) {
			parent = parent.getChild(name + i);
			out.add(parent);
		}
		return out;
	}

	private static ModelPart[] limb(ModelPart parent, String name, int joints) {
		ModelPart[] out = new ModelPart[joints];
		for (int i = 0; i < joints; i++) {
			parent = parent.getChild(name + (i + 1));
			out[i] = parent;
		}
		return out;
	}

	public void detail(boolean near) {
		for (ModelPart part : mouth) {
			part.visible = near;
		}
	}

	private void rest() {
		for (ModelPart part : parts) {
			part.resetPose();
		}
	}

	public ModelPart body() {
		return body;
	}

	/** Null for those without a hinged jaw. */
	public ModelPart jaw() {
		return jaw;
	}

	/** Stands as it was drawn, every part in view. */
	public void still() {
		rest();
	}

	public ModelPart head() {
		return head;
	}

	/** Leaves only some of the bones of a skeleton in view: skull, spine, ribs, limbs, tail. */
	public void mount(int bones) {
		rest();
		head.getAllParts().forEach(part -> part.skipDraw = (bones & 1) == 0);
		neck.forEach(part -> part.skipDraw = (bones & 2) == 0);
		body.skipDraw = (bones & 4) == 0;
		for (ModelPart[][] group : List.of(legs, arms, wings, fins)) {
			for (ModelPart[] limb : group) {
				limb[0].getAllParts().forEach(part -> part.skipDraw = (bones & 8) == 0);
			}
		}
		if (wings.length > 0) {
			body.getChild("leg_r1").getAllParts().forEach(part -> part.skipDraw = (bones & 8) == 0);
			body.getChild("leg_l1").getAllParts().forEach(part -> part.skipDraw = (bones & 8) == 0);
		}
		tail.forEach(part -> part.skipDraw = (bones & 16) == 0);
	}

	@Override
	public ModelPart root() {
		return root;
	}

	/** Rises to 1 around the middle of [from, to] and falls back, smoothly. */
	private static float swell(float t, float from, float peak, float to) {
		if (t <= from || t >= to) {
			return 0;
		}
		float f = t < peak ? (t - from) / (peak - from) : (to - t) / (to - peak);
		return f * f * (3 - 2 * f);
	}

	@Override
	public void setupAnim(T entity, float walk, float speed, float age, float headYaw, float headPitch) {
		rest();
		fallen = entity.deathTime > 20;
		float phase = age + entity.getId() * 13;
		float yaw = Mth.clamp(headYaw, -70, 70) * Mth.DEG_TO_RAD;
		float pitch = Mth.clamp(headPitch, -40, 40) * Mth.DEG_TO_RAD;
		speed = Math.min(1, speed);
		boolean rime = entity instanceof com.lostworld.entity.Rimecrest keeper ? keeper.armored() : !(entity instanceof com.lostworld.entity.Stormcrest lord) || lord.charged();
		for (ModelPart part : ice) {
			part.visible = rime;
		}
		if (entity.frozen()) {
			// Caught in mid-stride; every animal in a pose of its own.
			phase = entity.getId() * 13;
			walk = entity.getId() * 2.3F;
			speed = 0.8F;
			yaw = Mth.sin(phase) * 0.6F;
			pitch = -0.15F;
		}

		solid = entity instanceof com.lostworld.entity.Ashfang lord && lord.hidden() ? 0.09F : 1;
		idle(phase, yaw, pitch);
		if (!roots.isEmpty() && petals.isEmpty()) {
			jet(entity, headPitch, speed, phase, age - entity.actionStart);
			return;
		}
		if (fins.length > 0) {
			swim(entity, headPitch, walk, speed, phase);
			if (entity.action() != Action.NONE) {
				move(entity.action(), age - entity.actionStart, phase);
			}
			return;
		}
		if (wings.length > 0) {
			fly(entity, age - entity.tickCount, headPitch, walk, speed, phase);
			if (entity.action() != Action.NONE && (entity.onGround() || entity.action() == Action.BITE)) {
				move(entity.action(), age - entity.actionStart, phase);
			}
			return;
		}
		if (feet.length > 0) {
			crawl(entity, walk, speed, phase, age - entity.tickCount);
		} else if (veins.length > 0) {
			hum(entity, speed, phase, age - entity.tickCount);
		} else if (petals.isEmpty()) {
			stride(walk * pace, speed);
		} else {
			writhe(entity, phase);
		}
		if (entity instanceof Archaeopteryx small) {
			flutter(Mth.lerp(age - entity.tickCount, small.spreadBefore, small.spread), age);
		}
		Action action = entity.action();
		if (action != Action.NONE) {
			move(action, age - entity.actionStart, phase);
		}
		if (entity instanceof Boss boss && boss.enraged()) {
			body.xRot += Mth.sin(age * 1.3F) * 0.008F;
			if (jaw != null) {
				jaw.xRot += 0.12F + 0.05F * Mth.sin(age * 0.3F);
			}
		}
	}

	private void idle(float phase, float yaw, float pitch) {
		float breath = Mth.sin(phase * 0.05F);
		body.y += breath * 0.25F;
		body.xScale = 1 + breath * 0.008F;
		int n = neck.size();
		for (int i = 0; i < n; i++) {
			ModelPart part = neck.get(i);
			part.yRot += yaw * 0.6F / n;
			part.xRot += pitch * 0.3F / n + Mth.sin(phase * 0.05F - i * 0.5F) * 0.022F;
			part.zRot += Mth.sin(phase * 0.027F - i * 0.4F) * 0.015F;
		}
		head.yRot += yaw * 0.35F;
		head.xRot += pitch * 0.5F - breath * 0.02F;
		if (jaw != null) {
			// Panting, and now and then a yawn.
			jaw.xRot += 0.035F + breath * 0.03F + Math.max(0, Mth.sin(phase * 0.013F) - 0.93F) * 6;
		}
		for (int i = 0; i < tail.size() && feet.length == 0; i++) {
			tail.get(i).yRot += Mth.sin(phase * 0.045F - i * 0.7F) * (0.05F + i * 0.02F);
			tail.get(i).xRot += Mth.sin(phase * 0.03F - i * 0.6F) * 0.02F;
		}
		for (int i = 0; i < trunk.size(); i++) {
			// The trunk is never quite still: it sways, and the tip curls and feels about.
			float loose = 0.03F + 0.035F * i;
			trunk.get(i).zRot += Mth.sin(phase * 0.05F - i * 0.7F) * loose;
			trunk.get(i).xRot += Mth.sin(phase * 0.037F - i * 0.8F) * loose - Math.max(0, Mth.sin(phase * 0.011F) - 0.6F) * 0.5F * i / trunk.size();
		}
		for (int s = 0; s < forks.length; s++) {
			for (int i = 0; i < 3; i++) {
				forks[s][i].yRot += Mth.sin(phase * 0.07F - i * 0.8F + s * 2) * 0.12F;
				forks[s][i].xRot += Mth.sin(phase * 0.05F - i * 0.7F + s) * 0.08F;
			}
		}
		for (ModelPart[] arm : arms) {
			arm[0].xRot += breath * 0.08F;
			arm[1].xRot += Mth.sin(phase * 0.05F - 0.8F) * 0.12F;
		}
	}

	/** A wave runs down the body; paddlers row with their flippers instead. */
	private void swim(T entity, float headPitch, float walk, float speed, float phase) {
		if (entity.frozen()) {
			return;
		}
		boolean rows = neck.size() > 3 || entity.getType() == com.lostworld.LostWorld.ARCHELON;
		float beat = phase * (rows ? 0.09F : 0.16F) + walk * 0.25F;
		float force = 0.35F + 0.65F * speed;
		body.xRot += headPitch * Mth.DEG_TO_RAD * (entity.isInWater() ? 0.9F : 0);
		if (rows) {
			body.y += Mth.sin(beat) * 0.8F * force;
			// The long neck stays calm and points where the body goes.
			for (int i = 0; i < neck.size(); i++) {
				neck.get(i).yRot += Mth.sin(beat * 0.5F - i * 0.5F) * 0.03F;
			}
		} else {
			body.yRot += Mth.sin(beat) * 0.07F * force;
			for (ModelPart part : neck) {
				part.yRot -= Mth.sin(beat + 0.5F) * 0.06F * force;
			}
			head.yRot -= Mth.sin(beat + 0.7F) * 0.05F * force;
		}
		for (int i = 0; i < tail.size(); i++) {
			tail.get(i).yRot += Mth.sin(beat - 0.7F - i * 0.6F) * (rows ? 0.05F : 0.1F + 0.03F * i) * force;
		}
		for (int i = 0; i < fins.length; i++) {
			float side = i % 2 == 0 ? 1 : -1;
			float stroke = Mth.sin(beat - (i > 1 ? 1.4F : 0)) * force;
			float width = rows ? 0.5F : 0.16F;
			fins[i][0].zRot += side * stroke * width;
			fins[i][1].zRot += side * Mth.sin(beat - (i > 1 ? 1.4F : 0) - 0.8F) * force * width * 0.7F;
			fins[i][0].yRot += side * (0.12F + Mth.cos(beat - (i > 1 ? 1.4F : 0)) * width * 0.35F);
		}
	}

	/** Arms ahead, mantle behind: the arms stream and curl, the mantle breathes, the side fins ripple. In a grab they close like a fist. */
	private void jet(T entity, float headPitch, float speed, float phase, float t) {
		boolean big = roots.size() > 8;
		body.xRot += headPitch * Mth.DEG_TO_RAD * (big ? 0.95F : 0.4F);
		float breath = Mth.sin(phase * 0.12F);
		if (big) {
			body.xScale = body.yScale = 1 + breath * 0.03F;
		} else {
			// The shell rocks as the little jet pushes it.
			body.xRot += breath * 0.07F;
			body.y += breath * 0.4F;
		}
		float grab = 0;
		float throwOut = 0;
		if (entity.action() == Action.GRAB && t >= 0 && t < Action.GRAB.length) {
			throwOut = swell(t, 0, Action.GRAB.hit * 0.8F, Action.GRAB.hit + 4);
			grab = Mth.clamp(Math.min((t - Action.GRAB.hit * 0.7F) / 6, (Action.GRAB.length - t) / 6), 0, 1);
		}
		for (int i = 0; i < roots.size(); i++) {
			List<ModelPart> arm = roots.get(i);
			boolean whip = i > 7;
			PartPose rest = arm.getFirst().getInitialPose();
			// Outwards as the arm was built, spread wide before the grip.
			float open = 1 + throwOut * 2.2F - grab * (whip ? 0.4F : 0.1F) + (1 - speed) * 0.6F;
			arm.getFirst().xRot = rest.xRot * open;
			arm.getFirst().yRot = rest.yRot * open;
			float side = Math.signum(rest.yRot);
			float up = Math.signum(rest.xRot);
			for (int k = 0; k < arm.size(); k++) {
				ModelPart part = arm.get(k);
				float loose = (0.05F + 0.035F * k) * (1 - 0.7F * grab);
				part.xRot += Mth.sin(phase * 0.075F - k * 0.75F + i * 1.9F) * loose;
				part.yRot += Mth.cos(phase * 0.061F - k * 0.7F + i * 2.6F) * loose;
				if (k > 0) {
					part.xRot -= up * grab * (whip ? 0.12F : 0.42F) + up * throwOut * 0.12F;
					part.yRot -= side * grab * (whip ? 0.16F : 0.42F) + side * throwOut * 0.12F;
				}
			}
		}
		for (String name : new String[] {"vane_r", "vane_l"}) {
			if (body.hasChild(name)) {
				body.getChild(name).zRot += (name.equals("vane_r") ? 1 : -1) * (Mth.sin(phase * 0.16F) * 0.3F);
			}
		}
	}

	/** Each leg: swings back while it carries weight, folds and lifts on the way forward. */
	/** A wave of steps runs forward along the feet, the body snakes a little and swings out behind when it turns. */
	private void crawl(T entity, float walk, float speed, float phase, float partial) {
		float turn = Mth.wrapDegrees(Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot) - Mth.rotLerp(partial, entity.wakeBefore, entity.wake)) * Mth.DEG_TO_RAD;
		for (int i = 0; i < tail.size(); i++) {
			tail.get(i).yRot += Mth.sin(phase * 0.04F - i * 0.7F) * 0.03F + Mth.sin(walk * 0.35F - i * 0.75F) * 0.1F * speed - Mth.clamp(turn, -1.6F, 1.6F) / tail.size();
		}
		for (int i = 0; i < feet.length; i++) {
			for (int side = 0; side < feet[i].length; side++) {
				float step = walk * 1.5F + i * 0.9F + side * Mth.PI;
				float out = side == 0 ? 1 : -1;
				feet[i][side].yRot += Mth.sin(step) * 0.4F * speed;
				feet[i][side].zRot += out * Math.max(0, Mth.cos(step)) * 0.3F * speed;
			}
		}
		feelers(phase);
	}

	private void feelers(float phase) {
		for (String name : List.of("feeler_r1", "feeler_l1")) {
			if (head.hasChild(name)) {
				float out = name.charAt(7) == 'r' ? 1 : -1;
				head.getChild(name).xRot += Mth.sin(phase * 0.17F + out) * 0.2F;
				head.getChild(name).yRot += Mth.sin(phase * 0.11F + out * 2) * 0.25F;
			}
		}
	}

	/** Four wings, the hind pair half a beat behind the front one; spread flat and still when it sits. */
	private void hum(T entity, float speed, float phase, float partial) {
		float rest = entity instanceof com.lostworld.entity.Meganeura fly ? Mth.lerp(partial, fly.restBefore, fly.rest) : 0;
		for (int i = 0; i < 4; i++) {
			float out = i < 2 ? 1 : -1;
			veins[i].zRot += out * (Mth.sin(phase * 2.3F + (i % 2) * Mth.PI) * 0.62F * (1 - rest) + 0.06F * Mth.sin(phase * 0.05F) * rest);
			veins[i].yRot += out * Mth.cos(phase * 2.3F + (i % 2) * Mth.PI) * 0.12F * (1 - rest);
		}
		body.y += Mth.sin(phase * 0.16F) * 0.5F * (1 - rest);
	}

	private void stride(float walk, float speed) {
		float step = walk * 0.42F;
		for (int i = 0; i < legs.length; i++) {
			// Bipeds alternate; quadrupeds put hind and front feet of one side down in turn.
			float offset = biped ? i * Mth.PI : new float[] {0, Mth.PI, Mth.HALF_PI * 1.5F, Mth.HALF_PI * 3.5F}[i];
			float c = Mth.cos(step + offset);
			float lift = Math.max(0, -Mth.sin(step + offset));
			ModelPart[] leg = legs[i];
			float reach = biped ? 0.55F : 0.42F;
			float thigh = -c * reach * speed - lift * 0.3F * speed;
			float shin = lift * (biped ? 0.8F : 0.7F) * speed;
			float foot = -lift * 0.35F * speed;
			leg[0].xRot += thigh;
			leg[1].xRot += shin;
			leg[2].xRot += foot;
			// Keeps the sole level, then lets the toes droop while the foot is in the air.
			leg[3].xRot -= thigh + shin + foot - lift * 0.55F * speed;
		}
		float bob = Mth.cos(step * 2);
		body.y += bob * (biped ? 0.9F : 0.5F) * speed;
		body.zRot += Mth.sin(step) * (biped ? 0.05F : 0.03F) * speed;
		body.yRot += Mth.cos(step) * 0.05F * speed;
		for (int i = 0; i < neck.size(); i++) {
			neck.get(i).yRot -= Mth.cos(step - i * 0.3F) * 0.035F * speed;
			neck.get(i).xRot += Mth.cos(step * 2 - 0.6F - i * 0.4F) * 0.035F * speed;
		}
		head.xRot -= Mth.cos(step * 2 - 1.4F) * 0.05F * speed;
		for (int i = 0; i < trunk.size(); i++) {
			trunk.get(i).zRot += Mth.cos(step - 0.8F - i * 0.5F) * 0.07F * speed;
			trunk.get(i).xRot += Mth.cos(step * 2 - i * 0.6F) * 0.05F * speed;
		}
		for (int i = 0; i < tail.size(); i++) {
			tail.get(i).yRot += Mth.cos(step - 0.6F - i * 0.65F) * (0.07F + 0.025F * i) * speed;
			tail.get(i).xRot += Mth.cos(step * 2 - i * 0.6F) * 0.025F * speed;
		}
		for (int s = 0; s < arms.length; s++) {
			arms[s][0].xRot += Mth.cos(step + s * Mth.PI) * 0.2F * speed;
		}
	}

	/** A body that has lain for a while is no longer tinted red. */
	@Override
	public void renderToBuffer(com.mojang.blaze3d.vertex.PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer buffer, int light, int overlay, int color) {
		super.renderToBuffer(pose, buffer, light, fallen ? net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY : overlay,
			solid == 1 ? color : net.minecraft.util.FastColor.ARGB32.color((int) (net.minecraft.util.FastColor.ARGB32.alpha(color) * solid), color));
	}

	private void bendNeck(float x) {
		for (ModelPart part : neck) {
			part.xRot += x / neck.size();
		}
	}

	private void move(Action action, float t, float phase) {
		if (t < 0 || t > action.length) {
			return;
		}
		float hit = action.hit;
		switch (action) {
			case BITE -> {
				float wind = swell(t, 0, hit * 0.55F, hit);
				float snap = swell(t, hit * 0.5F, hit, action.length);
				bendNeck(-wind * 0.5F + snap * 0.75F);
				head.xRot += wind * 0.2F - snap * 0.45F;
				body.xRot += snap * 0.14F - wind * 0.06F;
				open(swell(t, 0, hit * 0.75F, hit + 1) * 0.85F);
				for (int i = 0; i < petals.size(); i++) {
					petals.get(i).xRot += (wind - snap) * 0.7F;
				}
			}
			case BUTT -> {
				float wind = swell(t, 0, hit * 0.6F, hit);
				float push = swell(t, hit * 0.6F, hit, action.length);
				bendNeck(wind * 0.35F + push * 0.4F);
				head.xRot += wind * 0.45F - push * 0.75F;
				body.xRot += push * 0.12F;
				body.z += wind * 3 - push * 6;
			}
			case TAIL -> {
				float wind = swell(t, 0, hit * 0.6F, hit);
				float lash = swell(t, hit * 0.55F, hit, action.length);
				body.yRot += wind * 0.35F - lash * 0.7F;
				for (int i = 0; i < tail.size(); i++) {
					float late = swell(t - i * 0.7F, hit * 0.5F, hit, action.length);
					tail.get(i).yRot += wind * 0.3F - late * 0.5F;
				}
				bendNeck(-lash * 0.1F);
				for (ModelPart part : neck) {
					part.yRot += lash * 0.25F;
				}
			}
			case ROAR -> {
				float up = swell(t, 0, 14, action.length) ;
				float hold = Mth.clamp(Math.min(t / 12, (action.length - t) / 10), 0, 1);
				float shake = Mth.sin(t * 1.9F) * 0.035F * hold;
				bendNeck(-0.4F * hold + 0.25F * up);
				head.xRot += -0.32F * hold;
				head.zRot += shake * 2;
				head.yRot += Mth.sin(t * 0.25F) * 0.22F * hold;
				body.xRot -= 0.09F * hold;
				open(0.85F * hold + shake);
				for (int i = 0; i < tail.size(); i++) {
					tail.get(i).xRot += 0.09F * hold;
					tail.get(i).yRot += Mth.sin(t * 0.35F - i * 0.7F) * 0.14F * hold;
				}
				for (ModelPart[] arm : arms) {
					arm[0].xRot -= 0.5F * hold;
				}
			}
			case STOMP -> {
				float rear = swell(t, 0, hit * 0.75F, hit);
				float slam = swell(t, hit * 0.85F, hit + 1, action.length);
				if (biped) {
					legs[0][0].xRot -= rear * 1.1F;
					legs[0][1].xRot += rear * 0.9F;
					body.zRot += rear * 0.12F;
					body.xRot += -rear * 0.12F + slam * 0.16F;
				} else if (legs.length > 0) {
					// Rears up on the hind legs. The front legs hang from the root, so they follow by hand.
					body.xRot -= rear * 0.42F;
					body.y -= rear * 2;
					for (int i = 0; i < 2; i++) {
						legs[i][0].y -= rear * 7.5F;
						legs[i][0].z += rear * 0.6F;
						legs[i][0].xRot -= rear * 0.75F;
						legs[i][1].xRot += rear * 0.9F;
					}
					body.y += slam * 1.4F;
				} else {
					for (List<ModelPart> one : roots) {
						one.getFirst().xRot += rear * 0.5F - slam * 0.35F;
					}
					bendNeck(slam * 0.7F - rear * 0.3F);
				}
				bendNeck(rear * 0.2F + slam * 0.2F);
				open(rear * 0.5F);
			}
			case CHARGE -> {
				float crouch = swell(t, 0, 8, 15);
				float run = Mth.clamp(Math.min((t - 10) / 4, (action.length - t) / 5), 0, 1);
				body.y += crouch * 3;
				body.xRot += run * 0.16F;
				bendNeck(run * 0.5F + crouch * 0.2F);
				head.xRot -= run * 0.5F;
				open(run * 0.6F);
				for (int i = 0; i < legs.length; i++) {
					float c = Mth.cos(t * 0.95F + i * Mth.PI) * run;
					legs[i][0].xRot += c * 0.7F;
					legs[i][1].xRot += Math.max(0, Mth.sin(t * 0.95F + i * Mth.PI)) * run * 0.8F;
				}
				for (ModelPart part : tail) {
					part.xRot += run * 0.05F;
				}
			}
			case SPIT -> {
				float fill = swell(t, 0, hit * 0.8F, hit + 1);
				float out = swell(t, hit * 0.85F, hit + 1, action.length);
				bendNeck(-fill * 0.55F + out * 0.6F);
				head.xRot -= fill * 0.15F;
				open(out * 0.8F);
				head.xScale = head.zScale = 1 + fill * 0.12F;
				for (ModelPart petal : petals) {
					petal.xRot += out * 0.8F - fill * 0.35F;
				}
			}
			case GRAB -> {
				float hold = Mth.clamp(Math.min(t / hit, (action.length - t) / 6), 0, 1);
				bendNeck(hold * 0.5F);
				for (ModelPart petal : petals) {
					petal.xRot += hold * 0.75F;
				}
				for (int i = 0; i < roots.size(); i++) {
					for (int k = 0; k < roots.get(i).size(); k++) {
						roots.get(i).get(k).xRot += hold * (0.28F + 0.12F * Mth.sin(t * 0.5F + i - k));
					}
				}
			}
			case GRAZE -> {
				float down = Mth.clamp(Math.min(t / 22, (action.length - t) / 18), 0, 1);
				down = down * down * (3 - 2 * down);
				// Long necks have further to go; the head turns back up so that it stays level.
				float rest = 0;
				for (ModelPart part : neck) {
					rest += part.getInitialPose().xRot;
				}
				// A neck already held level only has to dip a little.
				float bend = Math.min(0.55F + 0.27F * neck.size(), Math.max(0.35F, 1.95F - rest));
				bendNeck(bend * down);
				head.xRot -= bend * 0.45F * down;
				for (int i = 0; i < trunk.size(); i++) {
					// Picks something up and puts it into the mouth, over and over.
					trunk.get(i).xRot += down * (0.12F + 0.3F * Math.max(0, Mth.sin(t * 0.16F))) * (i > 1 ? 1 : 0.2F);
				}
				open(down * (0.16F + 0.16F * Mth.sin(t * 0.55F)));
			}
			case DRINK -> {
				float down = ease(Math.min(t / 18, (action.length - t) / 16));
				float rest = 0;
				for (ModelPart part : neck) {
					rest += part.getInitialPose().xRot;
				}
				float bend = Math.min(0.55F + 0.27F * neck.size(), Math.max(0.5F, 1.95F - rest));
				bendNeck(bend * down);
				head.xRot -= (bend * 0.4F - 0.12F * Mth.sin(t * 0.35F)) * down;
				if (biped) {
					body.xRot += 0.38F * down;
					body.y += 2 * down;
					for (ModelPart part : tail) {
						part.xRot -= 0.05F * down;
					}
				}
				open(down * (0.1F + 0.1F * Mth.sin(t * 0.7F)));
			}
			case SLEEP -> rest(1, t < 40 ? ease(t / 40) : 1, phase);
			case STUN -> {
				// Sways on its feet with a hanging head.
				float daze = ease(Math.min(t / 6, (action.length - t) / 16));
				body.y += 3 * daze;
				body.zRot += Mth.sin(t * 0.16F) * 0.1F * daze;
				bendNeck(0.75F * daze);
				head.zRot += Mth.sin(t * 0.2F + 1) * 0.3F * daze;
				head.xRot += 0.2F * daze;
				open(0.5F * daze);
				fold(0.35F * daze);
				for (int i = 0; i < tail.size(); i++) {
					tail.get(i).xRot -= 0.1F * daze;
				}
			}
			default -> {
			}
		}
	}

	private static float ease(float t) {
		t = Mth.clamp(t, 0, 1);
		return t * t * (3 - 2 * t);
	}

	/** Legs bend at every joint as the body goes down. */
	private void fold(float by) {
		for (ModelPart[] leg : legs) {
			leg[0].xRot -= 0.9F * by;
			leg[1].xRot += 1.75F * by;
			leg[2].xRot -= 1.1F * by;
			leg[3].xRot += 0.25F * by;
		}
	}

	/** Lies down on its belly, head on the ground, tail curled round. */
	private void rest(float amount, float t, float phase) {
		float down = amount * t;
		// As far as the legs are long, less the thickness of what is folded under it.
		float drop = legs.length == 0 ? 0 : (24 - legs[0][0].getInitialPose().y) * 0.55F;
		body.y += drop * down;
		for (ModelPart[] leg : legs) {
			leg[0].y += drop * down;
		}
		fold(1.05F * down);
		float breath = Mth.sin(phase * 0.035F) * down;
		body.yScale = 1 + breath * 0.02F;
		int n = Math.max(1, neck.size());
		for (ModelPart part : neck) {
			part.xRot += (0.62F + 0.05F * neck.size()) / n * down;
			part.yRot += 0.55F / n * down;
		}
		head.xRot += -0.1F * down;
		head.yRot += 0.25F * down;
		for (int i = 0; i < tail.size(); i++) {
			tail.get(i).yRot -= 0.2F * down;
			tail.get(i).xRot -= 0.05F * down;
		}
	}

	private void open(float amount) {
		if (jaw != null) {
			jaw.xRot += Math.max(0, amount);
		}
	}

	private void writhe(T entity, float phase) {
		for (int i = 0; i < neck.size(); i++) {
			neck.get(i).zRot += Mth.sin(phase * 0.04F - i * 0.8F) * 0.1F;
			neck.get(i).xRot += Mth.cos(phase * 0.033F - i * 0.7F) * 0.07F;
		}
		for (int i = 0; i < petals.size(); i++) {
			// Half open and twitching; wide open once there is something to eat.
			petals.get(i).xRot += 0.45F + (entity.isAggressive() ? 0.35F : 0) + Mth.sin(phase * 0.09F + i * 1.3F) * 0.1F;
		}
		for (int i = 0; i < roots.size(); i++) {
			for (int k = 0; k < roots.get(i).size(); k++) {
				ModelPart part = roots.get(i).get(k);
				part.xRot += Mth.sin(phase * 0.05F + i * 1.7F - k * 0.9F) * 0.09F;
				part.yRot += Mth.cos(phase * 0.037F + i * 2.1F - k * 0.8F) * 0.13F;
			}
		}
	}

	/** The folded arms swing out to the sides and beat. */
	private void flutter(float spread, float age) {
		for (int s = 0; s < 2; s++) {
			float side = s == 0 ? 1 : -1;
			arms[s][0].xRot = Mth.lerp(spread, arms[s][0].xRot, 0.1F);
			arms[s][0].zRot = side * spread * (1.45F + Mth.sin(age * 1.5F) * 0.7F);
			arms[s][1].xRot = Mth.lerp(spread, arms[s][1].xRot, 0);
		}
		body.xRot -= 0.25F * spread;
	}

	/** Wing beats travel from shoulder to tip; the timing, the effort and the lean are eased on the entity. */
	private void fly(T entity, float partial, float headPitch, float walk, float speed, float phase) {
		if (!(entity instanceof com.lostworld.entity.Winged winged)) {
			return;
		}
		com.lostworld.entity.Wings flyer = winged.wings();
		float effort = Mth.lerp(partial, flyer.effortBefore, flyer.effort);
		float beat = Mth.lerp(partial, flyer.beatBefore, flyer.beat);
		float bank = Mth.lerp(partial, flyer.bankBefore, flyer.bank);
		float perch = Mth.lerp(partial, flyer.perchBefore, flyer.perch);
		boolean ridden = entity.isVehicle();
		float dive = Mth.clamp((headPitch - 12) / 30, 0, 1) * (1 - perch);
		if (ridden) {
			bank *= 0.45F;
		}
		bank *= 1 - perch;
		// Now and then a standing one opens its wings and shakes them out.
		float stretch = perch * (1 - Math.min(1, speed * 4)) * Mth.clamp((Mth.sin(phase * 0.011F) - 0.93F) * 24, 0, 1);
		float folded = perch * (1 - 0.8F * stretch);
		for (int s = 0; s < 2; s++) {
			float side = s == 0 ? 1 : -1;
			for (int k = 0; k < 3; k++) {
				float flap = Mth.sin(beat - k * 0.8F) * effort;
				// Raised shoulders and drooping tips in a glide; swept back and half folded in a dive.
				float rest = new float[] {0.14F, -0.1F, -0.1F}[k] + dive * new float[] {0.32F, -0.34F, -0.12F}[k];
				float up = 1 - folded;
				wings[s][k].zRot += side * ((rest + flap * new float[] {0.6F, 0.42F, 0.34F}[k]) * up - folded * new float[] {0.95F, 0.06F, 0.07F}[k]);
				// On the ground the elbow points back, the hand stands below the shoulder and the long finger folds up along the flank.
				wings[s][k].yRot += side * -((0.05F * k + dive * new float[] {0.3F, 0.3F, 0.25F}[k]) * up + folded * new float[] {-1, 1.85F, -2.95F}[k]);
			}
		}
		for (ModelPart[] wing : wings) {
			// The skin gathers up between the folded bones.
			wing[1].zScale = 1 - 0.5F * folded;
		}
		// A rider sits still, so the body under them does too.
		body.y -= Mth.sin(beat - 0.5F) * effort * (ridden ? 0.3F : 2.2F) * (1 - perch) + winged.rise() * perch;
		body.zRot += bank;
		body.xRot += headPitch * Mth.DEG_TO_RAD * 0.85F - (ridden ? 0 : 0.3F) * perch;
		if (ridden) {
			// Head low and crest flat, out of the rider's sight.
			neck.getFirst().xRot += 0.4F + 0.35F * perch;
			head.xRot -= 0.35F + 0.3F * perch;
			head.getChild("crest1").xRot -= 0.35F;
		}
		// The head stays closer to level than the body and looks into the turn.
		head.zRot -= bank * 0.5F;
		head.yRot += bank * 0.3F;
		// Walks on all fours: the knuckles of the folded wings and the hind feet, one front and the opposite hind limb at a time.
		float gait = Math.min(1, speed * 2.6F) * perch;
		float step = walk * 0.4F;
		for (int s = 0; s < 2; s++) {
			float side = s == 0 ? 1 : -1;
			float front = step + s * Mth.PI;
			wings[s][0].yRot -= side * Mth.cos(front) * 0.42F * gait;
			wings[s][0].zRot += side * Math.max(0, -Mth.sin(front)) * 0.34F * gait;
			float back = front + Mth.PI;
			float lift = Math.max(0, -Mth.sin(back)) * gait;
			ModelPart leg = body.getChild(s == 0 ? "leg_r1" : "leg_l1");
			leg.xRot += Mth.sin(beat - 1) * 0.09F * effort * (1 - perch) - 0.85F * perch - Mth.cos(back) * 0.5F * gait - lift * 0.25F;
			leg.getChild(s == 0 ? "leg_r2" : "leg_l2").xRot += lift * 0.8F;
		}
		body.y += Mth.cos(step * 2) * 0.5F * gait;
		body.zRot += Mth.sin(step) * 0.07F * gait;
		body.yRot += Mth.cos(step) * 0.05F * gait;
		neck.getFirst().xRot += Mth.cos(step * 2 - 0.6F) * 0.07F * gait;
		head.xRot -= Mth.cos(step * 2 - 1.2F) * 0.08F * gait;
	}
}
