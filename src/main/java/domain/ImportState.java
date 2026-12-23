package domain;

import exceptions.IllegalActionException;

public enum ImportState {
    READ {
        @Override
        public ImportState match() {
            return MATCHED;
        }

        @Override
        public ImportState markNew() {
            return NEW;
        }

        @Override
        public ImportState reject() {
            return REJECTED;
        }

    }, MATCHED {
        @Override
        public ImportState validate() {
            return VALIDATED_MATCHED;
        }

        @Override
        public ImportState reject() {
            return REJECTED;
        }

    }, NEW {
        @Override
        public ImportState validate() {
            return VALIDATED_NEW;
        }

        @Override
        public ImportState reject() {
            return REJECTED;
        }

    }, VALIDATED_NEW {
        @Override
        public ImportState complete() {
            return INSERTED;
        }

    }, VALIDATED_MATCHED {
        @Override
        public ImportState complete() {
            return REUSED;
        }

    }, INSERTED, REUSED, REJECTED;

    public ImportState match() throws IllegalActionException {
        throw new IllegalActionException("Cannot match from: " + this, "import.invalid_transition");
    }

    public ImportState markNew() throws IllegalActionException {
        throw new IllegalActionException("Cannot mark as new from: " + this, "import.invalid_transition");
    }

    public ImportState validate() throws IllegalActionException {
        throw new IllegalActionException("Cannot validate from: " + this, "import.invalid_transition");
    }

    public ImportState complete() throws IllegalActionException {
        throw new IllegalActionException("Cannot complete from: " + this, "import.invalid_transition");
    }
    public ImportState reject() throws IllegalActionException {
        throw new IllegalActionException("Cannot reject from: " + this, "import.invalid_transition");
    }
}
