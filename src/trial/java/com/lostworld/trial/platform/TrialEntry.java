package com.lostworld.trial.platform;

import java.io.IOException;

import com.lostworld.LostWorld;
import com.lostworld.trial.ServerTrial;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** The trial on Fabric: gradlew runTrial. */
public class TrialEntry implements FabricGameTest {
	@GameTest(template = EMPTY_STRUCTURE)
	public void classes(GameTestHelper helper) throws IOException {
		ServerTrial.classes(helper, FabricLoader.getInstance().getModContainer(LostWorld.ID).orElseThrow().getRootPaths());
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void creatures(GameTestHelper helper) {
		ServerTrial.creatures(helper);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void things(GameTestHelper helper) {
		ServerTrial.things(helper);
	}
}
