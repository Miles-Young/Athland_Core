package com.miles.athland.client.screen;

import com.miles.athland.network.DialogueChoicePayload;
import com.miles.athland.network.DialogueOpenPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Optional;

/**
 * 底部对话框：打字机 + 可见选项列表。不写对话逻辑，只渲染并回传下标。
 *
 * <p>面板先用半透明纯色占位（美术贴图未定稿），避免为了一个矩形新增二进制资源。
 */
public final class NpcDialogueScreen extends Screen {
    private static final int PANEL_WIDTH = 256;
    private static final int PANEL_HEIGHT = 112;
    private static final int MAX_VISIBLE_CHOICES = 5;
    private static final int CHOICE_HEIGHT = 14;

    private final int entityId;
    private final Component speaker;
    private final Component fullText;
    private final List<Component> choices;
    private int visibleChars;
    private int scroll;

    public NpcDialogueScreen(DialogueOpenPayload payload) {
        super(Component.translatable("container.athland.npc_dialogue"));
        this.entityId = payload.entityId();
        this.speaker = payload.speaker();
        this.fullText = payload.text();
        this.choices = List.copyOf(payload.choices());
    }

    public static void closeIfOpen() {
        if (Minecraft.getInstance().screen instanceof NpcDialogueScreen) {
            Minecraft.getInstance().setScreen(null);
        }
    }

    @Override
    protected void init() {
        this.visibleChars = 0;
        this.scroll = 0;
    }

    @Override
    public void tick() {
        if (this.visibleChars < this.fullText.getString().length()) {
            this.visibleChars++;
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        int x = (this.width - PANEL_WIDTH) / 2;
        int y = this.height - PANEL_HEIGHT - 12;
        graphics.fill(x - 2, y - 2, x + PANEL_WIDTH + 2, y + PANEL_HEIGHT + 2, 0xC8101010);
        graphics.fill(x, y, x + PANEL_WIDTH, y + PANEL_HEIGHT, 0xE0202028);

        graphics.drawString(this.font, this.speaker, x + 8, y + 6, 0xFFD98C);
        Component shown = truncate(this.fullText, this.visibleChars);
        int textY = y + 22;
        for (var line : this.font.split(shown, PANEL_WIDTH - 16)) {
            graphics.drawString(this.font, line, x + 8, textY, 0xFFFFFF);
            textY += 11;
        }

        int choiceY = y + 48;
        for (int i = 0; i < Math.min(MAX_VISIBLE_CHOICES, this.choices.size() - this.scroll); i++) {
            int index = this.scroll + i;
            int top = choiceY + i * CHOICE_HEIGHT;
            boolean hovered = mouseX >= x + 8 && mouseX <= x + PANEL_WIDTH - 8
                && mouseY >= top && mouseY < top + CHOICE_HEIGHT - 2;
            graphics.fill(x + 8, top, x + PANEL_WIDTH - 8, top + CHOICE_HEIGHT - 2,
                hovered ? 0x80A0C0FF : 0x40304050);
            graphics.drawString(this.font, Component.literal("> ").append(this.choices.get(index)),
                x + 12, top + 2, hovered ? 0xFFFFFF : 0xC0C0C0);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        int x = (this.width - PANEL_WIDTH) / 2;
        int y = this.height - PANEL_HEIGHT - 12 + 48;
        if (mouseX < x + 8 || mouseX > x + PANEL_WIDTH - 8) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        int row = (int) ((mouseY - y) / CHOICE_HEIGHT);
        int index = this.scroll + row;
        if (row >= 0 && row < MAX_VISIBLE_CHOICES && index >= 0 && index < this.choices.size()) {
            PacketDistributor.sendToServer(new DialogueChoicePayload(this.entityId, index));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        int maxScroll = Math.max(0, this.choices.size() - MAX_VISIBLE_CHOICES);
        this.scroll = Math.clamp((int) (this.scroll - vertical), 0, maxScroll);
        return true;
    }

    @Override
    public void onClose() {
        // -1 = 请求关闭；复用 choice payload，避免为同一个关闭动作注册两条方向的包。
        PacketDistributor.sendToServer(new DialogueChoicePayload(this.entityId, -1));
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** 保留 Component 样式地截断；纯 getString().substring 会把颜色 / 斜体全丢掉。 */
    static Component truncate(Component source, int maxChars) {
        if (maxChars <= 0) {
            return Component.empty();
        }
        if (source.getString().length() <= maxChars) {
            return source;
        }
        MutableComponent result = Component.literal("");
        int[] remaining = {maxChars};
        source.visit((Style style, String content) -> {
            int take = Math.min(remaining[0], content.length());
            if (take > 0) {
                result.append(Component.literal(content.substring(0, take)).setStyle(style));
                remaining[0] -= take;
            }
            return remaining[0] <= 0 ? Optional.of(Boolean.TRUE) : Optional.empty();
        }, Style.EMPTY);
        return result;
    }
}
