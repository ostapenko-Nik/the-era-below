package com.lostworld.trial.platform;

import java.io.IOException;
import java.util.List;

import com.lostworld.LostWorld;
import com.lostworld.trial.ServerTrial;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.gametest.GameTestHolder;

/** The trial on Forge: gradlew -p forge runTrial. */
@GameTestHolder(LostWorld.ID)
@Mod("lostworld_trial")
public final class TrialEntry {
	@GameTest(template = "lostworld:trial_empty")
	public static void classes(GameTestHelper helper) throws IOException {
		ServerTrial.classes(helper, List.of(ModList.get().getModFileById(LostWorld.ID).getFile().getSecureJar().getRootPath()));
	}

	@GameTest(template = "lostworld:trial_empty", timeoutTicks = 1200)
	public static void creatures(GameTestHelper helper) {
		ServerTrial.creatures(helper);
	}

	@GameTest(template = "lostworld:trial_empty", timeoutTicks = 400)
	public static void things(GameTestHelper helper) {
		ServerTrial.things(helper);
	}
}
