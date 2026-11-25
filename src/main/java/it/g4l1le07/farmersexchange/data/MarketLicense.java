package it.g4l1le07.farmersexchange.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;

/**
 * One entry of the {@code farmers_exchange:market_license} item data map: the license a player needs
 * to buy the item on the Farming for Blockheads market.
 *
 * <pre>{@code
 * "bountifulfares:lemon_sapling": { "stage": "license_farmer", "name": "Farmer" }
 * }</pre>
 *
 * @param stage the player tag that grants the license. KubeJS stages are player tags, so a stage
 *              given by KubeJS or FTB Quests works, and so does {@code /tag <player> add <stage>}
 * @param name  shown to players; plain text or a text component. Without it the translation key
 *              {@code farmers_exchange.license.<stage>} is used, and the stage itself when no
 *              language file has that key
 */
public record MarketLicense(String stage, Optional<Component> name) {
    /** A stage name: one word, as {@code /tag} takes it. */
    static final Codec<String> STAGE = Codec.STRING.validate(stage ->
            stage.isBlank() || stage.chars().anyMatch(Character::isWhitespace)
                    ? DataResult.error(() -> "Invalid stage '" + stage + "': it must be one word, as in /tag")
                    : DataResult.success(stage));

    public static final Codec<MarketLicense> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            STAGE.fieldOf("stage").forGetter(MarketLicense::stage),
            ComponentSerialization.CODEC.optionalFieldOf("name").forGetter(MarketLicense::name)
    ).apply(instance, MarketLicense::new));

    /** What players read: the given name, or a translation of the stage. */
    public Component displayName() {
        return name.orElseGet(() -> Component.translatableWithFallback("farmers_exchange.license." + stage, stage));
    }
}
