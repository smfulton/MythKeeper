package com.seanfulton.MythKeeper.common.storage;

/** What an uploaded image really is, read from its first bytes. */
public record ImageInfo(String contentType, String extension, int width, int height) {}
