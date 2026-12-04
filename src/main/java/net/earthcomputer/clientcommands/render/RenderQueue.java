package net.earthcomputer.clientcommands.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.FeatureRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.SubmitRenderPhase;
import net.fabricmc.fabric.api.client.rendering.v1.SubmitRenderPhases;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.feature.submit.TranslucentSubmit;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class RenderQueue {
    private static int tickCounter = 0;
    private static final List<AddQueueEntry> addQueue = new ArrayList<>();
    private static final List<RemoveQueueEntry> removeQueue = new ArrayList<>();
    private static final EnumMap<Layer, Map<Object, Shape>> queue = new EnumMap<>(Layer.class);

    private static final RenderStateDataKey<EnumMap<Layer, List<Shape.RenderState>>> RENDER_STATES_KEY = RenderStateDataKey.create(() -> "clientcommands render queue");

    static {
        ClientTickEvents.START_CLIENT_TICK.register(RenderQueue::tick);

        LevelExtractionEvents.END_EXTRACTION.register(context -> {
            EnumMap<Layer, List<Shape.RenderState>> renderStates = new EnumMap<>(Layer.class);
            queue.forEach((layer, shapes) -> {
                List<Shape.RenderState> states = new ArrayList<>();
                shapes.values().forEach(shape -> states.add(shape.extract(context)));
                renderStates.put(layer, states);
            });
            context.levelState().setData(RENDER_STATES_KEY, renderStates);
        });

        FeatureRendererRegistry.register(RenderQueueFeatureRendererRegular.TYPE, RenderQueueFeatureRendererRegular::new);
        FeatureRendererRegistry.register(RenderQueueFeatureRendererNoFog.TYPE, RenderQueueFeatureRendererNoFog::new);
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> render(Layer.ON_TOP, context));
    }

    public static void register() {
        // load class
    }

    public static void add(Layer layer, Object key, Shape shape, int life) {
        addQueue.add(new AddQueueEntry(layer, key, shape, life));
    }

    public static void addCuboid(Layer layer, Object key, Vec3 from, Vec3 to, int color, int life) {
        add(layer, key, new Cuboid(from, to, color), life);
    }

    public static void addCuboid(Layer layer, Object key, AABB cuboid, int color, int life) {
        add(layer, key, new Cuboid(cuboid, color), life);
    }

    public static void addLine(Layer layer, Object key, Vec3 from, Vec3 to, int color, int life) {
        add(layer, key, new Line(from, to, color), life);
    }

    public static void remove(Layer layer, Object key) {
        removeQueue.add(new RemoveQueueEntry(layer, key));
    }

    private static void doAdd(AddQueueEntry entry) {
        Map<Object, Shape> shapes = queue.computeIfAbsent(entry.layer(), k -> new LinkedHashMap<>());
        Shape oldShape = shapes.get(entry.key());
        if (oldShape != null) {
            entry.shape().prevPos = oldShape.prevPos;
        } else {
            entry.shape().prevPos = entry.shape().getPos();
        }
        entry.shape().deathTime = tickCounter + entry.life();
        shapes.put(entry.key(), entry.shape());
    }

    private static void tick(Minecraft mc) {
        for (RemoveQueueEntry entry : removeQueue) {
            Map<Object, Shape> shapes = queue.get(entry.layer());
            if (shapes != null) {
                shapes.remove(entry.key());
            }
        }
        removeQueue.clear();

        queue.values().forEach(shapes -> shapes.values().forEach(shape -> shape.prevPos = shape.getPos()));
        tickCounter++;
        for (AddQueueEntry entry : addQueue) {
            doAdd(entry);
        }
        addQueue.clear();
        for (Map<Object, Shape> shapes : queue.values()) {
            Iterator<Shape> itr = shapes.values().iterator();
            while (itr.hasNext()) {
                Shape shape = itr.next();
                if (tickCounter == shape.deathTime) {
                    itr.remove();
                }
                shape.tick();
            }
        }
    }

    private static void render(Layer layer, LevelSubmitContext context) {
        EnumMap<Layer, List<Shape.RenderState>> renderStates = context.levelState().getData(RENDER_STATES_KEY);
        if (renderStates == null) {
            return;
        }

        List<Shape.RenderState> states = renderStates.get(layer);
        if (states == null) {
            return;
        }

        PoseStack.Pose pose = context.poseStack().last().copy();
        for (Shape.RenderState state : states) {
            TranslucentSubmit submit = layer.ignoreFog() ? new RenderQueueFeatureRendererNoFog.Submit(pose, state) : new RenderQueueFeatureRendererRegular.Submit(pose, state);
            context.submitNodeCollector().submitCustom(layer.renderPhase(), submit);
        }
    }

    public enum Layer {
        ON_TOP(SubmitRenderPhases.SEE_THROUGH_NAME_TAGS, true);

        private final SubmitRenderPhase<? super TranslucentSubmit> renderPhase;
        private final boolean ignoreFog;

        Layer(SubmitRenderPhase<? super TranslucentSubmit> renderPhase, boolean ignoreFog) {
            this.renderPhase = renderPhase;
            this.ignoreFog = ignoreFog;
        }

        public SubmitRenderPhase<? super TranslucentSubmit> renderPhase() {
            return renderPhase;
        }

        public boolean ignoreFog() {
            return ignoreFog;
        }
    }

    private record AddQueueEntry(Layer layer, Object key, Shape shape, int life) {}

    private record RemoveQueueEntry(Layer layer, Object key) {}
}
