package com.bookworm.lookup;

/** Asks an external catalogue whether an ISBN exists. Must never throw: failures are reported as UNAVAILABLE. */
public interface BookLookup {

    enum Outcome { FOUND, NOT_FOUND, UNAVAILABLE }

    record Result(Outcome outcome, String title) {
    }

    Result lookup(String isbn);
}
