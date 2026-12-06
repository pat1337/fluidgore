package dev.fluidgore.physics;

import dev.fluidgore.anatomy.SheepSheet;
import dev.fluidgore.config.GoreConfig;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.sheep.Sheep;

/**
 * What a body weighs: common to the server (a body that died burning burns on there, see {@code server/BurningBodies})
 * and the clients (the fire on it, see {@code wound/Cremation}), so they agree on how it burns.
 */
public final class BodyMass {
	/**
	 * What animals weigh, roughly, grown: what decides how long they burn and how much smoke they make. A mob not
	 * listed is weighed by its size. The sheep's weight is its data sheet's ({@link SheepSheet}), the one animal whose
	 * weight names its source so far.
	 */
	private static final Map<String, Float> KILOGRAMS = Map.ofEntries(
			Map.entry("chicken", 2.5F), Map.entry("rabbit", 2.0F), Map.entry("parrot", 0.4F), Map.entry("bat", 0.05F), Map.entry("frog", 0.5F),
			Map.entry("axolotl", 0.3F), Map.entry("cat", 4.5F), Map.entry("ocelot", 12.0F), Map.entry("fox", 7.0F), Map.entry("armadillo", 5.0F),
			Map.entry("wolf", 40.0F), Map.entry("goat", 60.0F), Map.entry("sheep", SheepSheet.LIVE_KG), Map.entry("pig", 110.0F), Map.entry("panda", 110.0F),
			Map.entry("turtle", 150.0F), Map.entry("llama", 150.0F), Map.entry("trader_llama", 150.0F), Map.entry("dolphin", 150.0F),
			Map.entry("donkey", 250.0F), Map.entry("hoglin", 250.0F), Map.entry("mule", 350.0F), Map.entry("polar_bear", 400.0F),
			Map.entry("zombie_horse", 450.0F), Map.entry("horse", 500.0F), Map.entry("camel", 550.0F), Map.entry("cow", 650.0F),
			Map.entry("mooshroom", 650.0F), Map.entry("sniffer", 900.0F), Map.entry("villager", 70.0F), Map.entry("wandering_trader", 70.0F),
			Map.entry("player", 75.0F), Map.entry("zombie", 70.0F), Map.entry("husk", 60.0F), Map.entry("drowned", 70.0F),
			Map.entry("pillager", 75.0F), Map.entry("vindicator", 80.0F), Map.entry("evoker", 70.0F), Map.entry("witch", 65.0F),
			Map.entry("piglin", 80.0F), Map.entry("spider", 30.0F), Map.entry("cave_spider", 8.0F), Map.entry("squid", 20.0F)
	);

	/** What the young of a kind weigh, as a share of the grown animal: set by hand, for every kind. */
	public static final float YOUNG = 0.15F;

	private BodyMass() {
	}

	/** True if the body is in full wool: a sheep not shorn. */
	public static boolean fleeced(LivingEntity entity) {
		return entity instanceof Sheep sheep && !sheep.isSheared();
	}

	/** What a body weighs, in kilograms: its own kind's weight, a fraction of it for the young. */
	public static float kilograms(LivingEntity entity) {
		String id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
		Float kg = KILOGRAMS.get(id);
		if (kg == null) {
			// Mostly water, and an animal fills only part of its box.
			float width = entity.getBbWidth();
			kg = Mth.clamp(width * width * entity.getBbHeight() * 350.0F, 0.05F, 2000.0F);
		} else if (entity.isBaby()) {
			kg *= YOUNG;
		}

		return kg;
	}
}
