package com.miles.athland.datagen;

import com.miles.athland.Athland;
import com.miles.athland.block.AthlandBlocks;
import com.miles.athland.item.AthlandItems;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.LanguageProvider;

/**
 * 产出 Athland 的语言文件。
 *
 * <p>{@link LanguageProvider} 一个实例只写一个 locale 文件（{@code <locale>.json}），
 * 所以每种语言各注册一个实例。父类的 {@code locale} 字段是 private 且无访问器，
 * 这里自己留一份供翻译分支使用。
 *
 * <p>中文名待 style.md §5 命名规范补齐后再定；本轮先用直译名占位。
 */
public class AthlandLanguageProvider extends LanguageProvider {
    private final String locale;

    public AthlandLanguageProvider(PackOutput output, String modid, String locale) {
        super(output, modid, locale);
        this.locale = locale;
    }

    @Override
    protected void addTranslations() {
        switch (locale) {
            case "zh_cn" -> {
                add(AthlandItems.HYDROGEL.get(), "水凝胶");
                add(AthlandItems.FRIED_EGG.get(), "煎蛋");
                add(AthlandItems.SALTED_EGG.get(), "咸蛋");
                add(AthlandItems.SALTED_EGG_OPENED.get(), "剥壳咸蛋");
                add(AthlandItems.PIDAN.get(), "皮蛋");
                add(AthlandItems.PIDAN_OPENED.get(), "剥壳皮蛋");
                add(AthlandItems.MIXED_SEEDS.get(), "混合种子");
                add(AthlandItems.TOMATO.get(), "番茄");
                add(AthlandItems.GOLDEN_TOMATO.get(), "金番茄");
                add(AthlandItems.TOMATO_SEEDS.get(), "番茄种子");
                add(AthlandItems.TOMATO_SEED_PACKET.get(), "番茄种子包");
                add(AthlandItems.MOLA_SPAWN_EGG.get(), "莫拉·角铃召唤蛋");
                add(AthlandBlocks.TOMATO_CROP.get(), "番茄植株");
                add("entity.athland.mola", "莫拉·角铃");
                add("itemGroup." + Athland.MODID, "艾瑟兰");
                add("container.athland.npc_dialogue", "交谈");
                add("command.athland.mola.follow", "指令：跟随");
                add("command.athland.mola.stay", "指令：停留");
                add("command.athland.mola.wander", "指令：游荡");
                add("message.athland.dialogue.missing", "……没什么好说的。");
                add("message.athland.mola.yield", "莫拉·角铃认输了：「行吧，你赢了。」");
                add("message.athland.mola.recruited", "莫拉·角铃决定与你同行。");
                add("message.athland.trade.empty", "货架空了，晚点再来。");
                add("dialogue.athland.mola.resume", "（接着上次的话题……）");
                add("dialogue.athland.mola.first_meeting.greet", "你是新来的旅人？我这儿有吃的，也有机会。");
                add("dialogue.athland.mola.first_meeting.choice.trade", "看看你的货。");
                add("dialogue.athland.mola.first_meeting.choice.leave", "不必了。");
                add("dialogue.athland.mola.first_meeting.choice.challenge", "想试试你的身手？");
                add("dialogue.athland.mola.greeting", "又见面了。要看点什么？");
                add("dialogue.athland.mola.greeting.choice.trade", "交易");
                add("dialogue.athland.mola.greeting.choice.challenge", "想试试你的身手。");
                add("dialogue.athland.mola.greeting.choice.leave", "先走了。");
                add("dialogue.athland.mola.recruit.greet", "你赢了……然后呢？");
                add("dialogue.athland.mola.recruit.choice.accept", "跟我走吧。");
                add("dialogue.athland.mola.recruit.choice.decline", "算了。");
                add("dialogue.athland.mola.recruit.accept", "好，我跟着你。");
                add("dialogue.athland.mola.trade", "挑点喜欢的吧。");
                add("dialogue.athland.mola.farewell", "路上小心。");
            }
            default -> {
                add(AthlandItems.HYDROGEL.get(), "Hydrogel");
                add(AthlandItems.FRIED_EGG.get(), "Fried Egg");
                add(AthlandItems.SALTED_EGG.get(), "Salted Egg");
                add(AthlandItems.SALTED_EGG_OPENED.get(), "Peeled Salted Egg");
                add(AthlandItems.PIDAN.get(), "Pidan");
                add(AthlandItems.PIDAN_OPENED.get(), "Peeled Pidan");
                add(AthlandItems.MIXED_SEEDS.get(), "Mixed Seeds");
                add(AthlandItems.TOMATO.get(), "Tomato");
                add(AthlandItems.GOLDEN_TOMATO.get(), "Golden Tomato");
                add(AthlandItems.TOMATO_SEEDS.get(), "Tomato Seeds");
                add(AthlandItems.TOMATO_SEED_PACKET.get(), "Tomato Seed Packet");
                add(AthlandItems.MOLA_SPAWN_EGG.get(), "Mola Spawn Egg");
                add(AthlandBlocks.TOMATO_CROP.get(), "Tomato Plant");
                add("entity.athland.mola", "Mola");
                add("itemGroup." + Athland.MODID, "Athland");
                add("container.athland.npc_dialogue", "Talk");
                add("command.athland.mola.follow", "Command: Follow");
                add("command.athland.mola.stay", "Command: Stay");
                add("command.athland.mola.wander", "Command: Wander");
                add("message.athland.dialogue.missing", "... Nothing to say.");
                add("message.athland.mola.yield", "Mola yields: \"Fine, you win.\"");
                add("message.athland.mola.recruited", "Mola has decided to travel with you.");
                add("message.athland.trade.empty", "Shelves are empty. Come back later.");
                add("dialogue.athland.mola.resume", "(Where were we...)");
                add("dialogue.athland.mola.first_meeting.greet", "A new traveler? I have food, and chances.");
                add("dialogue.athland.mola.first_meeting.choice.trade", "Let me see your wares.");
                add("dialogue.athland.mola.first_meeting.choice.leave", "No need.");
                add("dialogue.athland.mola.first_meeting.choice.challenge", "Care to test your strength?");
                add("dialogue.athland.mola.greeting", "Back again. Looking for something?");
                add("dialogue.athland.mola.greeting.choice.trade", "Trade");
                add("dialogue.athland.mola.greeting.choice.challenge", "Let's test your strength.");
                add("dialogue.athland.mola.greeting.choice.leave", "I'll be going.");
                add("dialogue.athland.mola.recruit.greet", "You won... and now?");
                add("dialogue.athland.mola.recruit.choice.accept", "Come with me.");
                add("dialogue.athland.mola.recruit.choice.decline", "Never mind.");
                add("dialogue.athland.mola.recruit.accept", "Alright, I'll follow you.");
                add("dialogue.athland.mola.trade", "Take your pick.");
                add("dialogue.athland.mola.farewell", "Stay safe out there.");
            }
        }
    }
}
