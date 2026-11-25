package it.g4l1le07.farmersexchange.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;

/**
 * One entry of the {@code farmers_exchange:license_grant} item data map: the item is a license.
 * Bought on the Farming for Blockheads market it gives its stage at once and disappears; obtained
 * another way (a quest reward) it gives it with a right click. Who owns the stage already cannot
 * buy or use it again.
 *
 * <pre>{@code
 * "farmingsim:license_mechanized": { "stage": "license_mechanized", "requires": "license_farmer" }
 * }</pre>
 *
 * @param stage    the player tag the license gives (KubeJS stages are player tags)
 * @param requires a stage the player must have first, if any
 */
public record LicenseGrant(String stage, Optional<String> requires) {
    public static final Codec<LicenseGrant> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            MarketLicense.STAGE.fieldOf("stage").forGetter(LicenseGrant::stage),
            MarketLicense.STAGE.optionalFieldOf("requires").forGetter(LicenseGrant::requires)
    ).apply(instance, LicenseGrant::new));
}
