package domain;

import exceptions.IllegalActionException;

public enum ItemStatus {
    AVAILABLE {
        @Override
        public ItemStatus startRent() { return RENTED; }

        @Override
        public ItemStatus delist() { return UNLISTED; }
    },

    RENTED {
        @Override
        public ItemStatus endRent() { return AVAILABLE; }

        @Override
        public ItemStatus delist() { return UNLISTED; }
    },

    UNLISTED {
        @Override
        public ItemStatus relist() { return AVAILABLE; }

        @Override
        public ItemStatus endRent() { return UNLISTED; }
    };

    public ItemStatus startRent() throws IllegalActionException {
        throw new IllegalActionException("Cannot start rent from: " + this, "item.invalid_status");
    }

    public ItemStatus endRent() throws IllegalActionException {
        throw new IllegalActionException("Cannot end rent from: " + this, "item.invalid_status");
    }

    public ItemStatus delist() throws IllegalActionException {
        throw new IllegalActionException("Cannot delist from: " + this, "item.invalid_status");
    }

    public ItemStatus relist() throws IllegalActionException {
        throw new IllegalActionException("Cannot relist from: " + this, "item.invalid_status");
    }
}
