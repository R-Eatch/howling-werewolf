/* SPDX-License-Identifier: MPL-2.0 */
package com.howlingwerewolf.client;

import com.howlingwerewolf.mixin.client.ParticleAlphaMixin;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import static com.howlingwerewolf.client.ClientSkillGeometry.TAU;

public final class SkillParticles {
    static final BlockParticleOption BLOOD_DROP =
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.NETHER_WART_BLOCK.defaultBlockState());

    public static void emit(ClientLevel level, ParticleOptions particle, Vec3 position, Vec3 velocity) {
        level.addParticle(particle, position.x, position.y, position.z, velocity.x, velocity.y, velocity.z);
    }

    public static void scatter(ClientLevel level, ParticleOptions particle, Vec3 center, int count,
                        double radius, double height, double speed) {
        RandomSource random = level.getRandom();
        for (int i = 0; i < count; i++) {
            Vec3 point = center.add(random.nextGaussian() * radius, random.nextGaussian() * height,
                    random.nextGaussian() * radius);
            emit(level, particle, point, new Vec3(random.nextGaussian() * speed,
                    random.nextGaussian() * speed, random.nextGaussian() * speed));
        }
    }

    public static void debris(ClientLevel level, Vec3 feet, int count, double radius, double force) {
        BlockPos base = BlockPos.containing(feet.add(0, -0.21, 0));
        if (!level.hasChunkAt(base)) return;
        BlockState surface = level.getBlockState(base);
        if (surface.getCollisionShape(level, base).isEmpty()) {
            base = base.below();
            surface = level.getBlockState(base);
        }
        if (surface.isAir() || surface.getCollisionShape(level, base).isEmpty()) return;
        var block = new BlockParticleOption(ParticleTypes.BLOCK, surface, base);
        RandomSource random = level.getRandom();
        double rotation = random.nextDouble() * TAU;
        for (int i = 0; i < count; i++) {
            double angle = rotation + TAU * i / count;
            double distance = radius * (0.15 + 0.85 * random.nextDouble());
            Vec3 direction = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3 point = feet.add(direction.scale(distance)).add(0, 0.10 + random.nextDouble() * 0.16, 0);
            emit(level, block, point, direction.scale(force * (0.5 + random.nextDouble()))
                    .add(0, force * (0.45 + random.nextDouble() * 0.95), 0));
        }
    }

    /** Uses vanilla cloud sprites with effect-specific color and drift. */
    public static void mist(ClientLevel level, Vec3 point, Vec3 drift, int color, float scale, float alpha, int lifetime) {
        Minecraft mc = Minecraft.getInstance();
        ParticleStatus status = mc.options.particles().get();
        if (status == ParticleStatus.MINIMAL || mc.gameRenderer.getMainCamera().position().distanceToSqr(point) > 32 * 32
                || status == ParticleStatus.DECREASED && level.getRandom().nextInt(3) == 0) return;
        if (!(mc.particleEngine.createParticle(ParticleTypes.CLOUD,
                point.x, point.y, point.z, drift.x, drift.y, drift.z) instanceof SingleQuadParticle particle)) return;
        float shade = 0.76F + level.getRandom().nextFloat() * 0.24F;
        Vector3f tint = color(color).mul(shade);
        particle.setColor(tint.x, tint.y, tint.z);
        ((ParticleAlphaMixin) particle).howlingwerewolf$setAlpha(alpha);
        particle.scale(scale);
        particle.setLifetime(lifetime);
    }

    public static DustColorTransitionOptions dust(int from, int to, float size) {
        return new DustColorTransitionOptions(from, to, size);
    }

    private static Vector3f color(int rgb) {
        return new Vector3f((rgb >> 16 & 255) / 255.0F, (rgb >> 8 & 255) / 255.0F, (rgb & 255) / 255.0F);
    }

    private SkillParticles() {}
}
