package it.g4l1le07.farmersexchange.aging;

/**
 * What a tooltip tells players about making an item age, as the mod that ages it is set up.
 *
 * @param where            where the item ages
 * @param cellarMultiplier how much faster it ages in a cellar; 1 when there is no bonus, 0 when
 *                         the mod does not say (then the tooltip only says "faster in a cellar")
 */
public record AgingHint(Where where, double cellarMultiplier) {
    /** Where the item ages. */
    public enum Where {
        /** Anywhere: inventory, chests, storage blocks. */
        ANYWHERE,
        /** Only inside the storage blocks of the mod (racks, boxes, shelves, placed bottles). */
        STORAGE_ONLY,
        /** Aging is switched off in the mod's config. */
        NOWHERE,
        /** The mod's settings could not be read. */
        UNKNOWN
    }

    /** Used when the settings of the mod cannot be read. */
    public static final AgingHint UNKNOWN = new AgingHint(Where.UNKNOWN, 0);

    /** True when the tooltip can name the cellar bonus as a number. */
    public boolean cellarFaster() {
        return where != Where.NOWHERE && where != Where.UNKNOWN && cellarMultiplier > 1;
    }
}
