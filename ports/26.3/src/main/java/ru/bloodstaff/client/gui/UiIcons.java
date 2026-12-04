package ru.bloodstaff.client.gui;

import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** Shared GUI/HUD symbols with a consistent 24-unit canvas and two-unit stroke. */
public final class UiIcons {
    private static final Identifier VECTOR_TEXTURE = Identifier.fromNamespaceAndPath("bloodstaff", "textures/gui/shape.png");
    private static final Identifier ATLAS = Identifier.fromNamespaceAndPath("bloodstaff", "textures/gui/icons_sdf.png");
    private static final int CELL = 64, COLUMNS = 6, ATLAS_WIDTH = 384, ATLAS_HEIGHT = 384;
    private static final RenderPipeline PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("bloodstaff", "pipeline/gui_icons"))
            .withVertexShader(Identifier.fromNamespaceAndPath("bloodstaff", "core/gui_icons"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("bloodstaff", "core/gui_icons"))
            .withBindGroupLayout(com.mojang.renderpearl.api.pipeline.BindGroupLayout.builder().withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withUniform("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER).build())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR).withPrimitiveTopology(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(java.util.Optional.empty())
            
            .withCull(false)
            .build();
    private static final RenderPipeline[] MEDIA_VECTORS = {
            mediaPipeline(0), mediaPipeline(1), mediaPipeline(2), mediaPipeline(3),
            mediaPipeline(4), mediaPipeline(5), mediaPipeline(6), mediaPipeline(7),
            mediaPipeline(8), mediaPipeline(9), mediaPipeline(10), mediaPipeline(11),
            mediaPipeline(12), mediaPipeline(13)
    };

    private static RenderPipeline mediaPipeline(int shape) {
        return RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath("bloodstaff", "pipeline/media_vector_" + shape))
                .withVertexShader(Identifier.fromNamespaceAndPath("bloodstaff", "core/media_vector"))
                .withFragmentShader(Identifier.fromNamespaceAndPath("bloodstaff", "core/media_vector"))
                .withShaderDefine("ICON_ID", shape)
                .withBindGroupLayout(com.mojang.renderpearl.api.pipeline.BindGroupLayout.builder().withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                .withUniform("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER).build())
                .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR).withPrimitiveTopology(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS)
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                .withDepthStencilState(java.util.Optional.empty()).withCull(false).build();
    }

    private UiIcons() {}

    /** Coordinates describe the complete square canvas, including its optical inset. */
    public static void draw(GuiGraphicsExtractor graphics, String name, int x, int y, int size, int color) {
        if (size <= 0 || color >>> 24 == 0) return;
        color = ThemeColors.icon(color);
        if ("heads".equals(name)) {
            int inset = Math.max(1,size/6), line = Math.max(1,size/12);
            int l=x+inset, t=y+inset, r=x+size-inset, b=y+size-inset;
            graphics.fill(l,t,r,t+line,color); graphics.fill(l,b-line,r,b,color);
            graphics.fill(l,t,l+line,b,color); graphics.fill(r-line,t,r,b,color);
            graphics.fill(l+line*2,t+line*3,l+line*4,t+line*5,color);
            graphics.fill(r-line*4,t+line*3,r-line*2,t+line*5,color);
            graphics.fill(l+line*3,b-line*3,r-line*3,b-line*2,color); return;
        }
        int mediaShape = switch (name) {
            case "play" -> 0; case "pause" -> 1; case "previous" -> 2; case "next" -> 3;
            case "hotbar" -> 6; case "keyboard" -> 7; case "totem" -> 8; case "scoreboard" -> 9;
            case "title" -> 10; case "actionbar" -> 11; case "weather" -> 12; case "ambience" -> 13;
            default -> -1;
        };
        if (mediaShape >= 0) {
            vector(graphics, mediaShape, x, y, size, size, color);
            return;
        }
        int cell = switch (name) {
            case "modules" -> 0;
            case "palette", "appearance" -> 1;
            case "profiles" -> 2;
            case "about", "info" -> 3;
            case "music" -> 4;
            case "clock", "cooldowns" -> 5;
            case "shield", "pvp" -> 6;
            case "search" -> 7;
            case "close" -> 8;
            case "chevron" -> 9;
            case "back" -> 10;
            case "reset" -> 11;
            case "edit" -> 12;
            case "previous" -> 13;
            case "play" -> 14;
            case "pause" -> 15;
            case "next" -> 16;
            case "check" -> 17;
            case "headphones" -> 18;
            case "grid", "hud" -> 19;
            case "heart" -> 20;
            case "volume" -> 21;
            case "external" -> 22;
            case "sun" -> 23;
            case "armor" -> 24;
            case "bell", "notifications" -> 25;
            case "performance" -> 26;
            case "stats", "session" -> 27;
            case "swords" -> 28;
            case "chat" -> 30;
            case "death" -> 31;
            case "effects" -> 32;
            default -> 3;
        };
        // TextureManager owns the atlas and reloads it normally. Its .mcmeta enables
        // bilinear sampling; the fragment shader computes coverage at final GUI scale.
        graphics.blit(PIPELINE, ATLAS, x, y, (cell % COLUMNS) * CELL, (cell / COLUMNS) * CELL,
                size, size, CELL, CELL, ATLAS_WIDTH, ATLAS_HEIGHT, color);
    }

    private static void vector(GuiGraphicsExtractor graphics,int shape,int x,int y,int width,int height,int color) {
        graphics.blit(MEDIA_VECTORS[shape],VECTOR_TEXTURE,x,y,0,0,width,height,1,1,1,1,color);
    }
}
