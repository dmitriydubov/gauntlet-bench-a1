package com.example.checkout.acceptance;

import io.cucumber.java.Before;

/**
 * Puts the stand back before every scenario: empty stores and the clock at its starting time.
 */
public class StandHooks {

    private final FreshStores stores;
    private final StandClock clock;

    public StandHooks(FreshStores stores, StandClock clock) {
        this.stores = stores;
        this.clock = clock;
    }

    @Before
    public void freshStand() {
        stores.reset();
        clock.reset();
    }
}
