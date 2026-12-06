package com.deadreckoning.item;

import com.deadreckoning.registry.ModItems;
import com.deadreckoning.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Collectible voiced black-box audio cassette («Аудиокассета #01..04»)
 * playable inside the animated 3D Cassette Deck on board train DR-1047.
 */
public class LoreCassetteItem extends Item {
    private final int cassetteId; // 1..4

    public LoreCassetteItem(int cassetteId, Properties properties) {
        super(properties);
        this.cassetteId = cassetteId;
    }

    public int getCassetteId() {
        return cassetteId;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        CassetteMeta meta = getMeta(cassetteId);
        DescribedItem.appendStandard(tooltip, "АУДИОАРХИВ", ChatFormatting.GOLD,
                meta.titleRu() + " — озвученная запись бортового самописца.",
                "ПКМ по магнитофону в кабине — вставить и прослушать");
    }

    public static ItemStack createStackForId(int id) {
        return switch (id) {
            case 1 -> new ItemStack(ModItems.LORE_CASSETTE_1.get());
            case 2 -> new ItemStack(ModItems.LORE_CASSETTE_2.get());
            case 3 -> new ItemStack(ModItems.LORE_CASSETTE_3.get());
            case 4 -> new ItemStack(ModItems.LORE_CASSETTE_4.get());
            default -> ItemStack.EMPTY;
        };
    }

    @Nullable
    public static SoundEvent getSoundForId(int id) {
        return switch (id) {
            case 1 -> ModSounds.CASSETTE_01.get();
            case 2 -> ModSounds.CASSETTE_02.get();
            case 3 -> ModSounds.CASSETTE_03.get();
            case 4 -> ModSounds.CASSETTE_04.get();
            default -> null;
        };
    }

    public static CassetteMeta getMeta(int id) {
        return switch (id) {
            case 1 -> new CassetteMeta(1, "DR-1041 · Первый Разлом", 0xFFD83832, 385, new String[]{
                    "«Запись 41-го состава. День первый. Мы не знали, что задели под сектором ноль.»",
                    "«Сначала погасло солнце, потом воздух сверху стал жечь кожу.»",
                    "«А с запада пошла чёрная стена — она стирает саму память о камне.»",
                    "«Мы дали полный ход на восток.»"
            });
            case 2 -> new CassetteMeta(2, "DR-1043 · Око на башнях", 0xFF34D2FF, 372, new String[]{
                    "«Борт 1043. Не смотрите долго на красные огни сторожевых башен.»",
                    "«Путевые надзиратели раньше были нашими охранными автоматами.»",
                    "«Разлом переписал их протокол — теперь они считают живых нарушителями»",
                    "«и запирают семафоры перед самым носом поезда.»"
            });
            case 3 -> new CassetteMeta(3, "DR-1044 · Прилив шлака", 0xFFFFA828, 385, new String[]{
                    "«Экипаж 1044. Пепельные сталкеры боятся не огня, а холодной стали.»",
                    "«Но хуже всего клещи-путейцы — один вцепился в тележку и съел полбака.»",
                    "«Услышите скрежет под полом — сыпьте песок или бейте экстренным тормозом.»"
            });
            case 4 -> new CassetteMeta(4, "DR-1046 · Сигнал с востока", 0xFFC25AFF, 360, new String[]{
                    "«Последняя лента 1046-го. Топлива на триста метров, трос натянут до предела.»",
                    "«На старой частоте далеко на востоке мы поймали чистый гудок —»",
                    "«станция Ковчег-9 может быть ещё цела. Не сбавляйте ход. Кто-то должен доехать.»"
            });
            default -> new CassetteMeta(0, "", 0xFF888888, 0, new String[0]);
        };
    }

    public record CassetteMeta(int id, String titleRu, int stripeColor, int durationTicks, String[] subtitleLines) {
        public String getSubtitleForTick(int tick) {
            if (subtitleLines.length == 0 || durationTicks <= 0) return "";
            int idx = Math.min(subtitleLines.length - 1, Math.max(0, (tick * subtitleLines.length) / durationTicks));
            return subtitleLines[idx];
        }
    }
}
