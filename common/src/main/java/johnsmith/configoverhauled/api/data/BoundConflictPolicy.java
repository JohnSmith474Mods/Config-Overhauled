package johnsmith.configoverhauled.api.data;

/**
 * Resolution policy applied when a numeric property's dynamically evaluated lower bound
 * exceeds its upper bound at runtime ({@code rawLower > rawUpper}).
 * <p>
 * Guarantees that the effective {@code [lowerBound, upperBound]} interval always satisfies
 * {@code lowerBound <= upperBound} by collapsing the conflicting interval into a single pinned value.
 */
public enum BoundConflictPolicy {
    /**
     * Collapses the range to {@code [rawLower, rawLower]} so the lower bound takes precedence.
     * Suited for safety floors (e.g., keeping a divisor above a dependent numerator threshold).
     */
    PREFER_LOWER,

    /**
     * Collapses the range to {@code [rawUpper, rawUpper]} so the upper bound takes precedence.
     * Suited for hard caps (e.g., percentage limits or fixed buffer ceilings).
     */
    PREFER_UPPER,

    /**
     * Prefers whichever bound is statically defined over a dynamically supplied bound,
     * falling back to {@link #PREFER_LOWER} when both bounds are dynamic.
     */
    PREFER_STATIC
}
