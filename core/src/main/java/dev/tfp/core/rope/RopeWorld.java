/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */
package dev.tfp.core.rope;

/** PAR-DECO-10: a read-only view of the blocks around a rope; the Paper side answers it from a snapshot. */
@FunctionalInterface
public interface RopeWorld {
    RopeCell get(int x, int y, int z);
}
