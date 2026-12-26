package dev.enginestransmission.compat.offroad;

import dev.enginestransmission.compat.SteeringHub;

/** A wheel mount with eyes for the steering cable. */
interface CableMount extends SteeringHub {
    HubTurning order();

    @Override
    default int turning() {
        return this.order().value();
    }
}
