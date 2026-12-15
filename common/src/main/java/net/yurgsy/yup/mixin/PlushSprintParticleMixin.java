package net.yurgsy.yup.mixin;

import net.yurgsy.yup.block.custom.PlushBlock;
import net.yurgsy.yup.block.custom.decorative.DecorativeBlock;
import net.yurgsy.yup.block.entity.custom.DecorativeBlockEntity;
import net.yurgsy.yup.block.entity.custom.PlushBlockEntity;
import net.yurgsy.yup.client.model.block.DecorativeModel;
import net.yurgsy.yup.client.model.block.PlushModel;
import net.yurgsy.yup.utils.ColorFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Mixin(Entity.class)
public class PlushSprintParticleMixin {

    private static final PlushModel plushModel = new PlushModel();
    private static final Map<String, DecorativeModel> decorativeModels = new ConcurrentHashMap<>();

    @Inject(method = "spawnSprintParticle", at = @At("HEAD"), cancellable = true)
    private void yup$customSprintParticles(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        Level level = self.level();
        if (!level.isClientSide()) return;

        // Use the same Y offset as vanilla's spawnSprintParticle
        BlockPos blockPos = BlockPos.containing(self.getX(), self.getY() - 0.2, self.getZ());
        BlockState state = level.getBlockState(blockPos);

        // Gate on block type first. For any doll block we ALWAYS cancel vanilla so the
        // missing-texture BlockParticle can never appear even if the BE lookup fails.
        if (!(state.getBlock() instanceof PlushBlock)
                && !(state.getBlock() instanceof DecorativeBlock)) {
            return; // Not our block — let vanilla handle it normally
        }
        ci.cancel();

        // Resolve texture for color sampling
        ResourceLocation textureLoc = null;
        if (state.getBlock() instanceof PlushBlock) {
            if (level.getBlockEntity(blockPos) instanceof PlushBlockEntity be) {
                textureLoc = plushModel.getTextureResource(be);
            }
        } else if (state.getBlock() instanceof DecorativeBlock) {
            if (level.getBlockEntity(blockPos) instanceof DecorativeBlockEntity be) {
                DecorativeModel model = decorativeModels.computeIfAbsent(
                        be.getDefinition().id(),
                        id -> new DecorativeModel(be.getDefinition())
                );
                textureLoc = model.getTextureResource(be);
            }
        }

        if (textureLoc == null) return; // Cancelled but silent

        Vector3f color = ColorFactory.sampleAverageColorCached(textureLoc, new Vector3f(0.5f, 0.5f, 0.5f));

        // Mirror vanilla's sprint particle: one particle kicked up behind the entity
        Vec3 movement = self.getDeltaMovement();
        float width = self.getBbWidth();

        level.addParticle(
                new DustParticleOptions(color, 0.6f),
                self.getX() + (level.random.nextFloat() - 0.5f) * width,
                self.getY() + 0.1,
                self.getZ() + (level.random.nextFloat() - 0.5f) * width,
                -movement.x * 4.0,
                1.5,
                -movement.z * 4.0
        );
    }
}
