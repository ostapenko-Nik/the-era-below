package com.lostworld.trial.platform;

import java.io.IOException;
import java.util.List;

import com.lostworld.LostWorld;
import com.lostworld.trial.ServerTrial;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The trial on NeoForge: gradlew -p neoforge runTrial. */
@GameTestHolder(LostWorld.ID)
@PrefixGameTestTemplate(false)
public final class TrialEntry {
	@GameTest(template = "trial_empty")
	public static void classes(GameTestHelper helper) throws IOException {
		ServerTrial.classes(helper, List.of(ModList.get().getModFileById(LostWorld.ID).getFile().getSecureJar().getRootPath()));
	}

	@GameTest(template = "trial_empty", timeoutTicks = 1200)
	public static void creatures(GameTestHelper helper) {
		ServerTrial.creatures(helper);
	}

	@GameTest(template = "trial_empty", timeoutTicks = 400)
	public static void things(GameTestHelper helper) {
		ServerTrial.things(helper);
	}
}
