package com.seanfulton.MythKeeper.campaign.screen.service;

/** The table screen was switched off or got a new link: whoever watches by the old one must go. */
public record ScreenClosedEvent(String reader) {}
