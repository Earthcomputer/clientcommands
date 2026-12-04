package net.earthcomputer.clientcommands.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.minecraft.world.phys.Vec3;

public abstract class Shape {
    int deathTime;
    protected Vec3 prevPos = Vec3.ZERO;

    public void tick() {
    }

    public abstract RenderState extract(LevelExtractionContext context);

    public abstract Vec3 getPos();

    public interface RenderState {
        Vec3 center();

        void draw(PoseStack.Pose pose, VertexConsumer vertexConsumer);
    }
}
