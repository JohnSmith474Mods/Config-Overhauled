package johnsmith.configoverhauled.curriculum;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Immutable inclusive integer interval {@code [min..max]} used as a complete, pure-API custom
 * configuration value example in Config Overhauled's Interactive Curriculum.
 *
 * @param min The inclusive lower endpoint.
 * @param max The inclusive upper endpoint.
 */
public record IntRange(int min, int max) {
    public static final Codec<IntRange> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("min").forGetter(IntRange::min),
            Codec.INT.fieldOf("max").forGetter(IntRange::max)
    ).apply(instance, IntRange::new));

    /**
     * Returns the non-negative span {@code max - min} (or negative if inverted).
     */
    public int span() {
        return this.max - this.min;
    }

    @Override
    public String toString() {
        return "[" + this.min + ".." + this.max + "]";
    }
}
