package com.seanfulton.MythKeeper.campaign.map.entity;

/** How a diagonal step counts when measuring; game systems differ. */
public enum GridDiagonals {
    /** One square (5th Edition's usual rule). */
    EQUAL,
    /** One square, then two, then one, ... */
    ALTERNATE,
    /** The real distance. */
    EXACT
}
