package com.miles.athland.npc.dialogue;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.util.RandomSource;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 一张数据驱动的对话图。
 *
 * <p>节点类型与选项条件全部来自数据包，代码里只有「如何执行」没有「聊什么」。
 * 字段尽量给默认值，让内容作者写最小 JSON 也能跑；缺字段由 {@link DialogueValidator} 拦下。
 */
public record DialogueDefinition(String startAt, Resume resume, Map<String, Node> states) {
    public static final Codec<DialogueDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.STRING.fieldOf("start_at").forGetter(DialogueDefinition::startAt),
        Resume.CODEC.optionalFieldOf("resume").forGetter(definition -> Optional.ofNullable(definition.resume())),
        Codec.unboundedMap(Codec.STRING, Node.CODEC).fieldOf("states").forGetter(DialogueDefinition::states)
    ).apply(instance, (startAt, resume, states) -> new DialogueDefinition(startAt, resume.orElse(null), states)));

    /** 断点续谈的引导语；条件不满足时不播。 */
    public record Resume(List<Component> texts, List<String> requiresAllFlags) {
        public static final Codec<Resume> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ComponentSerialization.CODEC.listOf().fieldOf("texts").forGetter(Resume::texts),
            Codec.STRING.listOf().optionalFieldOf("requires_all_flags", List.of()).forGetter(Resume::requiresAllFlags)
        ).apply(instance, Resume::new));
    }

    public enum Type {
        DEFAULT("default"),
        END_DIALOGUE("end_dialogue"),
        OPEN_TRADE("open_trade"),
        RECRUIT_MOLA("recruit_mola");

        private final String id;

        Type(String id) {
            this.id = id;
        }

        public String id() {
            return this.id;
        }

        static Codec<Type> codec() {
            return Codec.STRING.flatXmap(
                text -> Arrays.stream(values())
                    .filter(type -> type.id.equals(text))
                    .findFirst()
                    .map(DataResult::success)
                    .orElseGet(() -> DataResult.error(() -> "未知的对话节点类型: " + text)),
                type -> DataResult.success(type.id)
            );
        }
    }

    public record Node(Type type, Component speaker, Component text, List<Component> texts, List<Choice> choices) {
        public static final Codec<Node> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Type.codec().optionalFieldOf("type", Type.DEFAULT).forGetter(Node::type),
            ComponentSerialization.CODEC.optionalFieldOf("speaker", Component.empty()).forGetter(Node::speaker),
            ComponentSerialization.CODEC.optionalFieldOf("text", Component.empty()).forGetter(Node::text),
            ComponentSerialization.CODEC.listOf().optionalFieldOf("texts", List.of()).forGetter(Node::texts),
            Choice.CODEC.listOf().optionalFieldOf("choices", List.of()).forGetter(Node::choices)
        ).apply(instance, Node::new));

        /** 台词池非空时取代单条 text；会话层随机抽一条。 */
        public Component pickText(RandomSource random) {
            return this.texts.isEmpty()
                ? this.text
                : this.texts.get(random.nextInt(this.texts.size()));
        }
    }

    public record Choice(
        Component text,
        String next,
        String setFlag,
        List<String> setFlags,
        String impression,
        String requiresFlag,
        List<String> requiresAllFlags,
        String hiddenIfFlag,
        List<String> hiddenIfAllFlags
    ) {
        public static final Codec<Choice> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ComponentSerialization.CODEC.fieldOf("text").forGetter(Choice::text),
            Codec.STRING.fieldOf("next").forGetter(Choice::next),
            Codec.STRING.optionalFieldOf("set_flag").forGetter(choice -> Optional.ofNullable(choice.setFlag())),
            Codec.STRING.listOf().optionalFieldOf("set_flags", List.of()).forGetter(Choice::setFlags),
            Codec.STRING.optionalFieldOf("impression").forGetter(choice -> Optional.ofNullable(choice.impression())),
            Codec.STRING.optionalFieldOf("requires_flag").forGetter(choice -> Optional.ofNullable(choice.requiresFlag())),
            Codec.STRING.listOf().optionalFieldOf("requires_all_flags", List.of()).forGetter(Choice::requiresAllFlags),
            Codec.STRING.optionalFieldOf("hidden_if_flag").forGetter(choice -> Optional.ofNullable(choice.hiddenIfFlag())),
            Codec.STRING.listOf().optionalFieldOf("hidden_if_all_flags", List.of()).forGetter(Choice::hiddenIfAllFlags)
        ).apply(instance, (text, next, setFlag, setFlags, impression, requiresFlag, requiresAll, hiddenIf, hiddenAll) ->
            new Choice(text, next, setFlag.orElse(null), setFlags, impression.orElse(null), requiresFlag.orElse(null),
                requiresAll, hiddenIf.orElse(null), hiddenAll)));

        /** 这个选项要写进玩家记忆的全部旗标。 */
        public List<String> flagsToSet() {
            if (this.setFlag == null) {
                return this.setFlags;
            }
            List<String> all = new java.util.ArrayList<>(this.setFlags);
            all.add(this.setFlag);
            return all;
        }

        public boolean visible(java.util.Set<String> flags) {
            if (this.requiresFlag() != null && !flags.contains(this.requiresFlag())) {
                return false;
            }
            if (!flags.containsAll(this.requiresAllFlags())) {
                return false;
            }
            if (this.hiddenIfFlag() != null && flags.contains(this.hiddenIfFlag())) {
                return false;
            }
            // 空列表表示「没有任何隐藏条件」；否则空列表会被 containsAll 判成「全都满足」而把选项全藏掉。
            return this.hiddenIfAllFlags().isEmpty() || !flags.containsAll(this.hiddenIfAllFlags());
        }
    }
}
