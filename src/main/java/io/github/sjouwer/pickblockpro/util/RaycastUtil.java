package io.github.sjouwer.pickblockpro.util;

import io.github.sjouwer.pickblockpro.PickBlockPro;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

public final class RaycastUtil {
    private static final Minecraft client = Minecraft.getInstance();

    private RaycastUtil() {
    }

    /**
     * Raycast from the camera (player's eyes) forward
     * @param blockRange How far to cast for blocks in block lengths
     * @param entityRange How far to cast for entities in block lengths
     * @param ignoreFluids Should the cast ignore fluids, making it pass through it
     * @param ignoreEntities Should the cast ignore entities, making it pass through them
     * @return Result of the raycast
     */
    public static HitResult getHit(double blockRange, double entityRange, boolean ignoreFluids, boolean ignoreEntities) {
        if (client.getCameraEntity() == null || client.level == null) {
            PickBlockPro.LOGGER.error("Tried to raycast outside of play; no world and/or camera");
            return null;
        }

        ClipContext.Fluid fluidHandling = ignoreFluids ? ClipContext.Fluid.NONE : ClipContext.Fluid.ANY;
        Entity player = client.getCameraEntity();
        float tickDelta = client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 vector = player.getViewVector(tickDelta);
        Vec3 rayStart = player.getEyePosition(tickDelta);
        Vec3 rayEnd = rayStart.add(vector.scale(blockRange));
        BlockHitResult blockHit = client.level.clip(new ClipContext(rayStart, rayEnd, ClipContext.Block.OUTLINE, fluidHandling, player));

        if (ignoreEntities) {
            return blockHit;
        }

        AABB box = player.getBoundingBox().expandTowards(vector.scale(entityRange));
        double rangeSquared = entityRange * entityRange;
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(player, rayStart, rayEnd, box, entityX -> !entityX.isSpectator() && entityX.isPickable(), rangeSquared);

        if (entityHit == null) {
            return blockHit;
        }

        if (blockHit.getLocation().distanceToSqr(player.position()) < entityHit.getLocation().distanceToSqr(player.position())) {
            return blockHit;
        }

        return entityHit;
    }
}
